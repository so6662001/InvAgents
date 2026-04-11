package com.steelai.algorithm.riskcontrol;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 系统建议引擎 - 综合所有指标生成经营建议文案
 */
@Component
public class AdvisorEngine {

    public String generateAdvice(AdviceContext ctx) {
        String trend = ctx.getTrendStatus();
        String depreciation = ctx.getDepreciationLevel();
        double healthScore = ctx.getHealthScore();

        // 暴跌 + 高危贬值
        if ("CRASH".equals(trend) && "CRITICAL".equals(depreciation)) {
            return "市场急跌，库存贬值严重！建议立即清理全部高库龄货源，暂停一切采购，优先回款止损。";
        }

        // 暴跌 + 中度贬值
        if ("CRASH".equals(trend) && "MODERATE".equals(depreciation)) {
            return "市场暴跌，库存开始贬值，建议立即清理库龄＞30天货源，暂停采购，快速出货回款。";
        }

        // 下跌 + 高危贬值
        if ("DOWN".equals(trend) && "CRITICAL".equals(depreciation)) {
            return "价格持续下跌，库存贬值风险高，建议优先清理库龄＞45天货源，暂停高位补货，加快回款。";
        }

        // 下跌 + 中度贬值
        if ("DOWN".equals(trend) && "MODERATE".equals(depreciation)) {
            return "当前市场处于下跌通道，库存存在贬值扩大风险，建议优先清理库龄＞45天货源，暂停高位补货，快速回款。";
        }

        // 下跌 + 轻度贬值
        if ("DOWN".equals(trend) || "MILD_DOWN".equals(trend)) {
            return "价格有下行压力，建议加快出货节奏，控制采购节奏，关注高库龄货源。";
        }

        // 平稳 + 健康度低
        if ("STABLE".equals(trend) && healthScore < 70) {
            return "市场平稳但库存健康度偏低，建议优化库龄结构，清理滞销品种，改善周转效率。";
        }

        // 平稳 + 健康
        if ("STABLE".equals(trend)) {
            return "市场平稳，库存状态良好，保持正常经营节奏。";
        }

        // 温和上涨
        if ("MILD_UP".equals(trend)) {
            return "市场温和上涨，可保持正常库存水平，不恐慌抛货，按需补货即可。";
        }

        // 强上涨
        if ("STRONG_UP".equals(trend)) {
            if ("UP".equals(ctx.getVolumeTrend())) {
                return "市场强势上涨且成交量放大，可适量补货，但注意控制总仓位，防范追高风险。";
            }
            return "价格上涨但量能不足，谨慎追涨，小仓位试探性补货。";
        }

        return "市场行情正常，建议保持正常经营。";
    }

    public static class AdviceContext {
        private String trendStatus;
        private String depreciationLevel;
        private double healthScore;
        private String volumeTrend;

        public String getTrendStatus() { return trendStatus; }
        public void setTrendStatus(String v) { this.trendStatus = v; }
        public String getDepreciationLevel() { return depreciationLevel; }
        public void setDepreciationLevel(String v) { this.depreciationLevel = v; }
        public double getHealthScore() { return healthScore; }
        public void setHealthScore(double v) { this.healthScore = v; }
        public String getVolumeTrend() { return volumeTrend; }
        public void setVolumeTrend(String v) { this.volumeTrend = v; }
    }
}
