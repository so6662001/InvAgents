package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("inv_supplier")
public class Supplier {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String supplierCode;

    private String supplierName;

    private String region;

    private String address;

    private String contactPerson;

    private String phone;

    private String supplierType;

    private String defaultSettlement;

    private BigDecimal creditLimit;

    private BigDecimal creditBalance;

    private Integer enabled;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
