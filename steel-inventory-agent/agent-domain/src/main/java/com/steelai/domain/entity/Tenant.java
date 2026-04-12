package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 租户（企业）实体
 */
@Data
@TableName("sys_tenant")
public class Tenant {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String companyName;

    private String contactPerson;

    private String phone;

    /** ERP类型标识：用友/金蝶/自研/其他 */
    private String erpType;

    /** ERP连接配置（JSON） */
    private String erpConfig;

    private Integer status;

    private String planType;
    private java.time.LocalDate planStart;
    private java.time.LocalDate planEnd;
    private Integer maxUsers;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
