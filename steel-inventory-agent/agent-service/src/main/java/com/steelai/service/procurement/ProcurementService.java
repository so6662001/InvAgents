package com.steelai.service.procurement;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.algorithm.procurement.*;
import com.steelai.algorithm.procurement.ComprehensiveCostCalculator.*;
import com.steelai.algorithm.procurement.SourcingOptimizer.*;
import com.steelai.algorithm.procurement.LoadingOptimizer.*;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProcurementService {

    private final ComprehensiveCostCalculator costCalculator;
    private final SourcingOptimizer sourcingOptimizer;
    private final LoadingOptimizer loadingOptimizer;

    private final SupplierMapper supplierMapper;
    private final SupplierInventoryMapper supplierInvMapper;
    private final SupplierPriceMapper supplierPriceMapper;
    private final SettlementConfigMapper settlementMapper;
    private final RebatePolicyMapper rebateMapper;
    private final VehicleConfigMapper vehicleMapper;
    private final LoadingHistoryMapper historyMapper;
    private final PurchaseRequisitionItemMapper reqItemMapper;
    private final ProductMapper productMapper;

    /**
     * 从请购单自动比价配货
     */
    public ProcurementPlan generatePlan(Long reqId) {
        Long tenantId = TenantContext.getTenantId();
        LocalDate today = LocalDate.now();

        // 1. 请购单明细
        List<PurchaseRequisitionItem> reqItems = reqItemMapper.selectByReqId(reqId);
        if (reqItems.isEmpty()) return ProcurementPlan.empty();

        Set<Long> productIds = reqItems.stream()
                .map(PurchaseRequisitionItem::getProductId).collect(Collectors.toSet());
        Map<Long, Product> pm = productMapper.selectList(
                new LambdaQueryWrapper<Product>().in(Product::getId, productIds))
                .stream().collect(Collectors.toMap(Product::getId, p -> p));

        // 2. 查供应商+库存+报价
        List<Supplier> suppliers = supplierMapper.selectList(
                new LambdaQueryWrapper<Supplier>()
                        .eq(Supplier::getTenantId, tenantId)
                        .eq(Supplier::getEnabled, 1));
        Map<Long, Supplier> sm = suppliers.stream()
                .collect(Collectors.toMap(Supplier::getId, s -> s));

        List<SupplierPrice> prices = supplierPriceMapper.selectList(
                new LambdaQueryWrapper<SupplierPrice>()
                        .eq(SupplierPrice::getTenantId, tenantId)
                        .and(w -> w.isNull(SupplierPrice::getValidUntil)
                                .or().ge(SupplierPrice::getValidUntil, today)));

        List<SupplierInventory> inventories = supplierInvMapper.selectList(
                new LambdaQueryWrapper<SupplierInventory>()
                        .eq(SupplierInventory::getTenantId, tenantId)
                        .gt(SupplierInventory::getAvailableQty, 0));

        Map<String, SupplierInventory> invMap = inventories.stream()
                .collect(Collectors.toMap(
                        i -> i.getSupplierId() + "|" + i.getProductId(), i -> i, (a, b) -> b));

        // 3. 结算配置
        Map<String, SettlementConfig> settlementMap = settlementMapper.selectList(
                new LambdaQueryWrapper<SettlementConfig>()
                        .eq(SettlementConfig::getTenantId, tenantId)
                        .eq(SettlementConfig::getEnabled, 1))
                .stream().collect(Collectors.toMap(SettlementConfig::getSettlementType, s -> s, (a, b) -> b));

        // 4. 返利
        List<RebatePolicy> rebates = rebateMapper.selectList(
                new LambdaQueryWrapper<RebatePolicy>()
                        .eq(RebatePolicy::getTenantId, tenantId)
                        .and(w -> w.isNull(RebatePolicy::getValidEnd)
                                .or().ge(RebatePolicy::getValidEnd, today)));

        // 5. 构建比价数据
        List<DemandItem> demands = new ArrayList<>();
        List<SupplierOffer> offers = new ArrayList<>();

        for (PurchaseRequisitionItem ri : reqItems) {
            demands.add(DemandItem.builder()
                    .productId(ri.getProductId())
                    .quantity(ri.getWeight() != null ? ri.getWeight().doubleValue() : 0)
                    .build());

            for (SupplierPrice sp : prices) {
                if (!Objects.equals(sp.getProductId(), ri.getProductId())) continue;

                Supplier supplier = sm.get(sp.getSupplierId());
                if (supplier == null) continue;

                SupplierInventory inv = invMap.get(sp.getSupplierId() + "|" + sp.getProductId());
                double availQty = inv != null && inv.getAvailableQty() != null
                        ? inv.getAvailableQty().doubleValue() : 0;
                if (availQty <= 0) continue;

                String settlement = supplier.getDefaultSettlement() != null
                        ? supplier.getDefaultSettlement() : "CASH";
                SettlementConfig sc = settlementMap.getOrDefault(settlement,
                        new SettlementConfig());

                double unitPrice = sp.getBasePrice() != null ? sp.getBasePrice().doubleValue() : 0;
                if ("ACCEPTANCE_6M".equals(settlement) && sp.getAcceptancePrice() != null) {
                    unitPrice = sp.getAcceptancePrice().doubleValue();
                } else if (settlement.startsWith("CREDIT") && sp.getCreditPrice() != null) {
                    unitPrice = sp.getCreditPrice().doubleValue();
                }

                double rebateVal = findRebate(rebates, sp.getSupplierId(),
                        sp.getCategory(), ri.getWeight() != null ? ri.getWeight().doubleValue() : 0);

                double processingFee = sp.getProcessingFee() != null
                        ? sp.getProcessingFee().doubleValue() : 0;

                CostInput costInput = CostInput.builder()
                        .unitPrice(unitPrice)
                        .costRate(sc.getCostRate() != null ? sc.getCostRate().doubleValue() : 0)
                        .termDays(sc.getTermDays() != null ? sc.getTermDays() : 0)
                        .creditBalance(supplier.getCreditBalance() != null
                                ? supplier.getCreditBalance().doubleValue() : 0)
                        .quantity(ri.getWeight() != null ? ri.getWeight().doubleValue() : 1)
                        .rebatePerTon(rebateVal)
                        .freightPerTon(0)
                        .processingFee(processingFee)
                        .build();

                CostResult costResult = costCalculator.calculate(costInput);

                offers.add(SupplierOffer.builder()
                        .supplierId(sp.getSupplierId())
                        .supplierName(supplier.getSupplierName())
                        .region(supplier.getRegion())
                        .productId(sp.getProductId())
                        .availableQty(availQty)
                        .comprehensiveCost(costResult.getComprehensiveCost().doubleValue())
                        .unitPrice(unitPrice)
                        .settlementType(settlement)
                        .processingFee(processingFee)
                        .rebate(rebateVal)
                        .build());
            }
        }

        // 6. 寻源优化
        List<SourcingResult> sourcingResults = sourcingOptimizer.optimize(demands, offers);

        // 7. 装车优化
        List<TruckPlan> truckPlans = generateLoadingPlans(tenantId, sourcingResults, sm);

        // 8. 汇总
        double totalCost = sourcingResults.stream()
                .filter(SourcingResult::isMatched)
                .flatMap(sr -> sr.getAllocations().stream())
                .mapToDouble(a -> a.getComprehensiveCost() * a.getQuantity()).sum();

        return ProcurementPlan.builder()
                .reqId(reqId)
                .sourcingResults(sourcingResults)
                .truckPlans(truckPlans)
                .totalCost(BigDecimal.valueOf(totalCost).setScale(2, java.math.RoundingMode.HALF_UP))
                .supplierCount((int) sourcingResults.stream()
                        .filter(SourcingResult::isMatched)
                        .flatMap(sr -> sr.getAllocations().stream())
                        .map(SourcingAllocation::getSupplierId).distinct().count())
                .matchedCount((int) sourcingResults.stream().filter(SourcingResult::isMatched).count())
                .unmatchedCount((int) sourcingResults.stream().filter(sr -> !sr.isMatched()).count())
                .build();
    }

    private List<TruckPlan> generateLoadingPlans(Long tenantId,
                                                   List<SourcingResult> results,
                                                   Map<Long, Supplier> sm) {
        Map<Long, Double> supplierWeights = new HashMap<>();
        for (SourcingResult sr : results) {
            if (!sr.isMatched()) continue;
            for (SourcingAllocation alloc : sr.getAllocations()) {
                supplierWeights.merge(alloc.getSupplierId(), alloc.getQuantity(), Double::sum);
            }
        }

        List<SupplierLoad> loads = supplierWeights.entrySet().stream().map(e -> {
            Supplier s = sm.get(e.getKey());
            return SupplierLoad.builder()
                    .supplierId(e.getKey())
                    .supplierName(s != null ? s.getSupplierName() : "")
                    .region(s != null ? s.getRegion() : "DEFAULT")
                    .totalWeight(e.getValue())
                    .totalVolume(0)
                    .totalLength(0)
                    .build();
        }).collect(Collectors.toList());

        VehicleConfig vehicle = vehicleMapper.selectOne(
                new LambdaQueryWrapper<VehicleConfig>()
                        .eq(VehicleConfig::getTenantId, tenantId)
                        .last("LIMIT 1"));

        double maxWeight = vehicle != null ? vehicle.getMaxWeight().doubleValue() : 33;
        double maxVol = vehicle != null && vehicle.getMaxVolume() != null
                ? vehicle.getMaxVolume().doubleValue() : 100;
        double maxLen = vehicle != null && vehicle.getMaxLength() != null
                ? vehicle.getMaxLength().doubleValue() : 13;
        int maxSup = vehicle != null ? vehicle.getMaxSuppliers() : 3;

        // 历史评分
        List<LoadingHistory> histories = historyMapper.selectList(
                new LambdaQueryWrapper<LoadingHistory>()
                        .eq(LoadingHistory::getTenantId, tenantId));
        Map<String, Double> historyScores = histories.stream()
                .collect(Collectors.toMap(LoadingHistory::getSupplierCombo,
                        h -> h.getOverallScore() != null ? h.getOverallScore().doubleValue() : 60,
                        (a, b) -> b));

        return loadingOptimizer.optimize(LoadingInput.builder()
                .supplierLoads(loads)
                .maxWeight(maxWeight)
                .maxVolume(maxVol)
                .maxLength(maxLen)
                .maxSuppliers(maxSup)
                .historyScores(historyScores)
                .build());
    }

    private double findRebate(List<RebatePolicy> rebates, Long supplierId,
                               String category, double qty) {
        return rebates.stream()
                .filter(r -> Objects.equals(r.getSupplierId(), supplierId))
                .filter(r -> r.getCategory() == null || r.getCategory().equals(category))
                .filter(r -> qty >= (r.getMinQty() != null ? r.getMinQty().doubleValue() : 0))
                .filter(r -> qty <= (r.getMaxQty() != null ? r.getMaxQty().doubleValue() : 999999))
                .map(r -> r.getRebatePerTon() != null ? r.getRebatePerTon().doubleValue() : 0)
                .max(Double::compare).orElse(0.0);
    }

    @lombok.Data
    @lombok.Builder
    public static class ProcurementPlan {
        private Long reqId;
        private List<SourcingResult> sourcingResults;
        private List<TruckPlan> truckPlans;
        private BigDecimal totalCost;
        private int supplierCount;
        private int matchedCount;
        private int unmatchedCount;

        public static ProcurementPlan empty() {
            return ProcurementPlan.builder()
                    .sourcingResults(Collections.emptyList())
                    .truckPlans(Collections.emptyList())
                    .totalCost(BigDecimal.ZERO)
                    .build();
        }
    }
}
