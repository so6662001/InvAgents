package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("mkt_bargain")
public class Bargain {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String bargainCode;

    private Long userId;

    private BigDecimal originalPrice;

    private BigDecimal currentPrice;

    private BigDecimal floorPrice;

    private Integer cutCount;

    private Integer maxCuts;

    private String status;

    private LocalDateTime expireTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
