package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("inv_supplier_price")
public class SupplierPrice {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long supplierId;

    private Long productId;

    private String category;

    private String spec;

    private String material;

    private BigDecimal wallThickness;

    private BigDecimal tolerance;

    private BigDecimal basePrice;

    private BigDecimal acceptancePrice;

    private BigDecimal creditPrice;

    private BigDecimal processingFee;

    private LocalDate priceDate;

    private LocalDate validUntil;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
