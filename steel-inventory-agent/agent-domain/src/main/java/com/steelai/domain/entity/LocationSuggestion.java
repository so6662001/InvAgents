package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库位建议实体 - 系统为每个规格推荐的最优摆放位置
 */
@Data
@TableName("inv_location_suggestion")
public class LocationSuggestion {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long productId;

    /** 建议仓库 */
    private String warehouseCode;

    /** 建议库位编码 */
    private String suggestedLocationCode;

    /** 建议区域 */
    private String suggestedZone;

    /** 优先级评分（越高越推荐） */
    private BigDecimal score;

    /** 日均出货量 */
    private BigDecimal dailyShipmentQty;

    /** 日均提单数 */
    private BigDecimal dailyOrderCount;

    /** 建议理由 */
    private String reason;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
