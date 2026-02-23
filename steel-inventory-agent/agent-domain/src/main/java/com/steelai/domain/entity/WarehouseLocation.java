package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 仓库库位实体
 */
@Data
@TableName("inv_warehouse_location")
public class WarehouseLocation {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    /** 仓库编码 */
    private String warehouseCode;

    /** 库位编码 */
    private String locationCode;

    /** 区域：A/B/C */
    private String zone;

    /** 排 */
    private Integer rowNum;

    /** 列 */
    private Integer colNum;

    /** 层 */
    private Integer layerNum;

    /** 最大承载量（吨） */
    private BigDecimal maxCapacity;

    /** 当前占用量（吨） */
    private BigDecimal usedCapacity;

    /** 距离出货口的距离（米） */
    private BigDecimal distanceToExit;

    /** 是否可用 */
    private Integer enabled;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
