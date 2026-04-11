package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("inv_price_matrix_template")
public class PriceMatrixTemplate {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String templateName;

    private String category;

    private String rowDimension;

    private String subDimension;

    private String supplierIds;

    private String creator;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
