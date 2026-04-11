package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("inv_depreciation_snapshot")
public class DepreciationSnapshot {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private LocalDate snapshotDate;
    private BigDecimal totalStockQty;
    private BigDecimal totalCostAmount;
    private BigDecimal totalDepreciation;
    private BigDecimal depreciationRate;
    private String riskLevel;
    private Integer lossSpecCount;
    private Integer profitSpecCount;
    private Integer consecutiveDropDays;
    private String detailJson;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
