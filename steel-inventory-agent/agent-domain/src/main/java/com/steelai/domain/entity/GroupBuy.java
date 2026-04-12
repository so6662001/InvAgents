package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("mkt_group_buy")
public class GroupBuy {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String groupCode;

    private String planType;

    private BigDecimal originalPrice;

    private BigDecimal groupPrice;

    private Integer maxMembers;

    private Integer currentMembers;

    private String status;

    private LocalDateTime expireTime;

    private Long creatorUserId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
