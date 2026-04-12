package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("pay_order")
public class PayOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long userId;
    private String orderNo;
    private String channel;
    private String channelOrderNo;
    private String planType;
    private String orderType;
    private Integer periodMonths;
    private BigDecimal amount;
    private BigDecimal paidAmount;
    private String discountDesc;
    private String status;
    private LocalDateTime paidTime;
    private LocalDateTime expireTime;
    private LocalDate planStart;
    private LocalDate planEnd;
    private String shareCode;
    private String groupCode;
    private String bargainCode;
    private String recordHash;
    private String prevHash;
    private String remark;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
