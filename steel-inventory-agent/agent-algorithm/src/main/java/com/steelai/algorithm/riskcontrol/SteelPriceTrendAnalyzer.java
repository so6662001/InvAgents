package com.steelai.algorithm.riskcontrol;

import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 价格趋势判断引擎（KC版 - 7日绝对值模型）
 *
 * 上涨：强上涨(≥50元+连涨3天) / 温和上涨(20~50元) / 平稳(±20元)
 * 下跌：暴跌(≥50元跌或单日≥30元) / 下跌(20~50元) / 弱跌(<20元)
 */
@Component
public class SteelPriceTrendAnalyzer {

    /**
     * @param dailyPrices 近7天每日价格（索引0=7天前，索引6=今天），单位：元/吨
     * @param dailyVolumes 近7天每日成交量（可为null）
     */
    public TrendResult analyze(List<Double> dailyPrices, List<Double> dailyVolumes) {
        if (dailyPrices == null || dailyPrices.size() < 2) {
            return TrendResult.builder().status("STABLE").change7d(0)
                    .consecutiveUpDays(0).consecutiveDownDays(0).maxSingleDayDrop(0)
                    .volumeTrend("UNKNOWN").advice("数据不足，无法判断趋势").build();
        }

        int size = dailyPrices.size();
        double todayPrice = dailyPrices.get(size - 1);
        double day7AgoPrice = dailyPrices.get(0);
        double change7d = todayPrice - day7AgoPrice;

        // 连涨/连跌天数
        int consecutiveUp = 0, consecutiveDown = 0;
        for (int i = size - 1; i >= 1; i--) {
            if (dailyPrices.get(i) > dailyPrices.get(i - 1)) {
                if (consecutiveDown == 0) consecutiveUp++;
                else break;
            } else if (dailyPrices.get(i) < dailyPrices.get(i - 1)) {
                if (consecutiveUp == 0) consecutiveDown++;
                else break;
            } else {
                break;
            }
        }

        // 近3天单日最大跌幅
        double maxDrop = 0;
        for (int i = Math.max(1, size - 3); i < size; i++) {
            double drop = dailyPrices.get(i - 1) - dailyPrices.get(i);
            if (drop > maxDrop) maxDrop = drop;
        }

        // 成交量趋势
        String volumeTrend = "UNKNOWN";
        if (dailyVolumes != null && dailyVolumes.size() >= 7) {
            double recent3 = 0, prev4 = 0;
            for (int i = size - 3; i < size; i++) recent3 += dailyVolumes.get(i);
            for (int i = 0; i < size - 3; i++) prev4 += dailyVolumes.get(i);
            recent3 /= 3; prev4 /= Math.max(size - 3, 1);
            if (prev4 > 0) {
                double ratio = recent3 / prev4;
                if (ratio > 1.2) volumeTrend = "UP";
                else if (ratio < 0.8) volumeTrend = "DOWN";
                else volumeTrend = "STABLE";
            }
        }

        // 趋势判断
        String status;
        String advice;

        if (change7d >= 50 && consecutiveUp >= 3) {
            status = "STRONG_UP";
            advice = "市场强势上涨，可适量补货，但注意控制总仓位";
        } else if (change7d >= 20) {
            status = "MILD_UP";
            advice = "可保持正常库存，不恐慌抛货";
        } else if (change7d > -20) {
            status = "STABLE";
            advice = "市场平稳，保持正常经营节奏";
        } else if (maxDrop >= 30 || change7d <= -50) {
            status = "CRASH";
            advice = "市场急跌，建议立即清理高库龄货源，暂停采购，快速回款";
        } else if (change7d <= -20) {
            status = "DOWN";
            advice = "加快出货，严控新货，清理高库龄库存";
        } else {
            status = "MILD_DOWN";
            advice = "价格有下行压力，建议控制采购节奏";
        }

        return TrendResult.builder()
                .status(status)
                .change7d(Math.round(change7d * 100) / 100.0)
                .consecutiveUpDays(consecutiveUp)
                .consecutiveDownDays(consecutiveDown)
                .maxSingleDayDrop(Math.round(maxDrop * 100) / 100.0)
                .volumeTrend(volumeTrend)
                .advice(advice)
                .build();
    }

    public String getStatusLabel(String status) {
        return switch (status) {
            case "STRONG_UP" -> "强上涨";
            case "MILD_UP" -> "温和上涨";
            case "STABLE" -> "平稳";
            case "MILD_DOWN" -> "弱跌";
            case "DOWN" -> "明显下跌";
            case "CRASH" -> "暴跌";
            default -> "未知";
        };
    }

    @Data
    @Builder
    public static class TrendResult {
        private String status;
        private double change7d;
        private int consecutiveUpDays;
        private int consecutiveDownDays;
        private double maxSingleDayDrop;
        private String volumeTrend;
        private String advice;
    }
}
