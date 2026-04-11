package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("inv_purchase_requisition_item")
public class PurchaseRequisitionItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long reqId;
    private Long productId;
    private String producer;
    private BigDecimal currentStock;
    private BigDecimal safetyStock;
    private BigDecimal reorderPoint;
    private BigDecimal inTransitQty;
    private BigDecimal gapQty;
    private String urgencyLevel;
    private Integer pieces;
    private BigDecimal quantity;
    private BigDecimal weight;
    private BigDecimal estPrice;
    private BigDecimal estAmount;
    private String transportMode;
    private String transportBatch;
    private Integer estTransitDays;
    private BigDecimal estFreight;
    private Integer locked;
    private String remark;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
