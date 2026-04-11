package com.steelai.algorithm.analysis;

import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 库存分析器 - ABC分类分析 + 积压/滞销/缺货判定
 */
@Component
public class InventoryAnalyzer {

    private static final int BACKLOG_AGE_THRESHOLD = 30;

    /**
     * 判定库存状态
     */
    public InventoryJudgment judge(JudgmentInput input) {
        String status = "NORMAL";
        String level = "INFO";
        String message = "";
        String suggestion = "";

        BigDecimal currentQty = input.getCurrentQty() != null ? input.getCurrentQty() : BigDecimal.ZERO;
        BigDecimal safetyQty = input.getSafetyQty();
        int maxStockAge = input.getMaxStockAge();

        if (safetyQty != null && safetyQty.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal ratio = currentQty.divide(safetyQty, 4, RoundingMode.HALF_UP);

            if (currentQty.compareTo(safetyQty) < 0) {
                status = "SHORTAGE";
                double shortage = safetyQty.subtract(currentQty).doubleValue();
                if (ratio.doubleValue() < 0.5) {
                    level = "CRITICAL";
                    message = String.format("严重缺货！当前库存%.2f，安全库存%.2f，缺口%.2f",
                            currentQty.doubleValue(), safetyQty.doubleValue(), shortage);
                    suggestion = "建议立即采购补货，缺口量=" + String.format("%.2f", shortage);
                } else {
                    level = "WARN";
                    message = String.format("库存不足，当前%.2f，安全库存%.2f",
                            currentQty.doubleValue(), safetyQty.doubleValue());
                    suggestion = "建议安排采购，补货量=" + String.format("%.2f", shortage);
                }
            } else if (ratio.doubleValue() > 2.0) {
                status = "SLOW_MOVING";
                level = "WARN";
                message = String.format("滞销预警！当前库存%.2f，是安全库存的%.1f倍",
                        currentQty.doubleValue(), ratio.doubleValue());
                suggestion = "建议适当降价促销或减少采购量";
            } else if (ratio.doubleValue() > 1.5) {
                status = "SLOW_MOVING";
                level = "INFO";
                message = String.format("库存偏高，当前%.2f，安全库存%.2f",
                        currentQty.doubleValue(), safetyQty.doubleValue());
                suggestion = "建议关注库存消耗速度";
            }
        }

        if (maxStockAge >= BACKLOG_AGE_THRESHOLD && !"SHORTAGE".equals(status)) {
            if (maxStockAge >= 60) {
                status = "BACKLOG";
                level = "CRITICAL";
                message = String.format("严重积压！最大库龄%d天，建议尽快清仓", maxStockAge);
                suggestion = "建议降价5%-10%销售，或联系期货市场对冲";
            } else if (maxStockAge >= BACKLOG_AGE_THRESHOLD) {
                status = "BACKLOG";
                level = "WARN";
                message = String.format("积压预警，库龄已达%d天", maxStockAge);
                suggestion = "建议优先销售该批次库存";
            }
        }

        BigDecimal deviationRate = BigDecimal.ZERO;
        if (safetyQty != null && safetyQty.compareTo(BigDecimal.ZERO) > 0) {
            deviationRate = currentQty.subtract(safetyQty)
                    .divide(safetyQty, 4, RoundingMode.HALF_UP);
        }

        return InventoryJudgment.builder()
                .status(status)
                .level(level)
                .message(message)
                .suggestion(suggestion)
                .deviationRate(deviationRate)
                .build();
    }

    /**
     * ABC分类分析 - 按销售额/出货频率分类
     * A类：占总销售额70%的商品（约20%SKU）
     * B类：占总销售额20%的商品（约30%SKU）
     * C类：占总销售额10%的商品（约50%SKU）
     */
    public List<AbcClassification> classifyABC(List<AbcItem> items) {
        if (items == null || items.isEmpty()) return new ArrayList<>();
        double totalValue = items.stream().mapToDouble(AbcItem::getSalesValue).sum();
        if (totalValue <= 0) return new ArrayList<>();
        List<AbcItem> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparingDouble(AbcItem::getSalesValue).reversed());

        List<AbcClassification> result = new ArrayList<>();
        double cumulative = 0;
        for (AbcItem item : sorted) {
            cumulative += item.getSalesValue();
            double cumulativePercent = cumulative / totalValue;

            String grade;
            if (cumulativePercent <= 0.70) {
                grade = "A";
            } else if (cumulativePercent <= 0.90) {
                grade = "B";
            } else {
                grade = "C";
            }

            result.add(AbcClassification.builder()
                    .productId(item.getProductId())
                    .grade(grade)
                    .salesValue(item.getSalesValue())
                    .cumulativePercent(cumulativePercent)
                    .build());
        }
        return result;
    }

    @Data
    @Builder
    public static class JudgmentInput {
        private BigDecimal currentQty;
        private BigDecimal safetyQty;
        private int maxStockAge;
    }

    @Data
    @Builder
    public static class InventoryJudgment {
        private String status;
        private String level;
        private String message;
        private String suggestion;
        private BigDecimal deviationRate;
    }

    @Data
    @Builder
    public static class AbcItem {
        private Long productId;
        private double salesValue;
    }

    @Data
    @Builder
    public static class AbcClassification {
        private Long productId;
        private String grade;
        private double salesValue;
        private double cumulativePercent;
    }
}
