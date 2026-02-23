package com.steelai.service.location;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.algorithm.location.LocationOptimizer;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import com.steelai.domain.vo.LocationSuggestionVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LocationService {

    private final LocationOptimizer optimizer;
    private final ProductMapper productMapper;
    private final WarehouseLocationMapper locationMapper;
    private final LocationSuggestionMapper suggestionMapper;
    private final SalesRecordMapper salesRecordMapper;
    private final SafetyStockMapper safetyStockMapper;
    private final InventoryStockMapper stockMapper;

    /**
     * 运行库位优化，生成建议
     */
    @Transactional
    public int optimizeLocations(String warehouseCode) {
        Long tenantId = TenantContext.getTenantId();
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(30);

        List<Product> products = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId));
        if (products.isEmpty()) return 0;

        Map<Long, Product> productMap = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        List<Map<String, Object>> salesStats = salesRecordMapper.selectSalesStats(
                tenantId, startDate, endDate);

        List<SafetyStock> safetyStocks = safetyStockMapper.selectList(
                new LambdaQueryWrapper<SafetyStock>().eq(SafetyStock::getTenantId, tenantId));
        Map<Long, SafetyStock> ssMap = safetyStocks.stream()
                .collect(Collectors.toMap(SafetyStock::getProductId, s -> s, (a, b) -> b));

        Map<Long, String> currentLocations = new HashMap<>();
        List<InventoryStock> stocks = stockMapper.selectList(
                new LambdaQueryWrapper<InventoryStock>()
                        .eq(InventoryStock::getTenantId, tenantId)
                        .gt(InventoryStock::getQuantity, 0));
        for (InventoryStock stock : stocks) {
            currentLocations.putIfAbsent(stock.getProductId(), stock.getLocationCode());
        }

        List<LocationOptimizer.ProductMetrics> productMetrics = new ArrayList<>();
        for (Map<String, Object> stat : salesStats) {
            Long productId = ((Number) stat.get("product_id")).longValue();
            double avgPickup = stat.get("avg_pickup_qty") != null ?
                    ((Number) stat.get("avg_pickup_qty")).doubleValue() : 0;
            int totalOrders = stat.get("total_orders") != null ?
                    ((Number) stat.get("total_orders")).intValue() : 0;
            int activeDays = stat.get("active_days") != null ?
                    ((Number) stat.get("active_days")).intValue() : 1;
            double avgDailyQty = stat.get("avg_daily_qty") != null ?
                    ((Number) stat.get("avg_daily_qty")).doubleValue() : 0;

            double dailyOrders = (double) totalOrders / Math.max(activeDays, 1);

            SafetyStock ss = ssMap.get(productId);
            double requiredCapacity = ss != null ? ss.getActualQty().doubleValue() : avgDailyQty * 7;

            productMetrics.add(LocationOptimizer.ProductMetrics.builder()
                    .productId(productId)
                    .dailyOrderCount(dailyOrders)
                    .dailyShipmentQty(avgDailyQty)
                    .requiredCapacity(requiredCapacity)
                    .currentLocationCode(currentLocations.getOrDefault(productId, ""))
                    .build());
        }

        LambdaQueryWrapper<WarehouseLocation> locQuery = new LambdaQueryWrapper<WarehouseLocation>()
                .eq(WarehouseLocation::getTenantId, tenantId)
                .eq(WarehouseLocation::getEnabled, 1);
        if (warehouseCode != null) {
            locQuery.eq(WarehouseLocation::getWarehouseCode, warehouseCode);
        }
        List<WarehouseLocation> locations = locationMapper.selectList(locQuery);

        List<LocationOptimizer.LocationSlot> slots = locations.stream().map(loc ->
                LocationOptimizer.LocationSlot.builder()
                        .locationCode(loc.getLocationCode())
                        .warehouseCode(loc.getWarehouseCode())
                        .maxCapacity(loc.getMaxCapacity() != null ? loc.getMaxCapacity().doubleValue() : 100)
                        .availableCapacity(loc.getMaxCapacity() != null && loc.getUsedCapacity() != null ?
                                loc.getMaxCapacity().subtract(loc.getUsedCapacity()).doubleValue() : 100)
                        .distanceToExit(loc.getDistanceToExit() != null ?
                                loc.getDistanceToExit().doubleValue() : 50)
                        .build()
        ).collect(Collectors.toList());

        LocationOptimizer.OptimizationInput input = LocationOptimizer.OptimizationInput.builder()
                .products(productMetrics)
                .slots(slots)
                .build();

        List<LocationOptimizer.LocationResult> results = optimizer.optimize(input);

        suggestionMapper.delete(new LambdaQueryWrapper<LocationSuggestion>()
                .eq(LocationSuggestion::getTenantId, tenantId));

        for (LocationOptimizer.LocationResult r : results) {
            LocationSuggestion suggestion = new LocationSuggestion();
            suggestion.setTenantId(tenantId);
            suggestion.setProductId(r.getProductId());
            suggestion.setWarehouseCode(warehouseCode);
            suggestion.setSuggestedLocationCode(r.getSuggestedLocationCode());
            suggestion.setSuggestedZone(r.getSuggestedZone());
            suggestion.setScore(r.getScore());
            suggestion.setDailyShipmentQty(r.getDailyShipmentQty());
            suggestion.setDailyOrderCount(r.getDailyOrderCount());
            suggestion.setReason(r.getReason());
            suggestion.setCreateTime(LocalDateTime.now());
            suggestionMapper.insert(suggestion);
        }

        log.info("库位优化完成，租户={}, 生成建议数={}", tenantId, results.size());
        return results.size();
    }

    /**
     * 查询库位建议列表
     */
    public List<LocationSuggestionVO> listSuggestions() {
        Long tenantId = TenantContext.getTenantId();

        List<LocationSuggestion> suggestions = suggestionMapper.selectList(
                new LambdaQueryWrapper<LocationSuggestion>()
                        .eq(LocationSuggestion::getTenantId, tenantId)
                        .orderByDesc(LocationSuggestion::getScore));

        List<Long> productIds = suggestions.stream()
                .map(LocationSuggestion::getProductId).collect(Collectors.toList());
        if (productIds.isEmpty()) return new ArrayList<>();

        Map<Long, Product> pm = productMapper.selectList(
                new LambdaQueryWrapper<Product>()
                        .in(Product::getId, productIds))
                .stream().collect(Collectors.toMap(Product::getId, p -> p));

        return suggestions.stream().map(s -> {
            LocationSuggestionVO vo = new LocationSuggestionVO();
            Product p = pm.get(s.getProductId());
            vo.setProductId(s.getProductId());
            vo.setProductName(p != null ? p.getProductName() : "");
            vo.setSpec(p != null ? p.getSpec() : "");
            vo.setSuggestedLocation(s.getSuggestedLocationCode());
            vo.setSuggestedZone(s.getSuggestedZone());
            vo.setScore(s.getScore());
            vo.setDailyShipmentQty(s.getDailyShipmentQty());
            vo.setDailyOrderCount(s.getDailyOrderCount());
            vo.setReason(s.getReason());
            vo.setNeedRelocate(true);
            return vo;
        }).collect(Collectors.toList());
    }
}
