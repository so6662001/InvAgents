package com.steelai.domain.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 安全库存视图VO
 */
@Data
public class SafetyStockVO {

    private Long id;
    private Long productId;
    private String productCode;
    private String productName;
    private String category;
    private String spec;

    /** 系统标准安全库存 */
    private BigDecimal standardQty;

    /** 采购员系数 */
    private BigDecimal coefficient;

    /** 实际安全库存 */
    private BigDecimal actualQty;

    /** 再订货点 */
    private BigDecimal reorderPoint;

    /** 最大库存量 */
    private BigDecimal maxQty;

    /** 当前库存量 */
    private BigDecimal currentQty;

    /** 库存状态 */
    private String status;

    /** 算法版本 */
    private String algorithmVersion;

    /** 有效期 */
    private String periodRange;
}
