package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("analytics_feature_daily")
public class AnalyticsFeatureDaily {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private LocalDate statDate;

    private String eventName;

    private String pagePath;

    private Integer triggerCount;

    private Integer userCount;

    private BigDecimal totalValue;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
