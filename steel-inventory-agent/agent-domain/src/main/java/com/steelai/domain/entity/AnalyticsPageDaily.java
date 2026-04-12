package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("analytics_page_daily")
public class AnalyticsPageDaily {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private LocalDate statDate;

    private String pagePath;

    private String pageName;

    private Integer pv;

    private Integer uv;

    private Integer avgDuration;

    private Integer maxDuration;

    private Integer bounceCount;

    private Integer pcCount;

    private Integer h5Count;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
