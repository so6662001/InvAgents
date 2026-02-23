package com.steelai.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 采购员调整安全库存系数DTO
 */
@Data
public class SafetyStockCoefficientDTO {

    private Long productId;

    /** 系数，默认1.0，可在0.5-3.0间调整 */
    private BigDecimal coefficient;

    /** 调整理由 */
    private String reason;
}
