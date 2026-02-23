package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 库存明细实体 - 每条代表一批入库货物
 */
@Data
@TableName("inv_stock")
public class InventoryStock {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long productId;

    /** 仓库编码 */
    private String warehouseCode;

    /** 库位编码 */
    private String locationCode;

    /** 批次号 */
    private String batchNo;

    /** 入库日期 */
    private LocalDate inboundDate;

    /** 库存数量 */
    private BigDecimal quantity;

    /** 可用数量（扣除锁定） */
    private BigDecimal availableQty;

    /** 入库单价 */
    private BigDecimal costPrice;

    /** 库龄（天），由定时任务更新 */
    private Integer stockAge;

    /** 库存状态：0正常 1积压 2滞销 3缺货 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
