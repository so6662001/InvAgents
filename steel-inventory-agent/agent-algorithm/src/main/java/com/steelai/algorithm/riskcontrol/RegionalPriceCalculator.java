package com.steelai.algorithm.riskcontrol;

import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 区域真实成交价计算引擎
 * 近7天同区域同规格已出库有效订单的销量加权均价，排除异常大单/小单
 */
@Component
public class RegionalPriceCalculator {

    /**
     * 计算加权均价（排除异常单）
     */
    public PriceResult calculate(List<TradeRecord> trades) {
        if (trades == null || trades.isEmpty()) {
            return PriceResult.builder().avgPrice(BigDecimal.ZERO).totalQty(BigDecimal.ZERO).orderCount(0).build();
        }

        double totalQty = trades.stream().mapToDouble(TradeRecord::getQty).sum();
        double rawAvg = totalQty > 0
                ? trades.stream().mapToDouble(t -> t.getQty() * t.getPrice()).sum() / totalQty
                : 0;

        // 排除偏离均值>20%的异常单
        double lowerBound = rawAvg * 0.8;
        double upperBound = rawAvg * 1.2;

        double filteredQty = 0, filteredAmount = 0;
        int filteredCount = 0;
        for (TradeRecord t : trades) {
            if (t.getPrice() >= lowerBound && t.getPrice() <= upperBound) {
                filteredQty += t.getQty();
                filteredAmount += t.getQty() * t.getPrice();
                filteredCount++;
            }
        }

        BigDecimal avgPrice = filteredQty > 0
                ? BigDecimal.valueOf(filteredAmount / filteredQty).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return PriceResult.builder()
                .avgPrice(avgPrice)
                .totalQty(BigDecimal.valueOf(filteredQty).setScale(4, RoundingMode.HALF_UP))
                .orderCount(filteredCount)
                .build();
    }

    /**
     * 计算涨跌
     */
    public BigDecimal calcChange(BigDecimal current, BigDecimal previous) {
        if (current == null || previous == null || previous.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return current.subtract(previous).setScale(2, RoundingMode.HALF_UP);
    }

    @Data
    @Builder
    public static class TradeRecord {
        private double qty;
        private double price;
    }

    @Data
    @Builder
    public static class PriceResult {
        private BigDecimal avgPrice;
        private BigDecimal totalQty;
        private int orderCount;
    }
}
