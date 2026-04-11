package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("inv_loading_plan_item")
public class LoadingPlanItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long planId;

    private Long tenantId;

    private Long supplierId;

    private Long productId;

    private Integer pieces;

    private BigDecimal weight;

    private BigDecimal volume;

    private BigDecimal lengthUsed;

    private BigDecimal unitPrice;

    private String settlementType;

    private BigDecimal comprehensivePrice;

    private BigDecimal processingFee;

    private BigDecimal rebate;

    private BigDecimal freightShare;

    private BigDecimal totalCost;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
