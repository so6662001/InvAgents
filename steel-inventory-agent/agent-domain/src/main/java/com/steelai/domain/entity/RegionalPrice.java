package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("inv_regional_price")
public class RegionalPrice {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private LocalDate priceDate;
    private Long productId;
    private String category;
    private String spec;
    private String material;
    private String region;
    private BigDecimal avgPrice;
    private BigDecimal totalQty;
    private Integer orderCount;
    private BigDecimal priceChange1d;
    private BigDecimal priceChange7d;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
