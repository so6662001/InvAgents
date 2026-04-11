package com.steelai.algorithm.procurement;

import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 装车配货优化器
 * 多供应商拼车 + 车辆约束 + 自学习推荐
 */
@Component
public class LoadingOptimizer {

    /**
     * 生成装车方案
     */
    public List<TruckPlan> optimize(LoadingInput input) {
        List<SupplierLoad> loads = input.getSupplierLoads();
        double maxWeight = input.getMaxWeight();
        double maxVolume = input.getMaxVolume() > 0 ? input.getMaxVolume() : Double.MAX_VALUE;
        double maxLength = input.getMaxLength() > 0 ? input.getMaxLength() : Double.MAX_VALUE;
        int maxSuppliers = input.getMaxSuppliers() > 0 ? input.getMaxSuppliers() : 3;

        // 按区域分组
        Map<String, List<SupplierLoad>> byRegion = loads.stream()
                .collect(Collectors.groupingBy(l ->
                        l.getRegion() != null ? l.getRegion() : "DEFAULT"));

        List<TruckPlan> plans = new ArrayList<>();
        int planSeq = 1;

        for (Map.Entry<String, List<SupplierLoad>> entry : byRegion.entrySet()) {
            String region = entry.getKey();
            List<SupplierLoad> regionLoads = new ArrayList<>(entry.getValue());

            // 单供应商满车优先
            Iterator<SupplierLoad> it = regionLoads.iterator();
            while (it.hasNext()) {
                SupplierLoad sl = it.next();
                if (sl.getTotalWeight() >= maxWeight * 0.85) {
                    TruckPlan plan = TruckPlan.builder()
                            .planSeq(planSeq++)
                            .region(region)
                            .supplierLoads(List.of(sl))
                            .supplierCount(1)
                            .totalWeight(sl.getTotalWeight())
                            .totalVolume(sl.getTotalVolume())
                            .totalLength(sl.getTotalLength())
                            .weightUtilization(sl.getTotalWeight() / maxWeight * 100)
                            .build();
                    plans.add(plan);
                    it.remove();
                }
            }

            // 拼车：贪心组合
            while (!regionLoads.isEmpty()) {
                List<SupplierLoad> truck = new ArrayList<>();
                double truckWeight = 0, truckVolume = 0, truckLength = 0;

                // 排序：重量大的优先装
                regionLoads.sort(Comparator.comparingDouble(SupplierLoad::getTotalWeight).reversed());

                for (Iterator<SupplierLoad> iter = regionLoads.iterator(); iter.hasNext(); ) {
                    if (truck.size() >= maxSuppliers) break;

                    SupplierLoad sl = iter.next();
                    double newWeight = truckWeight + sl.getTotalWeight();
                    double newVolume = truckVolume + sl.getTotalVolume();
                    double newLength = truckLength + sl.getTotalLength();

                    if (newWeight <= maxWeight && newVolume <= maxVolume && newLength <= maxLength) {
                        truck.add(sl);
                        truckWeight = newWeight;
                        truckVolume = newVolume;
                        truckLength = newLength;
                        iter.remove();
                    }
                }

                if (truck.isEmpty() && !regionLoads.isEmpty()) {
                    // 单个供应商超重，强制装一辆
                    truck.add(regionLoads.remove(0));
                    truckWeight = truck.get(0).getTotalWeight();
                }

                if (!truck.isEmpty()) {
                    // 查历史评分
                    String combo = truck.stream()
                            .map(s -> String.valueOf(s.getSupplierId()))
                            .sorted().collect(Collectors.joining(","));
                    double historyScore = getHistoryScore(combo, input.getHistoryScores());

                    plans.add(TruckPlan.builder()
                            .planSeq(planSeq++)
                            .region(region)
                            .supplierLoads(truck)
                            .supplierCount(truck.size())
                            .totalWeight(truckWeight)
                            .totalVolume(truckVolume)
                            .totalLength(truckLength)
                            .weightUtilization(maxWeight > 0 ? truckWeight / maxWeight * 100 : 0)
                            .supplierCombo(combo)
                            .historyScore(historyScore)
                            .build());
                }
            }
        }

        return plans;
    }

    /**
     * 计算自学习推荐分
     */
    public double calcRecommendScore(double avgOverallScore, int occurrenceCount,
                                      double avgWeightUtilization) {
        double dataTrust = Math.min(occurrenceCount / 10.0, 1.0);
        double utilBonus = Math.max(avgWeightUtilization - 80, 0) * 0.5;
        return avgOverallScore * dataTrust + utilBonus;
    }

    private double getHistoryScore(String combo, Map<String, Double> historyScores) {
        if (historyScores == null) return 60;
        return historyScores.getOrDefault(combo, 60.0);
    }

    @Data
    @Builder
    public static class LoadingInput {
        private List<SupplierLoad> supplierLoads;
        private double maxWeight;
        private double maxVolume;
        private double maxLength;
        private int maxSuppliers;
        private Map<String, Double> historyScores;
    }

    @Data
    @Builder
    public static class SupplierLoad {
        private Long supplierId;
        private String supplierName;
        private String region;
        private double totalWeight;
        private double totalVolume;
        private double totalLength;
        private int itemCount;
    }

    @Data
    @Builder
    public static class TruckPlan {
        private int planSeq;
        private String region;
        private List<SupplierLoad> supplierLoads;
        private int supplierCount;
        private double totalWeight;
        private double totalVolume;
        private double totalLength;
        private double weightUtilization;
        private String supplierCombo;
        private double historyScore;
    }
}
