package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存预警记录
 */
@Data
@TableName("inv_alert")
public class InventoryAlert {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long productId;

    /** 预警类型：BACKLOG/SLOW_MOVING/SHORTAGE */
    private String alertType;

    /** 预警等级：INFO/WARN/CRITICAL */
    private String alertLevel;

    /** 当前库存量 */
    private BigDecimal currentQty;

    /** 安全库存量 */
    private BigDecimal safetyQty;

    /** 偏差率 */
    private BigDecimal deviationRate;

    /** 预警内容 */
    private String message;

    /** 建议操作 */
    private String suggestion;

    /** 是否已处理 */
    private Integer handled;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
