package com.steelai.erp.model;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ErpProduct {
    private String productCode;
    private String productName;
    private String category;
    private String spec;
    private String material;
    private String producer;
    private String unit;
    private BigDecimal unitWeight;
}
