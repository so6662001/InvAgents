package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("inv_price_matrix_row")
public class PriceMatrixRow {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long templateId;

    private Integer rowOrder;

    private String specPattern;

    private String subLabel;

    private BigDecimal subMin;

    private BigDecimal subMax;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
