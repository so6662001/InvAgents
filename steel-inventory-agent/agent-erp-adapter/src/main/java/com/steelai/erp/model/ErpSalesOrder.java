package com.steelai.erp.model;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ErpSalesOrder {
    private String orderNo;
    private String productCode;
    private LocalDate orderDate;
    private BigDecimal quantity;
    private BigDecimal price;
    private String customerCode;
    private BigDecimal pickupQty;
}
