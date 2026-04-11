package com.steelai.algorithm.replenish;

import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 补货计算引擎
 *
 * 阶段一：需求测算 — 每个规格的紧迫度和建议补货量
 * 阶段二：约束调优 — 总量/预算约束下的分轮次分摊 + 件数取整
 * 阶段三：满载优化 — 按运输批次分析凑满载
 */
@Slf4j
@Component
public class ReplenishmentEngine {

    // ==================== 阶段一：需求测算 ====================

    /**
     * 计算单个规格的补货需求（安全库存基准模式）
     */
    public ItemCalcResult calcBySafetyStock(ItemInput input, double coefficient) {
        double available = input.getCurrentStock() + (input.isIncludeInTransit() ? input.getInTransitQty() : 0);
        double ss = input.getSafetyStock();
        double rop = input.getReorderPoint();
        double maxStock = input.getMaxStock();
        double dailyConsumption = input.getDailyConsumption();

        String urgency;
        if (available < ss * 0.5) {
            urgency = "A";
        } else if (available < ss) {
            urgency = "B";
        } else if (available < rop) {
            urgency = "C";
        } else {
            urgency = "D";
        }

        double targetStock = Math.min(ss * coefficient, maxStock * coefficient / 2.0);
        double rawNeed = targetStock - available;
        rawNeed = Math.max(rawNeed, 0);

        double availableDays = dailyConsumption > 0 ? available / dailyConsumption : 999;

        return ItemCalcResult.builder()
                .productId(input.getProductId())
                .urgencyLevel(urgency)
                .rawNeedQty(rawNeed)
                .available(available)
                .availableDays(availableDays)
                .dailyConsumption(dailyConsumption)
                .build();
    }

    /**
     * 计算单个规格的补货需求（消耗天数基准模式）
     */
    public ItemCalcResult calcByConsumption(ItemInput input, double coefficient, String priceScenario) {
        double available = input.getCurrentStock() + (input.isIncludeInTransit() ? input.getInTransitQty() : 0);
        double dailyConsumption = input.getDailyConsumption();
        double ss = input.getSafetyStock();
        int leadTimeDays = input.getEstTransitDays() + 3;

        double availableDays = dailyConsumption > 0 ? available / dailyConsumption : 999;
        double safetyDays = dailyConsumption > 0 ? ss / dailyConsumption : 30;

        String urgency;
        if (availableDays < leadTimeDays) {
            urgency = "A";
        } else if (availableDays < leadTimeDays + safetyDays) {
            urgency = "B";
        } else if (availableDays < safetyDays * coefficient) {
            urgency = "C";
        } else {
            urgency = "D";
        }

        double targetDays = safetyDays * coefficient;
        double rawNeed = dailyConsumption * targetDays - available;
        rawNeed = Math.max(rawNeed, 0);

        double scenarioFactor = getScenarioFactor(priceScenario, urgency);
        rawNeed *= scenarioFactor;

        return ItemCalcResult.builder()
                .productId(input.getProductId())
                .urgencyLevel(urgency)
                .rawNeedQty(rawNeed)
                .available(available)
                .availableDays(availableDays)
                .dailyConsumption(dailyConsumption)
                .build();
    }

    private double getScenarioFactor(String scenario, String urgency) {
        if (scenario == null) return 1.0;
        return switch (scenario) {
            case "P1" -> urgency.equals("D") ? 1.0 : 1.2;
            case "P2" -> 1.0;
            case "P3" -> 1.0;
            case "P4" -> urgency.equals("C") ? 0.0 : 0.8;
            case "P5" -> switch (urgency) {
                case "A" -> 0.6;
                case "B" -> 0.5;
                default -> 0.0;
            };
            default -> 1.0;
        };
    }

    // ==================== 阶段二：约束调优 ====================

    /**
     * 件数取整
     */
    public PiecesResult roundToPieces(double needQtyTons, double weightPerBundle,
                                       int piecesPerBundle, int minOrderBundles,
                                       String urgency) {
        if (needQtyTons <= 0 || weightPerBundle <= 0) {
            return PiecesResult.builder().pieces(0).quantity(BigDecimal.ZERO)
                    .weight(BigDecimal.ZERO).build();
        }

        double exactPieces = needQtyTons / weightPerBundle;
        int pieces = switch (urgency) {
            case "A" -> (int) Math.ceil(exactPieces);
            case "B" -> (int) Math.round(exactPieces);
            default -> (int) Math.floor(exactPieces);
        };

        if (pieces > 0 && pieces < minOrderBundles) {
            pieces = "A".equals(urgency) ? minOrderBundles : 0;
        }
        pieces = Math.max(pieces, 0);

        BigDecimal weight = BigDecimal.valueOf(pieces * weightPerBundle)
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal quantity = BigDecimal.valueOf((long) pieces * piecesPerBundle);

        return PiecesResult.builder().pieces(pieces).quantity(quantity).weight(weight).build();
    }

    /**
     * 按总量限制进行分轮次分摊
     */
    public List<AllocResult> allocateByWeight(List<AllocInput> items, double targetWeight) {
        List<AllocInput> needItems = items.stream()
                .filter(i -> i.getRawNeedQty() > 0 && !"D".equals(i.getUrgencyLevel()))
                .collect(Collectors.toList());

        if (needItems.isEmpty()) return Collections.emptyList();

        List<AllocResult> results = new ArrayList<>();
        for (AllocInput item : needItems) {
            results.add(AllocResult.builder()
                    .productId(item.getProductId())
                    .urgencyLevel(item.getUrgencyLevel())
                    .rawNeedQty(item.getRawNeedQty())
                    .allocatedQty(0)
                    .weightPerBundle(item.getWeightPerBundle())
                    .piecesPerBundle(item.getPiecesPerBundle())
                    .minOrderBundles(item.getMinOrderBundles())
                    .dailyConsumption(item.getDailyConsumption())
                    .build());
        }

        double remaining = targetWeight;

        // Round 1: 60% for A+B urgency, by urgency then available days
        double r1Budget = targetWeight * 0.6;
        List<AllocResult> r1 = results.stream()
                .filter(r -> "A".equals(r.getUrgencyLevel()) || "B".equals(r.getUrgencyLevel()))
                .sorted(Comparator.comparingInt((AllocResult r) ->
                        "A".equals(r.getUrgencyLevel()) ? 0 : 1))
                .collect(Collectors.toList());
        remaining -= distributeRound(r1, r1Budget);

        // Round 2: 30% for remaining B + C, by daily consumption desc
        double r2Budget = targetWeight * 0.3;
        List<AllocResult> r2 = results.stream()
                .filter(r -> r.getAllocatedQty() < r.getRawNeedQty())
                .filter(r -> "B".equals(r.getUrgencyLevel()) || "C".equals(r.getUrgencyLevel()))
                .sorted(Comparator.comparingDouble(AllocResult::getDailyConsumption).reversed())
                .collect(Collectors.toList());
        remaining -= distributeRound(r2, Math.min(r2Budget, remaining));

        // Round 3: remaining 10% for all with gap
        if (remaining > 0) {
            List<AllocResult> r3 = results.stream()
                    .filter(r -> r.getAllocatedQty() < r.getRawNeedQty())
                    .sorted(Comparator.comparingDouble(r ->
                            -(r.getRawNeedQty() - r.getAllocatedQty())))
                    .collect(Collectors.toList());
            distributeRound(r3, remaining);
        }

        // Apply piece rounding
        for (AllocResult r : results) {
            if (r.getAllocatedQty() > 0 && r.getWeightPerBundle() > 0) {
                PiecesResult pr = roundToPieces(r.getAllocatedQty(), r.getWeightPerBundle(),
                        r.getPiecesPerBundle(), r.getMinOrderBundles(), r.getUrgencyLevel());
                r.setFinalPieces(pr.getPieces());
                r.setFinalWeight(pr.getWeight().doubleValue());
            }
        }

        return results;
    }

    private double distributeRound(List<AllocResult> items, double budget) {
        if (items.isEmpty() || budget <= 0) return 0;

        double totalNeed = items.stream().mapToDouble(r -> r.getRawNeedQty() - r.getAllocatedQty()).sum();
        double distributed = 0;

        for (AllocResult r : items) {
            double gap = r.getRawNeedQty() - r.getAllocatedQty();
            if (gap <= 0) continue;

            double share = totalNeed > 0 ? budget * (gap / totalNeed) : budget / items.size();
            share = Math.min(share, gap);
            r.setAllocatedQty(r.getAllocatedQty() + share);
            distributed += share;
        }
        return distributed;
    }

    // ==================== 阶段三：满载优化 ====================

    /**
     * 分析运输批次的满载状态
     */
    public LoadAnalysis analyzeLoad(String batchKey, String producer, String transportMode,
                                     double totalWeight, double fullLoadWeight,
                                     double minLoadWeight) {
        if (fullLoadWeight <= 0) fullLoadWeight = 33;
        String status;
        String desc;

        if (totalWeight < minLoadWeight) {
            status = "UNDER_MIN";
            desc = String.format("不足起运(最小%.0f吨)，建议合并或暂缓", minLoadWeight);
        } else if (totalWeight < fullLoadWeight * 0.85) {
            status = "PARTIAL";
            desc = String.format("可发运但未满载(%.0f/%.0f吨)，吨运费偏高", totalWeight, fullLoadWeight);
        } else if (totalWeight < fullLoadWeight) {
            double gap = fullLoadWeight - totalWeight;
            status = "NEAR_FULL";
            desc = String.format("差%.1f吨满载，建议加件凑满", gap);
        } else if (totalWeight < fullLoadWeight * 1.5) {
            status = "FULL";
            desc = "已满载";
        } else {
            int vehicles = (int) Math.ceil(totalWeight / fullLoadWeight);
            status = "MULTI";
            desc = String.format("建议拆为%d%s", vehicles,
                    "RAIL".equals(transportMode) ? "车皮" :
                            "SHIP".equals(transportMode) ? "船次" : "车");
        }

        return LoadAnalysis.builder()
                .batchKey(batchKey)
                .producer(producer)
                .transportMode(transportMode)
                .totalWeight(totalWeight)
                .fullLoadWeight(fullLoadWeight)
                .status(status)
                .statusDesc(desc)
                .build();
    }

    /**
     * 生成凑满载的具体建议
     */
    public String generateLoadSuggestion(LoadAnalysis analysis, String candidateProduct,
                                          double candidateWeightPerBundle) {
        if (!"NEAR_FULL".equals(analysis.getStatus())) return null;

        double gap = analysis.getFullLoadWeight() - analysis.getTotalWeight();
        int addPieces = (int) Math.ceil(gap / candidateWeightPerBundle);
        double addWeight = addPieces * candidateWeightPerBundle;

        String modeLabel = switch (analysis.getTransportMode()) {
            case "RAIL" -> "车皮";
            case "SHIP" -> "船";
            default -> "车";
        };

        return String.format("建议%s批次追加[%s] %d件(+%.1f吨)可凑满一%s",
                analysis.getProducer(), candidateProduct, addPieces, addWeight, modeLabel);
    }

    // ==================== 数据模型 ====================

    @Data
    @Builder
    public static class ItemInput {
        private Long productId;
        private double currentStock;
        private double inTransitQty;
        private double safetyStock;
        private double reorderPoint;
        private double maxStock;
        private double dailyConsumption;
        private int estTransitDays;
        private boolean includeInTransit;
    }

    @Data
    @Builder
    public static class ItemCalcResult {
        private Long productId;
        private String urgencyLevel;
        private double rawNeedQty;
        private double available;
        private double availableDays;
        private double dailyConsumption;
    }

    @Data
    @Builder
    public static class PiecesResult {
        private int pieces;
        private BigDecimal quantity;
        private BigDecimal weight;
    }

    @Data
    @Builder
    public static class AllocInput {
        private Long productId;
        private String urgencyLevel;
        private double rawNeedQty;
        private double weightPerBundle;
        private int piecesPerBundle;
        private int minOrderBundles;
        private double dailyConsumption;
    }

    @Data
    @Builder
    public static class AllocResult {
        private Long productId;
        private String urgencyLevel;
        private double rawNeedQty;
        private double allocatedQty;
        private double weightPerBundle;
        private int piecesPerBundle;
        private int minOrderBundles;
        private double dailyConsumption;
        private int finalPieces;
        private double finalWeight;
    }

    @Data
    @Builder
    public static class LoadAnalysis {
        private String batchKey;
        private String producer;
        private String transportMode;
        private double totalWeight;
        private double fullLoadWeight;
        private String status;
        private String statusDesc;
    }
}
