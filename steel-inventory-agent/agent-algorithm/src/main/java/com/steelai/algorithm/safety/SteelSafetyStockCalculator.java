package com.steelai.algorithm.safety;

import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.apache.commons.math3.stat.regression.SimpleRegression;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 钢铁行业安全库存计算引擎 v2.0 - 量价联合模型
 *
 * 算法公式：
 * 标准安全库存 = Z × σ_combined × 动态品类系数 × 动态季节系数
 *             × 趋势修正系数 × 当前情境修正系数
 *
 * 核心改进（vs v1.0）：
 * 1. 动态季节系数：基于3年同期还原后需求计算，替代硬编码
 * 2. 趋势修正：基于还原后需求的线性回归，去除价格干扰
 * 3. 组合波动率：近期σ + 历史需求σ + 价格不确定性σ 三维融合
 * 4. 价格情境前瞻：涨时保供，跌时控仓
 * 5. 动态品类系数：默认值 × 企业自身CV修正
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SteelSafetyStockCalculator {

    public static final String ALGORITHM_VERSION = "v2.0-steel-pv";

    private final SafetyStockConfig config;

    /**
     * v2.0 完整量价联合安全库存计算
     */
    public SafetyStockResult calculateV2(SafetyStockInputV2 input) {
        double zScore = getZScore(input.getServiceLevel());
        double avgDailyDemand = input.getAvgDailyDemand();

        // ---- Step 1: 动态季节系数 ----
        double seasonFactor = computeDynamicSeasonFactor(input.getHistoricalMonths(),
                input.getCurrentMonth(), input.getYearWeights());

        // ---- Step 2: 趋势修正系数 ----
        double trendFactor = computeTrendFactor(input.getHistoricalMonths());

        // ---- Step 3: 组合波动率 ----
        double sigmaRecent = input.getRecentStdDailyDemand();
        double sigmaHistorical = computeHistoricalDemandStd(input.getHistoricalMonths());
        double sigmaPriceUncertainty = computePriceUncertaintySigma(
                avgDailyDemand, input.getHistoricalMonths(), input.getPriceElasticity());

        double w1 = config.getRecentWeight();
        double w2 = config.getHistoricalWeight();
        double w3 = config.getPriceUncertaintyWeight();
        double sigmaCombined = Math.sqrt(
                w1 * sigmaRecent * sigmaRecent
              + w2 * sigmaHistorical * sigmaHistorical
              + w3 * sigmaPriceUncertainty * sigmaPriceUncertainty);

        // ---- Step 4: 动态品类系数 ----
        double categoryFactor = computeDynamicCategoryFactor(
                input.getDefaultCategoryFactor(), input.getHistoricalMonths(), input.getAllProductAvgCV());

        // ---- Step 5: 价格波动修正 ----
        double priceVolFactor = computePriceVolatilityFactor(input.getHistoricalMonths());

        // ---- Step 6: 当前情境前瞻修正 ----
        double currentScenarioFactor = input.getCurrentScenarioFactor();

        // ---- Step 7: 提前期参数 ----
        double avgLeadTime = input.getAvgLeadTime();
        double stdLeadTime = input.getStdLeadTime();

        // ---- 核心公式 ----
        double varianceTerm = avgLeadTime * sigmaCombined * sigmaCombined
                + avgDailyDemand * avgDailyDemand * stdLeadTime * stdLeadTime;
        double baseSS = zScore * Math.sqrt(varianceTerm);

        double finalSS = baseSS * categoryFactor * seasonFactor
                * trendFactor * priceVolFactor * currentScenarioFactor;

        double minSS = avgDailyDemand * config.getMinSafetyDays();
        finalSS = Math.max(finalSS, minSS);

        // ---- 再订货点 & EOQ ----
        double reorderPoint = avgDailyDemand * avgLeadTime + finalSS;

        double annualDemand = avgDailyDemand * 365;
        double orderCost = input.getOrderCost() > 0 ? input.getOrderCost() : config.getDefaultOrderCost();
        double unitPrice = input.getUnitPrice() > 0 ? input.getUnitPrice() : 4000;
        double holdingCost = input.getHoldingCostPerUnit() > 0 ? input.getHoldingCostPerUnit()
                : unitPrice * 0.15 / 365;
        double eoq = holdingCost > 0
                ? Math.sqrt(2 * annualDemand * orderCost / holdingCost)
                : avgDailyDemand * 14;
        double maxStock = reorderPoint + eoq;

        log.info("安全库存v2计算 - 品种:{}, Z={:.2f}, 日均需求={:.2f}, " +
                        "季节={:.3f}, 趋势={:.3f}, 品类={:.3f}, 价波={:.3f}, 情境={:.3f}, " +
                        "σ(近={:.2f},史={:.2f},价={:.2f},合={:.2f}), " +
                        "安全库存={:.2f}, ROP={:.2f}, Max={:.2f}",
                input.getProductName(), zScore, avgDailyDemand,
                seasonFactor, trendFactor, categoryFactor, priceVolFactor, currentScenarioFactor,
                sigmaRecent, sigmaHistorical, sigmaPriceUncertainty, sigmaCombined,
                finalSS, reorderPoint, maxStock);

        return SafetyStockResult.builder()
                .standardSafetyStock(round(finalSS))
                .reorderPoint(round(reorderPoint))
                .maxStock(round(maxStock))
                .eoq(round(eoq))
                .seasonFactor(seasonFactor)
                .trendFactor(trendFactor)
                .categoryFactor(categoryFactor)
                .priceVolatilityFactor(priceVolFactor)
                .currentScenarioFactor(currentScenarioFactor)
                .sigmaCombined(round(sigmaCombined))
                .algorithmVersion(ALGORITHM_VERSION)
                .build();
    }

    /**
     * v1.0 兼容入口（降级场景：无历史数据时退化到v1逻辑）
     */
    public SafetyStockResult calculateV1Fallback(SafetyStockInputV1 input) {
        double zScore = getZScore(input.getServiceLevel());
        double seasonFactor = getStaticSeasonFactor(input.getCurrentMonth());

        double varianceTerm = input.getAvgLeadTime() * Math.pow(input.getStdDailyDemand(), 2)
                + Math.pow(input.getAvgDailyDemand(), 2) * Math.pow(input.getStdLeadTime(), 2);
        double baseSS = zScore * Math.sqrt(varianceTerm);
        double finalSS = baseSS * input.getVolatilityFactor() * seasonFactor;

        if (input.getPriceVolatilityRate() > 0.05) {
            finalSS *= (1 + input.getPriceVolatilityRate() * 0.5);
        }

        double minSS = input.getAvgDailyDemand() * config.getMinSafetyDays();
        finalSS = Math.max(finalSS, minSS);

        double rop = input.getAvgDailyDemand() * input.getAvgLeadTime() + finalSS;
        double annualD = input.getAvgDailyDemand() * 365;
        double oc = input.getOrderCost() > 0 ? input.getOrderCost() : config.getDefaultOrderCost();
        double hc = input.getUnitPrice() * 0.15 / 365;
        double eoq = hc > 0 ? Math.sqrt(2 * annualD * oc / hc) : input.getAvgDailyDemand() * 14;

        return SafetyStockResult.builder()
                .standardSafetyStock(round(finalSS))
                .reorderPoint(round(rop))
                .maxStock(round(rop + eoq))
                .eoq(round(eoq))
                .seasonFactor(seasonFactor)
                .trendFactor(1.0)
                .categoryFactor(input.getVolatilityFactor())
                .priceVolatilityFactor(1.0)
                .currentScenarioFactor(1.0)
                .sigmaCombined(round(input.getStdDailyDemand()))
                .algorithmVersion("v1.0-fallback")
                .build();
    }

    // ========== 内部算法模块 ==========

    /**
     * 动态季节系数
     * 使用3年同期还原后需求的加权均值 / 全年月均值
     * 权重 = yearWeight × scenarioWeight
     */
    private double computeDynamicSeasonFactor(List<HistoricalMonth> months,
                                              int targetMonth, double[] yearWeights) {
        if (months == null || months.isEmpty()) {
            return getStaticSeasonFactor(targetMonth);
        }

        double weightedSum = 0, totalWeight = 0;
        double allWeightedSum = 0, allTotalWeight = 0;

        int currentYear = java.time.LocalDate.now().getYear();

        for (HistoricalMonth m : months) {
            int yearIndex = currentYear - m.getYear();
            if (yearIndex < 0 || yearIndex >= yearWeights.length) continue;
            double yw = yearWeights[yearIndex];
            double sw = m.getScenarioWeight();
            double compositeWeight = yw * sw;

            double restored = m.getRestoredSalesQty();
            allWeightedSum += restored * compositeWeight;
            allTotalWeight += compositeWeight;

            if (m.getMonth() == targetMonth) {
                weightedSum += restored * compositeWeight;
                totalWeight += compositeWeight;
            }
        }

        if (totalWeight <= 0 || allTotalWeight <= 0) {
            return getStaticSeasonFactor(targetMonth);
        }

        double targetMonthAvg = weightedSum / totalWeight;
        double overallMonthAvg = allWeightedSum / allTotalWeight;

        if (overallMonthAvg <= 0) return 1.0;

        double factor = targetMonthAvg / overallMonthAvg;
        return Math.max(0.7, Math.min(1.5, factor));
    }

    /**
     * 趋势修正系数
     * 对还原后需求做线性回归，计算标准化斜率
     */
    private double computeTrendFactor(List<HistoricalMonth> months) {
        if (months == null || months.size() < 2) return 1.0;

        SimpleRegression regression = new SimpleRegression();
        for (int i = 0; i < months.size(); i++) {
            regression.addData(i, months.get(i).getRestoredSalesQty());
        }

        if (regression.getN() < 2) return 1.0;

        double slope = regression.getSlope();
        double mean = months.stream().mapToDouble(HistoricalMonth::getRestoredSalesQty).average().orElse(1);
        if (mean <= 0) return 1.0;

        double normalizedSlope = slope / mean;
        double trendFactor = 1.0 + config.getTrendSensitivity() * normalizedSlope;
        return Math.max(config.getTrendMin(), Math.min(config.getTrendMax(), trendFactor));
    }

    /**
     * 历史还原后需求的标准差（转为日级别）
     */
    private double computeHistoricalDemandStd(List<HistoricalMonth> months) {
        if (months == null || months.size() < 2) return 0;

        DescriptiveStatistics stats = new DescriptiveStatistics();
        for (HistoricalMonth m : months) {
            double dailyAvg = m.getRestoredSalesQty() / Math.max(m.getActiveDays(), 20);
            stats.addValue(dailyAvg);
        }
        return stats.getStandardDeviation();
    }

    /**
     * 价格不确定性引入的需求波动 σ_price = d̄ × σ_priceChange × |γ|
     */
    private double computePriceUncertaintySigma(double avgDailyDemand,
                                                 List<HistoricalMonth> months,
                                                 double elasticity) {
        if (months == null || months.size() < 2) return 0;

        DescriptiveStatistics priceStats = new DescriptiveStatistics();
        for (HistoricalMonth m : months) {
            if (m.getPriceMomentum() != 0) {
                priceStats.addValue(m.getPriceMomentum() / 100.0);
            }
        }
        if (priceStats.getN() < 2) return 0;

        double sigmaPrice = priceStats.getStandardDeviation();
        return avgDailyDemand * sigmaPrice * Math.abs(elasticity);
    }

    /**
     * 动态品类系数 = 默认品类系数 × (本品CV / 全品种平均CV)
     * 约束在 [0.6, 2.0] 范围
     */
    private double computeDynamicCategoryFactor(double defaultFactor,
                                                 List<HistoricalMonth> months,
                                                 double allProductAvgCV) {
        if (months == null || months.size() < 3 || allProductAvgCV <= 0) {
            return defaultFactor;
        }

        DescriptiveStatistics stats = new DescriptiveStatistics();
        for (HistoricalMonth m : months) {
            stats.addValue(m.getRestoredSalesQty());
        }
        double mean = stats.getMean();
        double cv = mean > 0 ? stats.getStandardDeviation() / mean : 0;

        double ratio = cv / allProductAvgCV;
        double dynamicFactor = defaultFactor * ratio;
        return Math.max(0.6, Math.min(2.0, dynamicFactor));
    }

    /**
     * 价格波动修正系数（基于同期价格CV）
     */
    private double computePriceVolatilityFactor(List<HistoricalMonth> months) {
        if (months == null || months.size() < 2) return 1.0;

        DescriptiveStatistics stats = new DescriptiveStatistics();
        for (HistoricalMonth m : months) {
            if (m.getAvgPrice() > 0) {
                stats.addValue(m.getAvgPrice());
            }
        }
        if (stats.getN() < 2 || stats.getMean() <= 0) return 1.0;

        double cv = stats.getStandardDeviation() / stats.getMean();

        if (cv <= 0.03) return 1.00;
        if (cv <= 0.08) return 1.05;
        if (cv <= 0.15) return 1.10;
        return 1.15 + (cv - 0.15) * 0.5;
    }

    /**
     * v1.0 静态季节系数（降级时使用）
     */
    private double getStaticSeasonFactor(int month) {
        return switch (month) {
            case 1, 2 -> 0.85;
            case 3, 4, 5 -> 1.15;
            case 6 -> 1.0;
            case 7, 8 -> 0.9;
            case 9, 10, 11 -> 1.10;
            case 12 -> 0.95;
            default -> 1.0;
        };
    }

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

    /**
     * 基于历史销售数据计算统计量（保留，供近期数据分析使用）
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

    // ========== 数据模型 ==========

    /**
     * 历史月度数据（已完成情境标注和需求还原）
     */
    @Data
    @Builder
    public static class HistoricalMonth {
        private int year;
        private int month;
        private double actualSalesQty;
        private double restoredSalesQty;
        private double avgPrice;
        private double priceMomentum;
        private String priceScenario;
        private double scenarioWeight;
        private int activeDays;
        private double avgLeadTime;
    }

    /** v2.0 输入 */
    @Data
    @Builder
    public static class SafetyStockInputV2 {
        private String productName;
        private double avgDailyDemand;
        private double recentStdDailyDemand;
        private double avgLeadTime;
        private double stdLeadTime;
        private double serviceLevel;
        private int currentMonth;
        private double defaultCategoryFactor;
        private double priceElasticity;
        private double currentScenarioFactor;
        private double allProductAvgCV;
        private double orderCost;
        private double holdingCostPerUnit;
        private double unitPrice;
        private double[] yearWeights;
        private List<HistoricalMonth> historicalMonths;
    }

    /** v1.0 兼容输入 */
    @Data
    @Builder
    public static class SafetyStockInputV1 {
        private String productName;
        private double avgDailyDemand;
        private double stdDailyDemand;
        private double avgLeadTime;
        private double stdLeadTime;
        private double serviceLevel;
        private double volatilityFactor;
        private int currentMonth;
        private double priceVolatilityRate;
        private double orderCost;
        private double unitPrice;
    }

    /** 输出结果 */
    @Data
    @Builder
    public static class SafetyStockResult {
        private BigDecimal standardSafetyStock;
        private BigDecimal reorderPoint;
        private BigDecimal maxStock;
        private BigDecimal eoq;
        private double seasonFactor;
        private double trendFactor;
        private double categoryFactor;
        private double priceVolatilityFactor;
        private double currentScenarioFactor;
        private BigDecimal sigmaCombined;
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
        private double cv;
    }
}
