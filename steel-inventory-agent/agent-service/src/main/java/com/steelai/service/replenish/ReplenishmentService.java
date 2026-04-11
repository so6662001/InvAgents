package com.steelai.service.replenish;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.algorithm.replenish.ReplenishmentEngine;
import com.steelai.algorithm.replenish.ReplenishmentEngine.*;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.dto.ReplenishPreviewDTO;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import com.steelai.domain.vo.ReplenishItemVO;
import com.steelai.domain.vo.ReplenishPreviewVO;
import com.steelai.domain.vo.ReplenishPreviewVO.*;
import com.steelai.service.market.MarketPriceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReplenishmentService {

    private final ReplenishmentEngine engine;
    private final ProductMapper productMapper;
    private final InventoryStockMapper stockMapper;
    private final SafetyStockMapper safetyStockMapper;
    private final PurchaseRecordMapper purchaseRecordMapper;
    private final SalesRecordMapper salesRecordMapper;
    private final ShippingRouteMapper shippingRouteMapper;
    private final MarketPriceService marketPriceService;

    /**
     * 生成补货预览
     */
    public ReplenishPreviewVO preview(ReplenishPreviewDTO dto) {
        Long tenantId = TenantContext.getTenantId();

        // 1. Query products
        LambdaQueryWrapper<Product> pq = new LambdaQueryWrapper<Product>()
                .eq(Product::getTenantId, tenantId);
        if (dto.getCategory() != null) pq.eq(Product::getCategory, dto.getCategory());
        if (dto.getProducer() != null) pq.eq(Product::getProducer, dto.getProducer());
        List<Product> products = productMapper.selectList(pq);
        if (products.isEmpty()) return emptyPreview(dto);

        Map<Long, Product> pm = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        // 2. Query current stock, safety stock, in-transit, daily consumption
        Map<Long, BigDecimal> currentStocks = getCurrentStocks(tenantId, pm.keySet());
        Map<Long, SafetyStock> safetyStocks = getSafetyStocks(tenantId, pm.keySet());
        Map<Long, BigDecimal> inTransits = getInTransitQty(tenantId, pm.keySet());
        Map<Long, Double> dailyConsumptions = getDailyConsumption(tenantId, pm.keySet());

        // 3. Query shipping routes
        Map<String, ShippingRoute> routeMap = getRouteMap(tenantId);

        // 4. Get market trends
        List<String> categories = products.stream()
                .map(Product::getCategory).distinct().collect(Collectors.toList());
        List<CategoryTrend> marketTrends = marketPriceService.getCategoryTrends(categories);
        Map<String, String> categoryScenarios = marketTrends.stream()
                .collect(Collectors.toMap(CategoryTrend::getCategory, CategoryTrend::getScenario,
                        (a, b) -> b));

        // 5. Calculate each item
        double coefficient = dto.getCoefficient() != null ? dto.getCoefficient().doubleValue() : 1.0;
        boolean isSafetyMode = "SAFETY_STOCK".equals(dto.getBaseMode());

        List<ItemCalcResult> calcResults = new ArrayList<>();
        for (Product p : products) {
            SafetyStock ss = safetyStocks.get(p.getId());
            double ssQty = ss != null && ss.getActualQty() != null ? ss.getActualQty().doubleValue() : 0;
            double ropQty = ss != null && ss.getReorderPoint() != null ? ss.getReorderPoint().doubleValue() : ssQty * 1.5;
            double maxQty = ss != null && ss.getMaxQty() != null ? ss.getMaxQty().doubleValue() : ropQty * 1.5;
            double stock = currentStocks.getOrDefault(p.getId(), BigDecimal.ZERO).doubleValue();
            double transit = inTransits.getOrDefault(p.getId(), BigDecimal.ZERO).doubleValue();
            double daily = dailyConsumptions.getOrDefault(p.getId(), 0.0);

            ShippingRoute route = matchRoute(routeMap, p.getProducer(), p.getCategory());
            int transitDays = route != null ? route.getEstTransitDays() : 3;

            ItemInput input = ItemInput.builder()
                    .productId(p.getId())
                    .currentStock(stock)
                    .inTransitQty(transit)
                    .safetyStock(ssQty)
                    .reorderPoint(ropQty)
                    .maxStock(maxQty)
                    .dailyConsumption(daily)
                    .estTransitDays(transitDays)
                    .includeInTransit(dto.isIncludeInTransit())
                    .build();

            ItemCalcResult result;
            if (isSafetyMode) {
                result = engine.calcBySafetyStock(input, coefficient);
            } else {
                String scenario = categoryScenarios.getOrDefault(p.getCategory(), "P3");
                result = engine.calcByConsumption(input, coefficient, scenario);
            }
            calcResults.add(result);
        }

        // 6. Apply weight constraint if TOTAL_WEIGHT mode
        Map<Long, ItemCalcResult> calcMap = calcResults.stream()
                .collect(Collectors.toMap(ItemCalcResult::getProductId, r -> r));

        List<ReplenishItemVO> items;
        if ("TOTAL_WEIGHT".equals(dto.getReplenishMode()) && dto.getTargetWeight() != null) {
            items = applyWeightAllocation(calcResults, pm, safetyStocks,
                    currentStocks, inTransits, dailyConsumptions, routeMap,
                    dto.getTargetWeight().doubleValue());
        } else {
            items = buildItems(calcResults, pm, safetyStocks,
                    currentStocks, inTransits, dailyConsumptions, routeMap);
        }

        // 7. Transport batch analysis
        Map<String, List<ReplenishItemVO>> batches = items.stream()
                .filter(i -> i.getPieces() > 0)
                .collect(Collectors.groupingBy(i ->
                        (i.getProducer() != null ? i.getProducer() : "未知") + "-" + i.getTransportMode()));

        List<TransportBatch> transportBatchList = new ArrayList<>();
        List<String> loadSuggestions = new ArrayList<>();

        for (Map.Entry<String, List<ReplenishItemVO>> entry : batches.entrySet()) {
            String batchKey = entry.getKey();
            List<ReplenishItemVO> batchItems = entry.getValue();
            double batchWeight = batchItems.stream()
                    .mapToDouble(i -> i.getWeight().doubleValue()).sum();

            String[] parts = batchKey.split("-", 2);
            String producer = parts[0];
            String mode = parts.length > 1 ? parts[1] : "TRUCK";

            ShippingRoute route = matchRoute(routeMap, producer, null);
            double fullLoad = route != null ? route.getFullLoadWeight().doubleValue() : 33;
            double minLoad = route != null && route.getMinLoadWeight() != null
                    ? route.getMinLoadWeight().doubleValue() : 0;

            LoadAnalysis la = engine.analyzeLoad(batchKey, producer, mode,
                    batchWeight, fullLoad, minLoad);

            TransportBatch tb = new TransportBatch();
            tb.setBatchKey(batchKey);
            tb.setProducer(producer);
            tb.setTransportMode(mode);
            tb.setItemCount(batchItems.size());
            tb.setTotalWeight(BigDecimal.valueOf(batchWeight).setScale(2, RoundingMode.HALF_UP));
            tb.setFullLoadWeight(BigDecimal.valueOf(fullLoad));
            tb.setLoadStatus(la.getStatus());
            tb.setLoadStatusDesc(la.getStatusDesc());
            transportBatchList.add(tb);

            if ("NEAR_FULL".equals(la.getStatus()) && !batchItems.isEmpty()) {
                ReplenishItemVO candidate = batchItems.stream()
                        .filter(i -> "C".equals(i.getUrgencyLevel()) || "B".equals(i.getUrgencyLevel()))
                        .findFirst().orElse(batchItems.get(0));
                String suggestion = engine.generateLoadSuggestion(la,
                        candidate.getProductName(),
                        candidate.getWeightPerBundle() != null ? candidate.getWeightPerBundle().doubleValue() : 3);
                if (suggestion != null) loadSuggestions.add(suggestion);
            }
        }

        // 8. Build summary
        ReplenishSummary summary = new ReplenishSummary();
        List<ReplenishItemVO> activeItems = items.stream()
                .filter(i -> i.getPieces() > 0).collect(Collectors.toList());
        summary.setTotalItems(activeItems.size());
        summary.setTotalPieces(activeItems.stream().mapToInt(ReplenishItemVO::getPieces).sum());
        summary.setTotalWeight(activeItems.stream().map(ReplenishItemVO::getWeight)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        summary.setTotalAmount(activeItems.stream()
                .map(i -> i.getEstAmount() != null ? i.getEstAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        summary.setUrgentCount((int) activeItems.stream().filter(i -> "A".equals(i.getUrgencyLevel())).count());
        summary.setTightCount((int) activeItems.stream().filter(i -> "B".equals(i.getUrgencyLevel())).count());
        summary.setNormalCount((int) activeItems.stream().filter(i -> "C".equals(i.getUrgencyLevel())).count());
        summary.setUrgentWeight(activeItems.stream().filter(i -> "A".equals(i.getUrgencyLevel()))
                .map(ReplenishItemVO::getWeight).reduce(BigDecimal.ZERO, BigDecimal::add));
        summary.setTightWeight(activeItems.stream().filter(i -> "B".equals(i.getUrgencyLevel()))
                .map(ReplenishItemVO::getWeight).reduce(BigDecimal.ZERO, BigDecimal::add));
        summary.setNormalWeight(activeItems.stream().filter(i -> "C".equals(i.getUrgencyLevel()))
                .map(ReplenishItemVO::getWeight).reduce(BigDecimal.ZERO, BigDecimal::add));

        ReplenishPreviewVO vo = new ReplenishPreviewVO();
        vo.setBaseMode(dto.getBaseMode());
        vo.setReplenishMode(dto.getReplenishMode());
        vo.setCoefficient(dto.getCoefficient());
        vo.setTargetWeight(dto.getTargetWeight());
        vo.setSummary(summary);
        vo.setMarketTrends(marketTrends);
        vo.setTransportBatches(transportBatchList);
        vo.setLoadSuggestions(loadSuggestions);
        vo.setItems(items);

        return vo;
    }

    private List<ReplenishItemVO> buildItems(List<ItemCalcResult> calcResults,
                                              Map<Long, Product> pm,
                                              Map<Long, SafetyStock> ssMap,
                                              Map<Long, BigDecimal> stocks,
                                              Map<Long, BigDecimal> transits,
                                              Map<Long, Double> dailyMap,
                                              Map<String, ShippingRoute> routeMap) {
        List<ReplenishItemVO> items = new ArrayList<>();
        for (ItemCalcResult cr : calcResults) {
            if ("D".equals(cr.getUrgencyLevel())) continue;
            Product p = pm.get(cr.getProductId());
            if (p == null) continue;

            double wpb = p.getWeightPerBundle() != null ? p.getWeightPerBundle().doubleValue() : 3.0;
            int ppb = p.getPiecesPerBundle() != null ? p.getPiecesPerBundle() : 1;
            int minOrd = p.getMinOrderBundles() != null ? p.getMinOrderBundles() : 1;

            PiecesResult pr = engine.roundToPieces(cr.getRawNeedQty(), wpb, ppb, minOrd, cr.getUrgencyLevel());

            items.add(buildItemVO(p, cr, pr, ssMap, stocks, transits, dailyMap, routeMap));
        }
        items.sort(Comparator.comparingInt((ReplenishItemVO i) ->
                switch (i.getUrgencyLevel()) { case "A" -> 0; case "B" -> 1; case "C" -> 2; default -> 3; }));
        return items;
    }

    private List<ReplenishItemVO> applyWeightAllocation(List<ItemCalcResult> calcResults,
                                                         Map<Long, Product> pm,
                                                         Map<Long, SafetyStock> ssMap,
                                                         Map<Long, BigDecimal> stocks,
                                                         Map<Long, BigDecimal> transits,
                                                         Map<Long, Double> dailyMap,
                                                         Map<String, ShippingRoute> routeMap,
                                                         double targetWeight) {
        List<AllocInput> allocInputs = new ArrayList<>();
        for (ItemCalcResult cr : calcResults) {
            if (cr.getRawNeedQty() <= 0 || "D".equals(cr.getUrgencyLevel())) continue;
            Product p = pm.get(cr.getProductId());
            if (p == null) continue;

            allocInputs.add(AllocInput.builder()
                    .productId(cr.getProductId())
                    .urgencyLevel(cr.getUrgencyLevel())
                    .rawNeedQty(cr.getRawNeedQty())
                    .weightPerBundle(p.getWeightPerBundle() != null ? p.getWeightPerBundle().doubleValue() : 3.0)
                    .piecesPerBundle(p.getPiecesPerBundle() != null ? p.getPiecesPerBundle() : 1)
                    .minOrderBundles(p.getMinOrderBundles() != null ? p.getMinOrderBundles() : 1)
                    .dailyConsumption(cr.getDailyConsumption())
                    .build());
        }

        List<AllocResult> allocResults = engine.allocateByWeight(allocInputs, targetWeight);
        Map<Long, AllocResult> arMap = allocResults.stream()
                .collect(Collectors.toMap(AllocResult::getProductId, r -> r));
        Map<Long, ItemCalcResult> crMap = calcResults.stream()
                .collect(Collectors.toMap(ItemCalcResult::getProductId, r -> r));

        List<ReplenishItemVO> items = new ArrayList<>();
        for (AllocResult ar : allocResults) {
            if (ar.getFinalPieces() <= 0) continue;
            Product p = pm.get(ar.getProductId());
            if (p == null) continue;
            ItemCalcResult cr = crMap.get(ar.getProductId());

            PiecesResult pr = PiecesResult.builder()
                    .pieces(ar.getFinalPieces())
                    .weight(BigDecimal.valueOf(ar.getFinalWeight()).setScale(4, RoundingMode.HALF_UP))
                    .quantity(BigDecimal.valueOf((long) ar.getFinalPieces() * ar.getPiecesPerBundle()))
                    .build();

            items.add(buildItemVO(p, cr, pr, ssMap, stocks, transits, dailyMap, routeMap));
        }
        items.sort(Comparator.comparingInt((ReplenishItemVO i) ->
                switch (i.getUrgencyLevel()) { case "A" -> 0; case "B" -> 1; case "C" -> 2; default -> 3; }));
        return items;
    }

    private ReplenishItemVO buildItemVO(Product p, ItemCalcResult cr, PiecesResult pr,
                                         Map<Long, SafetyStock> ssMap,
                                         Map<Long, BigDecimal> stocks,
                                         Map<Long, BigDecimal> transits,
                                         Map<Long, Double> dailyMap,
                                         Map<String, ShippingRoute> routeMap) {
        SafetyStock ss = ssMap.get(p.getId());
        ShippingRoute route = matchRoute(routeMap, p.getProducer(), p.getCategory());

        ReplenishItemVO vo = new ReplenishItemVO();
        vo.setProductId(p.getId());
        vo.setProductCode(p.getProductCode());
        vo.setProductName(p.getProductName());
        vo.setCategory(p.getCategory());
        vo.setSpec(p.getSpec());
        vo.setMaterial(p.getMaterial());
        vo.setProducer(p.getProducer());
        vo.setCurrentStock(stocks.getOrDefault(p.getId(), BigDecimal.ZERO));
        vo.setSafetyStock(ss != null ? ss.getActualQty() : BigDecimal.ZERO);
        vo.setReorderPoint(ss != null ? ss.getReorderPoint() : BigDecimal.ZERO);
        vo.setMaxStock(ss != null ? ss.getMaxQty() : BigDecimal.ZERO);
        vo.setInTransitQty(transits.getOrDefault(p.getId(), BigDecimal.ZERO));
        vo.setGapQty(BigDecimal.valueOf(Math.max(cr.getRawNeedQty(), 0)).setScale(4, RoundingMode.HALF_UP));
        vo.setAvailableDays(BigDecimal.valueOf(cr.getAvailableDays()).setScale(1, RoundingMode.HALF_UP));
        vo.setUrgencyLevel(cr.getUrgencyLevel());
        vo.setPieces(pr.getPieces());
        vo.setQuantity(pr.getQuantity());
        vo.setWeight(pr.getWeight());
        vo.setWeightPerBundle(p.getWeightPerBundle() != null ? p.getWeightPerBundle() : BigDecimal.valueOf(3));
        vo.setPiecesPerBundle(p.getPiecesPerBundle() != null ? p.getPiecesPerBundle() : 1);

        BigDecimal estPrice = BigDecimal.valueOf(4000);
        vo.setEstPrice(estPrice);
        vo.setEstAmount(pr.getWeight().multiply(estPrice).setScale(2, RoundingMode.HALF_UP));

        if (route != null) {
            vo.setTransportMode(route.getTransportMode());
            vo.setTransportBatch(p.getProducer() + "-" + route.getTransportMode());
            vo.setEstTransitDays(route.getEstTransitDays());
            if (route.getFreightPerTon() != null) {
                vo.setEstFreight(pr.getWeight().multiply(route.getFreightPerTon()).setScale(2, RoundingMode.HALF_UP));
            }
        } else {
            vo.setTransportMode("TRUCK");
            vo.setTransportBatch(p.getProducer() + "-TRUCK");
            vo.setEstTransitDays(3);
        }
        vo.setLocked(false);
        return vo;
    }

    // ===== Data query helpers =====

    private Map<Long, BigDecimal> getCurrentStocks(Long tenantId, Set<Long> productIds) {
        if (productIds.isEmpty()) return Collections.emptyMap();
        List<Map<String, Object>> summary = stockMapper.selectProductStockSummary(tenantId);
        Map<Long, BigDecimal> result = new HashMap<>();
        for (Map<String, Object> row : summary) {
            Long pid = ((Number) row.get("product_id")).longValue();
            if (productIds.contains(pid)) {
                result.put(pid, new BigDecimal(row.get("total_qty").toString()));
            }
        }
        return result;
    }

    private Map<Long, SafetyStock> getSafetyStocks(Long tenantId, Set<Long> productIds) {
        if (productIds.isEmpty()) return Collections.emptyMap();
        return safetyStockMapper.selectList(
                new LambdaQueryWrapper<SafetyStock>()
                        .eq(SafetyStock::getTenantId, tenantId)
                        .in(SafetyStock::getProductId, productIds))
                .stream().collect(Collectors.toMap(SafetyStock::getProductId, s -> s, (a, b) -> b));
    }

    private Map<Long, BigDecimal> getInTransitQty(Long tenantId, Set<Long> productIds) {
        if (productIds.isEmpty()) return Collections.emptyMap();
        List<PurchaseRecord> inTransit = purchaseRecordMapper.selectList(
                new LambdaQueryWrapper<PurchaseRecord>()
                        .eq(PurchaseRecord::getTenantId, tenantId)
                        .in(PurchaseRecord::getProductId, productIds)
                        .isNull(PurchaseRecord::getActualArrivalDate));
        return inTransit.stream().collect(Collectors.groupingBy(PurchaseRecord::getProductId,
                Collectors.reducing(BigDecimal.ZERO, PurchaseRecord::getQuantity, BigDecimal::add)));
    }

    private Map<Long, Double> getDailyConsumption(Long tenantId, Set<Long> productIds) {
        if (productIds.isEmpty()) return Collections.emptyMap();
        var stats = salesRecordMapper.selectSalesStats(tenantId,
                java.time.LocalDate.now().minusDays(30), java.time.LocalDate.now());
        Map<Long, Double> result = new HashMap<>();
        for (Map<String, Object> row : stats) {
            Long pid = ((Number) row.get("product_id")).longValue();
            if (productIds.contains(pid)) {
                result.put(pid, ((Number) row.get("avg_daily_qty")).doubleValue());
            }
        }
        return result;
    }

    private Map<String, ShippingRoute> getRouteMap(Long tenantId) {
        List<ShippingRoute> routes = shippingRouteMapper.selectList(
                new LambdaQueryWrapper<ShippingRoute>()
                        .eq(ShippingRoute::getTenantId, tenantId)
                        .eq(ShippingRoute::getEnabled, 1)
                        .orderByAsc(ShippingRoute::getPriority));
        Map<String, ShippingRoute> map = new HashMap<>();
        for (ShippingRoute r : routes) {
            String key = r.getProducer() + "|" + (r.getCategory() != null ? r.getCategory() : "*");
            map.putIfAbsent(key, r);
        }
        return map;
    }

    private ShippingRoute matchRoute(Map<String, ShippingRoute> routeMap, String producer, String category) {
        if (producer == null) return null;
        ShippingRoute exact = routeMap.get(producer + "|" + category);
        if (exact != null) return exact;
        return routeMap.get(producer + "|*");
    }

    private ReplenishPreviewVO emptyPreview(ReplenishPreviewDTO dto) {
        ReplenishPreviewVO vo = new ReplenishPreviewVO();
        vo.setBaseMode(dto.getBaseMode());
        vo.setReplenishMode(dto.getReplenishMode());
        vo.setSummary(new ReplenishSummary());
        vo.setItems(Collections.emptyList());
        vo.setTransportBatches(Collections.emptyList());
        vo.setLoadSuggestions(Collections.emptyList());
        vo.setMarketTrends(Collections.emptyList());
        return vo;
    }
}
