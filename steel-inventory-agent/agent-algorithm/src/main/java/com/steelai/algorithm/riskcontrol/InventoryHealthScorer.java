package com.steelai.algorithm.riskcontrol;

import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 库存健康度评分引擎（100分制，6指标加权）
 *
 * 1. 库龄占比(30分) 2. 跌价风险(20分) 3. 周转速度(20分)
 * 4. 滞销占比(10分) 5. 盈亏结构(10分) 6. 仓库集中度(10分)
 */
@Component
public class InventoryHealthScorer {

    public ScoreResult score(ScoreInput input) {
        List<String> risks = new ArrayList<>();

        // 1. 库龄占比（30分）
        double ageScore = calcAgeScore(input.getAge0to15Ratio(), input.getAge16to30Ratio(),
                input.getAge31to60Ratio(), input.getAgeOver60Ratio());
        if (input.getAgeOver60Ratio() > 0.1) risks.add("库龄偏高");

        // 2. 跌价风险（20分）
        double priceRiskScore = calcPriceRiskScore(input.getPriceChange7d());
        if (input.getPriceChange7d() < -50) risks.add("价格暴跌");
        else if (input.getPriceChange7d() < -30) risks.add("价格下跌");

        // 3. 周转速度（20分）
        double turnoverScore = calcTurnoverScore(input.getTurnoverDays());
        if (input.getTurnoverDays() > 30) risks.add("周转过慢");

        // 4. 滞销占比（10分）
        double slowMovingScore = calcSlowMovingScore(input.getSlowMovingRatio());
        if (input.getSlowMovingRatio() > 0.2) risks.add("滞销品过多");

        // 5. 盈亏结构（10分）
        double profitLossScore = calcProfitLossScore(input.getProfitRatio());
        if (input.getProfitRatio() < 0.5) risks.add("亏损占比过高");

        // 6. 仓库集中度（10分）
        double warehouseScore = calcWarehouseScore(input.getMaxWarehouseRatio());
        if (input.getMaxWarehouseRatio() > 0.7) risks.add("仓库过于集中");

        double total = ageScore + priceRiskScore + turnoverScore
                + slowMovingScore + profitLossScore + warehouseScore;

        String level;
        if (total >= 90) level = "HEALTHY";
        else if (total >= 70) level = "NORMAL";
        else level = "DANGER";

        return ScoreResult.builder()
                .totalScore(BigDecimal.valueOf(total).setScale(1, RoundingMode.HALF_UP))
                .scoreLevel(level)
                .ageScore(BigDecimal.valueOf(ageScore).setScale(1, RoundingMode.HALF_UP))
                .priceRiskScore(BigDecimal.valueOf(priceRiskScore).setScale(1, RoundingMode.HALF_UP))
                .turnoverScore(BigDecimal.valueOf(turnoverScore).setScale(1, RoundingMode.HALF_UP))
                .slowMovingScore(BigDecimal.valueOf(slowMovingScore).setScale(1, RoundingMode.HALF_UP))
                .profitLossScore(BigDecimal.valueOf(profitLossScore).setScale(1, RoundingMode.HALF_UP))
                .warehouseScore(BigDecimal.valueOf(warehouseScore).setScale(1, RoundingMode.HALF_UP))
                .riskItems(risks)
                .build();
    }

    /** 库龄占比→得分(满30) */
    private double calcAgeScore(double r0_15, double r16_30, double r31_60, double r60plus) {
        return r0_15 * 30 + r16_30 * 20 + r31_60 * 10 + r60plus * 0;
    }

    /** 跌价风险→得分(满20)：平稳20，跌≤30元10，跌>50元0，线性插值 */
    private double calcPriceRiskScore(double change7d) {
        if (change7d >= 0) return 20;
        double drop = Math.abs(change7d);
        if (drop <= 30) return 20 - (drop / 30.0) * 10;
        if (drop <= 50) return 10 - ((drop - 30) / 20.0) * 10;
        return 0;
    }

    /** 周转速度→得分(满20)：<15天20，15-30天线性，>30天0 */
    private double calcTurnoverScore(double turnoverDays) {
        if (turnoverDays <= 15) return 20;
        if (turnoverDays <= 30) return 20 - ((turnoverDays - 15) / 15.0) * 20;
        return 0;
    }

    /** 滞销占比→得分(满10)：<10%=10，10-20%=5，>20%=0 */
    private double calcSlowMovingScore(double ratio) {
        if (ratio < 0.10) return 10;
        if (ratio <= 0.20) return 5;
        return 0;
    }

    /** 盈亏结构→得分(满10)：>80%=10，50-80%=5，<50%=0 */
    private double calcProfitLossScore(double profitRatio) {
        if (profitRatio >= 0.80) return 10;
        if (profitRatio >= 0.50) return 5;
        return 0;
    }

    /** 仓库集中度→得分(满10)：≤30%=10，30-70%=5，>70%=0 */
    private double calcWarehouseScore(double maxRatio) {
        if (maxRatio <= 0.30) return 10;
        if (maxRatio <= 0.70) return 5;
        return 0;
    }

    @Data
    @Builder
    public static class ScoreInput {
        private double age0to15Ratio;
        private double age16to30Ratio;
        private double age31to60Ratio;
        private double ageOver60Ratio;
        private double priceChange7d;
        private double turnoverDays;
        private double slowMovingRatio;
        private double profitRatio;
        private double maxWarehouseRatio;
    }

    @Data
    @Builder
    public static class ScoreResult {
        private BigDecimal totalScore;
        private String scoreLevel;
        private BigDecimal ageScore;
        private BigDecimal priceRiskScore;
        private BigDecimal turnoverScore;
        private BigDecimal slowMovingScore;
        private BigDecimal profitLossScore;
        private BigDecimal warehouseScore;
        private List<String> riskItems;
    }
}
