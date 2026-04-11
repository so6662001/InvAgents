package com.steelai.algorithm.procurement;

import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 配货寻源优化器
 * 为每个规格选择综合成本最低的供应商，并考虑返利阶梯优化
 */
@Component
public class SourcingOptimizer {

    /**
     * 为一批需求规格匹配最优供应商
     */
    public List<SourcingResult> optimize(List<DemandItem> demands,
                                          List<SupplierOffer> offers) {
        // 按规格分组所有可用报价
        Map<Long, List<SupplierOffer>> offersByProduct = offers.stream()
                .collect(Collectors.groupingBy(SupplierOffer::getProductId));

        List<SourcingResult> results = new ArrayList<>();

        for (DemandItem demand : demands) {
            List<SupplierOffer> candidates = offersByProduct
                    .getOrDefault(demand.getProductId(), Collections.emptyList());

            if (candidates.isEmpty()) {
                results.add(SourcingResult.builder()
                        .productId(demand.getProductId())
                        .matched(false)
                        .build());
                continue;
            }

            // 按综合成本排序
            candidates.sort(Comparator.comparingDouble(SupplierOffer::getComprehensiveCost));

            SupplierOffer best = candidates.get(0);
            double remainingQty = demand.getQuantity();

            List<SourcingAllocation> allocations = new ArrayList<>();

            // 优先从最优供应商分配
            if (best.getAvailableQty() >= remainingQty) {
                allocations.add(SourcingAllocation.builder()
                        .supplierId(best.getSupplierId())
                        .supplierName(best.getSupplierName())
                        .quantity(remainingQty)
                        .comprehensiveCost(best.getComprehensiveCost())
                        .settlementType(best.getSettlementType())
                        .processingFee(best.getProcessingFee())
                        .build());
                remainingQty = 0;
            } else {
                // 库存不够，需要拆分到多个供应商
                for (SupplierOffer offer : candidates) {
                    if (remainingQty <= 0) break;
                    double alloc = Math.min(offer.getAvailableQty(), remainingQty);
                    if (alloc <= 0) continue;
                    allocations.add(SourcingAllocation.builder()
                            .supplierId(offer.getSupplierId())
                            .supplierName(offer.getSupplierName())
                            .quantity(alloc)
                            .comprehensiveCost(offer.getComprehensiveCost())
                            .settlementType(offer.getSettlementType())
                            .processingFee(offer.getProcessingFee())
                            .build());
                    remainingQty -= alloc;
                }
            }

            double avgCost = allocations.stream()
                    .mapToDouble(a -> a.getComprehensiveCost() * a.getQuantity()).sum()
                    / Math.max(allocations.stream().mapToDouble(SourcingAllocation::getQuantity).sum(), 1);

            double secondBestCost = candidates.size() > 1 ? candidates.get(1).getComprehensiveCost()
                    : best.getComprehensiveCost();
            double saving = secondBestCost - avgCost;

            results.add(SourcingResult.builder()
                    .productId(demand.getProductId())
                    .matched(true)
                    .allocations(allocations)
                    .avgComprehensiveCost(BigDecimal.valueOf(avgCost).setScale(2, RoundingMode.HALF_UP))
                    .savingVsSecond(BigDecimal.valueOf(saving).setScale(2, RoundingMode.HALF_UP))
                    .unfulfilled(remainingQty > 0.01 ? remainingQty : 0)
                    .allOffers(candidates)
                    .build());
        }

        return results;
    }

    @Data
    @Builder
    public static class DemandItem {
        private Long productId;
        private double quantity;
    }

    @Data
    @Builder
    public static class SupplierOffer {
        private Long supplierId;
        private String supplierName;
        private String region;
        private Long productId;
        private double availableQty;
        private double comprehensiveCost;
        private double unitPrice;
        private String settlementType;
        private double processingFee;
        private double rebate;
    }

    @Data
    @Builder
    public static class SourcingResult {
        private Long productId;
        private boolean matched;
        private List<SourcingAllocation> allocations;
        private BigDecimal avgComprehensiveCost;
        private BigDecimal savingVsSecond;
        private double unfulfilled;
        private List<SupplierOffer> allOffers;
    }

    @Data
    @Builder
    public static class SourcingAllocation {
        private Long supplierId;
        private String supplierName;
        private double quantity;
        private double comprehensiveCost;
        private String settlementType;
        private double processingFee;
    }
}
