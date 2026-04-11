package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("inv_shipping_route")
public class ShippingRoute {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String producer;
    private String category;
    private String warehouseCode;
    private String transportMode;
    private BigDecimal fullLoadWeight;
    private BigDecimal minLoadWeight;
    private Integer estTransitDays;
    private BigDecimal freightPerTon;
    private BigDecimal fixedFreight;
    private Integer priority;
    private Integer enabled;
    private String remark;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
