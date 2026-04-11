package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("inv_market_price")
public class MarketPrice {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private LocalDate priceDate;
    private String category;
    private String spec;
    private String material;
    private String region;
    private BigDecimal price;
    private BigDecimal priceChange;
    private String dataSource;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
