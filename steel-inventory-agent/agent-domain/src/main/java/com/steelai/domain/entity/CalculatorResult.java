package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("mkt_calculator_result")
public class CalculatorResult {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String userId;

    private BigDecimal stockQty;

    private BigDecimal monthlyPurchase;

    private Integer supplierCount;

    private Integer monthlyTrips;

    private BigDecimal savePriceDrop;

    private BigDecimal saveComparison;

    private BigDecimal saveFreight;

    private BigDecimal saveEfficiency;

    private BigDecimal totalSave;

    private String recommendedPlan;

    private BigDecimal planCost;

    private BigDecimal roi;

    private Integer paybackDays;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
