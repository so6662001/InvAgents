package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("inv_health_score")
public class HealthScore {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private LocalDate scoreDate;
    private BigDecimal totalScore;
    private String scoreLevel;
    private BigDecimal ageScore;
    private BigDecimal priceRiskScore;
    private BigDecimal turnoverScore;
    private BigDecimal slowMovingScore;
    private BigDecimal profitLossScore;
    private BigDecimal warehouseScore;
    private String riskItems;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
