package com.steelai.domain.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 库存明细VO
 */
@Data
public class InventoryDetailVO {

    private Long productId;
    private String productCode;
    private String productName;
    private String category;
    private String spec;
    private String material;
    private String producer;

    /** 总库存量 */
    private BigDecimal totalQty;

    /** 可用库存量 */
    private BigDecimal availableQty;

    /** 安全库存量 */
    private BigDecimal safetyQty;

    /** 偏差比（当前/安全） */
    private BigDecimal deviationRate;

    /** 最大库龄 */
    private Integer maxStockAge;

    /** 库存状态 */
    private String status;

    /** 库存金额 */
    private BigDecimal stockValue;

    /** 仓库 */
    private String warehouseCode;

    /** 库位 */
    private String locationCode;

    /** 建议库位 */
    private String suggestedLocation;
}
