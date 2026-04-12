package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("pay_order_log")
public class PayOrderLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private String orderNo;
    private String action;
    private String beforeStatus;
    private String afterStatus;
    private BigDecimal amount;
    private String channel;
    private String channelOrderNo;
    private String operator;
    private String operatorIp;
    private String recordHash;
    private String rawCallback;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
