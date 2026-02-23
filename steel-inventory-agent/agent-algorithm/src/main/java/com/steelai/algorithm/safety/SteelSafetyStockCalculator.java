package com.steelai.algorithm.safety;

import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 钢铁行业安全库存计算引擎
 *
 * 算法核心思路：改良的动态安全库存模型，融合钢铁行业特性
 *
 * 标准安全库存 = Z × √(LT × σ_d² + d² × σ_LT²) × 品类波动系数 × 季节系数
 *
 * 其中：
 * - Z = 服务水平对应的正态分布Z值（95% → 1.65, 99% → 2.33）
 * - LT = 平均采购提前期（天），钢铁行业通常7-14天
 * - σ_d = 日需求标准差
 * - d = 日均需求量
 * - σ_LT = 提前期标准差
 * - 品类波动系数 = 不同钢材品种的价格/需求波动特征
 * - 季节系数 = 钢铁行业季节性调整（旺季3-5月/9-11月上调，淡季下调）
 *
 * 再订货点 = d × LT + 安全库存
 * 最大库存 = 再订货点 + EOQ（经济订货批量）
 */
@Slf4j
@Component
public class SteelSafetyStockCalculator {

    public static final String ALGORITHM_VERSION = "v1.0-steel";

    /**
     * 计算安全库存
     */
    public SafetyStockResult calculate(SafetyStockInput input) {
        double avgDailyDemand = input.getAvgDailyDemand();
        double stdDailyDemand = input.getStdDailyDemand();
        double avgLeadTime = input.getAvgLeadTime();
        double stdLeadTime = input.getStdLeadTime();
        double serviceLevel = input.getServiceLevel();
        double volatilityFactor = input.getVolatilityFactor();
        int currentMonth = input.getCurrentMonth();

        double zScore = getZScore(serviceLevel);
        double seasonFactor = getSeasonFactor(currentMonth);

        // 核心公式：Safety Stock = Z × √(LT×σd² + d²×σLT²) × volatility × season
        double varianceTerm = avgLeadTime * Math.pow(stdDailyDemand, 2)
                + Math.pow(avgDailyDemand, 2) * Math.pow(stdLeadTime, 2);
        double baseSafetyStock = zScore * Math.sqrt(varianceTerm);
        double adjustedSafetyStock = baseSafetyStock * volatilityFactor * seasonFactor;

        // 价格波动补偿：钢价波动大时增加安全库存缓冲
        if (input.getPriceVolatilityRate() > 0.05) {
            adjustedSafetyStock *= (1 + input.getPriceVolatilityRate() * 0.5);
        }

        // 最小安全库存：至少满足3天需求
        double minSafetyStock = avgDailyDemand * 3;
        adjustedSafetyStock = Math.max(adjustedSafetyStock, minSafetyStock);

        double reorderPoint = avgDailyDemand * avgLeadTime + adjustedSafetyStock;

        // EOQ经济批量 = √(2DS/H)，D=年需求，S=每次订货成本，H=单位持有成本
        double annualDemand = avgDailyDemand * 365;
        double orderCost = input.getOrderCost() > 0 ? input.getOrderCost() : 500;
        double holdingCost = input.getHoldingCostPerUnit() > 0 ? input.getHoldingCostPerUnit()
                : avgDailyDemand * input.getUnitPrice() * 0.15 / 365;
        double eoq = holdingCost > 0 ? Math.sqrt(2 * annualDemand * orderCost / holdingCost) : avgDailyDemand * 14;

        // 最大库存 = 再订货点 + EOQ
        double maxStock = reorderPoint + eoq;

        log.info("安全库存计算 - 品种: {}, Z={}, 日均需求={}, 提前期={}, 安全库存={}, ROP={}, 最大库存={}",
                input.getProductName(), zScore, avgDailyDemand, avgLeadTime,
                adjustedSafetyStock, reorderPoint, maxStock);

        return SafetyStockResult.builder()
                .standardSafetyStock(round(adjustedSafetyStock))
                .reorderPoint(round(reorderPoint))
                .maxStock(round(maxStock))
                .eoq(round(eoq))
                .seasonFactor(seasonFactor)
                .algorithmVersion(ALGORITHM_VERSION)
                .build();
    }

    /**
     * 基于历史销售数据计算统计量
     */
    public DemandStats computeDemandStats(double[] dailyDemands) {
        DescriptiveStatistics stats = new DescriptiveStatistics();
        for (double d : dailyDemands) {
            stats.addValue(d);
        }

        return DemandStats.builder()
                .mean(stats.getMean())
                .standardDeviation(stats.getStandardDeviation())
                .max(stats.getMax())
                .min(stats.getMin())
                .median(stats.getPercentile(50))
                .cv(stats.getMean() > 0 ? stats.getStandardDeviation() / stats.getMean() : 0)
                .build();
    }

    /**
     * 钢铁行业季节系数
     * 旺季（3-5月、9-11月）：上调10%-15%
     * 淡季（1-2月春节、7-8月高温）：下调10%-15%
     */
    private double getSeasonFactor(int month) {
        return switch (month) {
            case 1, 2 -> 0.85;    // 春节淡季
            case 3, 4, 5 -> 1.15; // 春季开工旺季
            case 6 -> 1.0;        // 过渡期
            case 7, 8 -> 0.9;     // 高温淡季
            case 9, 10, 11 -> 1.10; // 金九银十旺季
            case 12 -> 0.95;      // 年底收尾
            default -> 1.0;
        };
    }

    /**
     * 服务水平对应Z值
     */
    private double getZScore(double serviceLevel) {
        if (serviceLevel >= 0.99) return 2.33;
        if (serviceLevel >= 0.975) return 1.96;
        if (serviceLevel >= 0.95) return 1.65;
        if (serviceLevel >= 0.90) return 1.28;
        if (serviceLevel >= 0.85) return 1.04;
        return 0.84;
    }

    private BigDecimal round(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP);
    }

    @Data
    @Builder
    public static class SafetyStockInput {
        private String productName;
        private double avgDailyDemand;
        private double stdDailyDemand;
        private double avgLeadTime;
        private double stdLeadTime;
        /** 服务水平 0.90 ~ 0.99，默认0.95 */
        private double serviceLevel;
        /** 品类波动系数 */
        private double volatilityFactor;
        /** 当前月份 1-12 */
        private int currentMonth;
        /** 价格波动率 */
        private double priceVolatilityRate;
        /** 单次订货成本 */
        private double orderCost;
        /** 单位持有成本(元/吨/天) */
        private double holdingCostPerUnit;
        /** 商品单价 */
        private double unitPrice;
    }

    @Data
    @Builder
    public static class SafetyStockResult {
        private BigDecimal standardSafetyStock;
        private BigDecimal reorderPoint;
        private BigDecimal maxStock;
        private BigDecimal eoq;
        private double seasonFactor;
        private String algorithmVersion;
    }

    @Data
    @Builder
    public static class DemandStats {
        private double mean;
        private double standardDeviation;
        private double max;
        private double min;
        private double median;
        /** 变异系数 CV = σ/μ */
        private double cv;
    }
}
