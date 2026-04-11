package com.steelai.domain.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class ReplenishPreviewDTO {
    /** 基准模式 SAFETY_STOCK/CONSUMPTION */
    private String baseMode = "SAFETY_STOCK";
    /** 补货模式 COEFFICIENT/TOTAL_WEIGHT/TOTAL_BUDGET */
    private String replenishMode = "COEFFICIENT";
    private BigDecimal coefficient;
    private BigDecimal targetWeight;
    private BigDecimal targetAmount;
    /** 分摊策略 GAP_PRIORITY/BALANCED/SHORTAGE_ONLY */
    private String allocStrategy = "GAP_PRIORITY";
    private String category;
    private String warehouseCode;
    private String producer;
    private boolean includeInTransit = true;
}
