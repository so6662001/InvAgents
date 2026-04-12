package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("analytics_event")
public class AnalyticsEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String userId;

    private String pagePath;

    private String eventType;

    private String eventName;

    private String eventTarget;

    private String eventParams;

    private LocalDateTime eventTime;

    private LocalDate createDate;
}
