package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 采购记录（从ERP同步）
 */
@Data
@TableName("inv_purchase_record")
public class PurchaseRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long productId;

    private String orderNo;

    private LocalDate orderDate;

    /** 采购数量 */
    private BigDecimal quantity;

    /** 采购单价 */
    private BigDecimal price;

    /** 供应商编码 */
    private String supplierCode;

    /** 预计到货日 */
    private LocalDate expectedArrivalDate;

    /** 实际到货日 */
    private LocalDate actualArrivalDate;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
