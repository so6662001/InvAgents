package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("inv_loading_history")
public class LoadingHistory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String region;

    private String supplierCombo;

    private Integer supplierCount;

    private String vehicleType;

    private BigDecimal weightUtilization;

    private BigDecimal volumeUtilization;

    private BigDecimal timeEfficiency;

    private BigDecimal costEfficiency;

    private BigDecimal overallScore;

    private Integer occurrenceCount;

    private LocalDate lastUsed;

    private String feedback;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
