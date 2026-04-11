package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 月度统计快照 - 量价联合分析的数据基础
 */
@Data
@TableName("inv_monthly_stats")
public class MonthlyStats {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long productId;

    private Integer statYear;
    private Integer statMonth;

    /** 月销售总量 */
    private BigDecimal salesQty;
    /** 月销售总额 */
    private BigDecimal salesAmount;
    /** 月采购总量 */
    private BigDecimal purchaseQty;

    /** 月均价(元/吨) */
    private BigDecimal avgPrice;
    /** 月初价格 */
    private BigDecimal monthStartPrice;
    /** 月末价格 */
    private BigDecimal monthEndPrice;

    /** 价格动量(%)：(本月均价-上月均价)/上月均价×100 */
    private BigDecimal priceMomentum;
    /** 价格加速度(%)：本月动量-上月动量 */
    private BigDecimal priceAcceleration;
    /** 价格情境编码 P1-P5 */
    private String priceScenario;
    /** 需求还原系数 */
    private BigDecimal demandRestoreFactor;
    /** 还原后销量 = sales_qty × restore_factor */
    private BigDecimal restoredSalesQty;

    /** 月订单数 */
    private Integer orderCount;
    /** 平均每单提货量 */
    private BigDecimal avgPickupQty;
    /** 有销售的天数 */
    private Integer activeDays;
    /** 本月平均采购提前期(天) */
    private BigDecimal avgLeadTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
