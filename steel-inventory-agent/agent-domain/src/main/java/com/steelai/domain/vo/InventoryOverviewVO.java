package com.steelai.domain.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 库存概览仪表板VO
 */
@Data
public class InventoryOverviewVO {

    /** 总库存量（吨） */
    private BigDecimal totalStock;

    /** 总库存品种数 */
    private Integer totalProducts;

    /** 积压库存量 */
    private BigDecimal backlogStock;

    /** 积压品种数 */
    private Integer backlogProducts;

    /** 滞销库存量 */
    private BigDecimal slowMovingStock;

    /** 滞销品种数 */
    private Integer slowMovingProducts;

    /** 缺货品种数 */
    private Integer shortageProducts;

    /** 库存总金额 */
    private BigDecimal totalValue;

    /** 平均库龄 */
    private Double avgStockAge;

    /** 今日预警数 */
    private Integer todayAlerts;
}
