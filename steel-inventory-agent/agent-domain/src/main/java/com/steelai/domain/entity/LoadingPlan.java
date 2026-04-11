package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("inv_loading_plan")
public class LoadingPlan {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String planNo;

    private Long reqId;

    private String vehicleType;

    private String region;

    private Integer supplierCount;

    private String supplierRoute;

    private BigDecimal totalWeight;

    private BigDecimal totalVolume;

    private BigDecimal totalLengthUsed;

    private BigDecimal totalCost;

    private BigDecimal freight;

    private String status;

    private BigDecimal efficiencyScore;

    private String feedback;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
