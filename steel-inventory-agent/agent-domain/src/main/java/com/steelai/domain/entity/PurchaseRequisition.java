package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("inv_purchase_requisition")
public class PurchaseRequisition {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String reqNo;
    private LocalDate reqDate;
    private String baseMode;
    private String replenishMode;
    private BigDecimal coefficient;
    private BigDecimal targetWeight;
    private BigDecimal targetAmount;
    private String allocStrategy;
    private Integer totalItems;
    private Integer totalPieces;
    private BigDecimal totalWeight;
    private BigDecimal totalAmount;
    private BigDecimal totalFreight;
    private Integer transportBatches;
    private String status;
    private String creator;
    private String auditor;
    private LocalDateTime auditTime;
    private String remark;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
