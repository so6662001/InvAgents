package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("inv_settlement_config")
public class SettlementConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String settlementType;

    private String settlementName;

    private BigDecimal costRate;

    private Integer termDays;

    private Integer enabled;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
