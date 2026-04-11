package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("inv_rebate_policy")
public class RebatePolicy {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long supplierId;

    private String category;

    private BigDecimal minQty;

    private BigDecimal maxQty;

    private BigDecimal rebatePerTon;

    private String rebateType;

    private LocalDate validStart;

    private LocalDate validEnd;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
