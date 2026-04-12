package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("mkt_user_preference")
public class UserPreference {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long userId;

    private Integer dailyReport;

    private Integer depreciationAlert;

    private Integer priceAlert;

    private Integer weeklyReport;

    private String preferredChannel;

    private Integer pushStartHour;

    private Integer pushEndHour;

    private Integer noWeekend;

    private LocalDate muteUntil;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
