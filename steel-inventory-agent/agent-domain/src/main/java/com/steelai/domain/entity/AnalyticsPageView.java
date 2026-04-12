package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("analytics_page_view")
public class AnalyticsPageView {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String userId;

    private String pagePath;

    private String pageName;

    private LocalDateTime enterTime;

    private LocalDateTime leaveTime;

    private Integer duration;

    private String fromPath;

    private String deviceType;

    private LocalDate createDate;
}
