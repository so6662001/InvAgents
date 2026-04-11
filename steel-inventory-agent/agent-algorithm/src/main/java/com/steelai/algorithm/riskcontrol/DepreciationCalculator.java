package com.steelai.algorithm.riskcontrol;

import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 库存贬值风险计算引擎
 * 单规格贬值 = 库存吨数 × max(成本价 - 当前区域成交价, 0)
 * 总贬值 = Σ所有亏损规格贬值金额
 */
@Component
public class DepreciationCalculator {

    public DepreciationResult calculate(List<StockItem> items, int consecutiveDropDays) {
        BigDecimal totalStockQty = BigDecimal.ZERO;
        BigDecimal totalCostAmount = BigDecimal.ZERO;
        BigDecimal totalDepreciation = BigDecimal.ZERO;
        int lossCount = 0, profitCount = 0;
        List<DepreciationDetail> details = new ArrayList<>();

        for (StockItem item : items) {
            BigDecimal qty = item.getQuantity();
            BigDecimal cost = item.getCostPrice();
            BigDecimal market = item.getMarketPrice();

            totalStockQty = totalStockQty.add(qty);
            totalCostAmount = totalCostAmount.add(qty.multiply(cost));

            BigDecimal diff = cost.subtract(market);
            if (diff.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal loss = qty.multiply(diff);
                totalDepreciation = totalDepreciation.add(loss);
                lossCount++;
                details.add(DepreciationDetail.builder()
                        .productId(item.getProductId())
                        .productName(item.getProductName())
                        .spec(item.getSpec())
                        .quantity(qty)
                        .costPrice(cost)
                        .marketPrice(market)
                        .depreciation(loss.negate())
                        .build());
            } else {
                profitCount++;
            }
        }

        BigDecimal rate = BigDecimal.ZERO;
        if (totalCostAmount.compareTo(BigDecimal.ZERO) > 0) {
            rate = totalDepreciation.divide(totalCostAmount, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100));
        }

        String riskLevel;
        if (rate.doubleValue() > 5 || consecutiveDropDays >= 7) {
            riskLevel = "CRITICAL";
        } else if (rate.doubleValue() > 2) {
            riskLevel = "MODERATE";
        } else {
            riskLevel = "LIGHT";
        }

        return DepreciationResult.builder()
                .totalStockQty(totalStockQty.setScale(4, RoundingMode.HALF_UP))
                .totalCostAmount(totalCostAmount.setScale(2, RoundingMode.HALF_UP))
                .totalDepreciation(totalDepreciation.negate().setScale(2, RoundingMode.HALF_UP))
                .depreciationRate(rate.setScale(2, RoundingMode.HALF_UP))
                .riskLevel(riskLevel)
                .lossSpecCount(lossCount)
                .profitSpecCount(profitCount)
                .consecutiveDropDays(consecutiveDropDays)
                .details(details)
                .build();
    }

    @Data
    @Builder
    public static class StockItem {
        private Long productId;
        private String productName;
        private String spec;
        private BigDecimal quantity;
        private BigDecimal costPrice;
        private BigDecimal marketPrice;
    }

    @Data
    @Builder
    public static class DepreciationResult {
        private BigDecimal totalStockQty;
        private BigDecimal totalCostAmount;
        private BigDecimal totalDepreciation;
        private BigDecimal depreciationRate;
        private String riskLevel;
        private int lossSpecCount;
        private int profitSpecCount;
        private int consecutiveDropDays;
        private List<DepreciationDetail> details;
    }

    @Data
    @Builder
    public static class DepreciationDetail {
        private Long productId;
        private String productName;
        private String spec;
        private BigDecimal quantity;
        private BigDecimal costPrice;
        private BigDecimal marketPrice;
        private BigDecimal depreciation;
    }
}
