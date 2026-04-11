package com.steelai.algorithm.analysis;

import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 行情分析引擎 - 三层降级：外部报价 → 企业成交 → 月度统计兜底
 */
@Slf4j
@Component
public class MarketTrendAnalyzer {

    /**
     * 分析某品类的行情趋势
     */
    public TrendResult analyze(TrendInput input) {
        double weeklyMomentum;
        String dataSource;

        if (input.getExternalRecentAvg() > 0 && input.getExternalPrevAvg() > 0) {
            weeklyMomentum = (input.getExternalRecentAvg() - input.getExternalPrevAvg())
                    / input.getExternalPrevAvg() * 100;
            dataSource = "market_price";
        } else if (input.getInternalRecentAvg() > 0 && input.getInternalPrevAvg() > 0) {
            weeklyMomentum = (input.getInternalRecentAvg() - input.getInternalPrevAvg())
                    / input.getInternalPrevAvg() * 100;
            dataSource = "internal_trade";
        } else if (input.getMonthlyMomentum() != null) {
            weeklyMomentum = input.getMonthlyMomentum() / 4.0;
            dataSource = "monthly_stats";
        } else {
            return TrendResult.builder()
                    .category(input.getCategory())
                    .weeklyMomentum(0)
                    .scenario("P3")
                    .trend("→")
                    .coefficientAdvice("1.0 ~ 1.2")
                    .dataSource("none")
                    .build();
        }

        String scenario = classifyScenario(weeklyMomentum);
        String trend = getTrendArrow(weeklyMomentum);
        String advice = getCoeffAdvice(scenario);

        return TrendResult.builder()
                .category(input.getCategory())
                .weeklyMomentum(Math.round(weeklyMomentum * 100) / 100.0)
                .scenario(scenario)
                .trend(trend)
                .coefficientAdvice(advice)
                .dataSource(dataSource)
                .build();
    }

    /**
     * 计算综合行情指数（按库存占比加权各品类动量）
     */
    public TrendResult computeOverall(List<TrendResult> categoryTrends,
                                       Map<String, Double> stockWeights) {
        if (categoryTrends == null || categoryTrends.isEmpty()) {
            return TrendResult.builder().category("综合").scenario("P3")
                    .weeklyMomentum(0).trend("→").coefficientAdvice("1.0 ~ 1.2")
                    .dataSource("none").build();
        }

        double totalWeight = 0, weightedMomentum = 0;
        for (TrendResult tr : categoryTrends) {
            double w = stockWeights.getOrDefault(tr.getCategory(), 1.0);
            weightedMomentum += tr.getWeeklyMomentum() * w;
            totalWeight += w;
        }
        double overallMomentum = totalWeight > 0 ? weightedMomentum / totalWeight : 0;

        String scenario = classifyScenario(overallMomentum);
        return TrendResult.builder()
                .category("综合")
                .weeklyMomentum(Math.round(overallMomentum * 100) / 100.0)
                .scenario(scenario)
                .trend(getTrendArrow(overallMomentum))
                .coefficientAdvice(getCoeffAdvice(scenario))
                .dataSource("weighted_composite")
                .build();
    }

    private String classifyScenario(double momentum) {
        if (momentum > 2.5) return "P1";
        if (momentum > 0.5) return "P2";
        if (momentum >= -0.5) return "P3";
        if (momentum >= -2.5) return "P4";
        return "P5";
    }

    private String getTrendArrow(double momentum) {
        if (momentum > 2.5) return "↑↑";
        if (momentum > 0.5) return "↑";
        if (momentum >= -0.5) return "→";
        if (momentum >= -2.5) return "↓";
        return "↓↓";
    }

    private String getCoeffAdvice(String scenario) {
        return switch (scenario) {
            case "P1" -> "1.5 ~ 2.0";
            case "P2" -> "1.2 ~ 1.5";
            case "P3" -> "1.0 ~ 1.2";
            case "P4" -> "0.8 ~ 1.0";
            case "P5" -> "0.6 ~ 0.8";
            default -> "1.0 ~ 1.2";
        };
    }

    @Data
    @Builder
    public static class TrendInput {
        private String category;
        private double externalRecentAvg;
        private double externalPrevAvg;
        private double internalRecentAvg;
        private double internalPrevAvg;
        private Double monthlyMomentum;
    }

    @Data
    @Builder
    public static class TrendResult {
        private String category;
        private double weeklyMomentum;
        private String scenario;
        private String trend;
        private String coefficientAdvice;
        private String dataSource;
    }
}
