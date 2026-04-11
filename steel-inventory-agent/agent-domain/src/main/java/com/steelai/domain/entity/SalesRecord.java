package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 销售记录（从ERP同步）
 */
@Data
@TableName("inv_sales_record")
public class SalesRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long productId;

    private String orderNo;

    private LocalDate orderDate;

    /** 销售数量 */
    private BigDecimal quantity;

    /** 销售单价 */
    private BigDecimal price;

    /** 客户编码 */
    private String customerCode;

    /** 每单提货量 */
    private BigDecimal pickupQty;

    /** 区域 */
    private String region;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
