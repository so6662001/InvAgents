package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 安全库存配置实体
 */
@Data
@TableName("inv_safety_stock")
public class SafetyStock {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long productId;

    /** 系统计算的标准安全库存量 */
    private BigDecimal standardQty;

    /** 采购员设定系数（默认1.0，>1偏多，<1偏少） */
    private BigDecimal coefficient;

    /** 实际安全库存 = standardQty * coefficient */
    private BigDecimal actualQty;

    /** 最大库存量 */
    private BigDecimal maxQty;

    /** 再订货点 */
    private BigDecimal reorderPoint;

    /** 计算周期起始日 */
    private LocalDate periodStart;

    /** 计算周期结束日 */
    private LocalDate periodEnd;

    /** 算法版本，便于追溯 */
    private String algorithmVersion;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
