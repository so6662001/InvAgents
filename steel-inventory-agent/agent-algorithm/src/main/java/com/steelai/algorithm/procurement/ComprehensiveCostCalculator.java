package com.steelai.algorithm.procurement;

import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 综合成本计算器
 *
 * 综合成本 = 货款单价 + 结算成本 - 余款抵扣 - 返利 + 运费分摊 + 加工费
 */
@Component
public class ComprehensiveCostCalculator {

    public CostResult calculate(CostInput input) {
        double unitPrice = input.getUnitPrice();

        // 结算成本 = 单价 × 资金成本率 × 账期天数 / 365
        double settlementCost = unitPrice * input.getCostRate() / 100.0
                * input.getTermDays() / 365.0;

        // 余款抵扣：有余款时，抵扣带来的资金成本节省折算为吨均减免
        double creditOffset = 0;
        if (input.getCreditBalance() > 0 && input.getQuantity() > 0) {
            double offsetAmount = Math.min(input.getCreditBalance(), unitPrice * input.getQuantity());
            creditOffset = offsetAmount * input.getCostRate() / 100.0
                    * input.getTermDays() / 365.0 / input.getQuantity();
        }

        double rebate = input.getRebatePerTon();
        double freightShare = input.getFreightPerTon();
        double processingFee = input.getProcessingFee();

        double comprehensiveCost = unitPrice + settlementCost - creditOffset
                - rebate + freightShare + processingFee;

        return CostResult.builder()
                .unitPrice(round(unitPrice))
                .settlementCost(round(settlementCost))
                .creditOffset(round(creditOffset))
                .rebate(round(rebate))
                .freightShare(round(freightShare))
                .processingFee(round(processingFee))
                .comprehensiveCost(round(comprehensiveCost))
                .totalAmount(round(comprehensiveCost * input.getQuantity()))
                .build();
    }

    private BigDecimal round(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    @Data
    @Builder
    public static class CostInput {
        private double unitPrice;
        private double costRate;
        private int termDays;
        private double creditBalance;
        private double quantity;
        private double rebatePerTon;
        private double freightPerTon;
        private double processingFee;
    }

    @Data
    @Builder
    public static class CostResult {
        private BigDecimal unitPrice;
        private BigDecimal settlementCost;
        private BigDecimal creditOffset;
        private BigDecimal rebate;
        private BigDecimal freightShare;
        private BigDecimal processingFee;
        private BigDecimal comprehensiveCost;
        private BigDecimal totalAmount;
    }
}
