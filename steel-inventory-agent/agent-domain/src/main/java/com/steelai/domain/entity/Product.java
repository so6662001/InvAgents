package com.steelai.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品（钢材规格）实体
 */
@Data
@TableName("inv_product")
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    /** 商品编码（ERP同步） */
    private String productCode;

    /** 商品名称，如：螺纹钢HRB400E Φ16*9m */
    private String productName;

    /** 品类：螺纹钢/线材/热卷等 */
    private String category;

    /** 规格，如：Φ16*9m */
    private String spec;

    /** 材质，如：HRB400E */
    private String material;

    /** 产地/钢厂 */
    private String producer;

    /** 单位：吨/件/支 */
    private String unit;

    /** 单件重量（吨） */
    private BigDecimal unitWeight;

    /** 每件支数/张数 */
    private Integer piecesPerBundle;

    /** 每件重量(吨) */
    private BigDecimal weightPerBundle;

    /** 最小起订件数 */
    private Integer minOrderBundles;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
