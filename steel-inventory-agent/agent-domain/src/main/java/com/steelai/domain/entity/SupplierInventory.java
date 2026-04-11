package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("inv_supplier_inventory")
public class SupplierInventory {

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

    private String producer;

    private BigDecimal availableQty;

    private Integer availablePieces;

    private BigDecimal weightPerPiece;

    private BigDecimal pieceLength;

    private BigDecimal pieceVolume;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
