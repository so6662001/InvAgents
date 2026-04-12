package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("mkt_mentorship")
public class Mentorship {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long mentorUserId;

    private Long menteeUserId;

    private Long menteeTenantId;

    private String menteeStatus;

    private BigDecimal mentorTotalEarnings;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
