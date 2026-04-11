package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("inv_vehicle_config")
public class VehicleConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String vehicleType;

    private String vehicleName;

    private BigDecimal maxWeight;

    private BigDecimal maxLength;

    private BigDecimal maxWidth;

    private BigDecimal maxHeight;

    private BigDecimal maxVolume;

    private Integer maxSuppliers;

    private BigDecimal freightBase;

    private BigDecimal freightPerKm;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
