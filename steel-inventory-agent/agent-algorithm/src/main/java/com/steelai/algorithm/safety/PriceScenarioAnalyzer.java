package com.steelai.algorithm.safety;

import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 价格情境分析器
 *
 * 将价格动量映射为五级情境(P1-P5)，并计算对应的需求还原系数。
 *
 * P1: 急涨期(>+5%)  - 下游抢货囤货，销量虚高
 * P2: 温涨期(+1~+5%) - 正常需求+适度备货
 * P3: 平稳期(-1~+1%) - 真实需求驱动
 * P4: 温跌期(-5~-1%) - 客户观望，需求被压制
 * P5: 急跌期(<-5%)   - 恐慌性抛售或客户不提货
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PriceScenarioAnalyzer {

    private final SafetyStockConfig config;

    /**
     * 根据价格动量判定情境
     * @param priceMomentum 月度价格动量(%)，例如 +3.5 代表上涨3.5%
     */
    public String classifyScenario(double priceMomentum) {
        double[] t = config.getScenarioThresholds();
        if (priceMomentum <= t[0]) return "P5";
        if (priceMomentum <= t[1]) return "P4";
        if (priceMomentum <= t[2]) return "P3";
        if (priceMomentum <= t[3]) return "P2";
        return "P1";
    }

    /**
     * 获取情境对应的默认需求还原系数
     */
    public double getDefaultRestoreFactor(String scenario) {
        double[] factors = config.getScenarioRestoreFactors();
        return switch (scenario) {
            case "P1" -> factors[0];
            case "P2" -> factors[1];
            case "P3" -> factors[2];
            case "P4" -> factors[3];
            case "P5" -> factors[4];
            default -> 1.0;
        };
    }

    /**
     * 急跌期(P5)细化处理：根据当月销量与年均值的关系进一步判定
     *
     * @param scenario      初判情境
     * @param monthlySales  当月实际销量
     * @param yearlyAvgSales 全年月均销量
     */
    public double refineRestoreFactor(String scenario, double monthlySales, double yearlyAvgSales) {
        if (!"P5".equals(scenario) || yearlyAvgSales <= 0) {
            return getDefaultRestoreFactor(scenario);
        }

        double ratio = monthlySales / yearlyAvgSales;
        if (ratio > 1.3) {
            // 急跌期销量反而大增 → 恐慌性抛售，销量不可持续
            return 0.7;
        } else if (ratio < 0.7) {
            // 急跌期销量大幅下降 → 客户观望不提货，真实需求被压制
            return 1.25;
        }
        return 1.0;
    }

    /**
     * 获取情境在历史数据加权中的权重
     * 平稳期(P3)数据最有参考价值，极端期数据降权
     */
    public double getScenarioWeight(String scenario) {
        double[] weights = config.getScenarioWeights();
        return switch (scenario) {
            case "P1" -> weights[0];
            case "P2" -> weights[1];
            case "P3" -> weights[2];
            case "P4" -> weights[3];
            case "P5" -> weights[4];
            default -> 1.0;
        };
    }

    /**
     * 获取当前价格情境的前瞻修正系数
     * 涨价时保供(上调)，跌价时控仓(下调)
     */
    public double getCurrentScenarioFactor(String currentScenario) {
        double[] factors = config.getCurrentScenarioFactors();
        return switch (currentScenario) {
            case "P1" -> factors[0];
            case "P2" -> factors[1];
            case "P3" -> factors[2];
            case "P4" -> factors[3];
            case "P5" -> factors[4];
            default -> 1.0;
        };
    }

    /**
     * 计算价格波动修正系数（基于同期价格CV）
     * @param priceCV 近3年同期价格变异系数(小数形式，如0.08=8%)
     */
    public double getPriceVolatilityFactor(double priceCV) {
        if (priceCV <= 0.03) return 1.00;
        if (priceCV <= 0.08) return 1.05;
        if (priceCV <= 0.15) return 1.10;
        return 1.15 + (priceCV - 0.15) * 0.5;
    }

    /**
     * 计算价格动量
     * @param currentAvgPrice 当月均价
     * @param prevAvgPrice    上月均价
     * @return 动量百分比
     */
    public BigDecimal calcMomentum(BigDecimal currentAvgPrice, BigDecimal prevAvgPrice) {
        if (currentAvgPrice == null || prevAvgPrice == null
                || prevAvgPrice.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return currentAvgPrice.subtract(prevAvgPrice)
                .divide(prevAvgPrice, 6, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(4, RoundingMode.HALF_UP);
    }

    /**
     * 完整的月度情境分析
     */
    public ScenarioResult analyze(ScenarioInput input) {
        double momentum = input.getPriceMomentum();
        String scenario = classifyScenario(momentum);
        double restoreFactor = refineRestoreFactor(scenario,
                input.getMonthlySales(), input.getYearlyAvgSales());

        BigDecimal restoredQty = BigDecimal.valueOf(input.getMonthlySales() * restoreFactor)
                .setScale(4, RoundingMode.HALF_UP);

        return ScenarioResult.builder()
                .scenario(scenario)
                .restoreFactor(restoreFactor)
                .restoredSalesQty(restoredQty)
                .scenarioWeight(getScenarioWeight(scenario))
                .build();
    }

    @Data
    @Builder
    public static class ScenarioInput {
        private double priceMomentum;
        private double monthlySales;
        private double yearlyAvgSales;
    }

    @Data
    @Builder
    public static class ScenarioResult {
        private String scenario;
        private double restoreFactor;
        private BigDecimal restoredSalesQty;
        private double scenarioWeight;
    }
}
