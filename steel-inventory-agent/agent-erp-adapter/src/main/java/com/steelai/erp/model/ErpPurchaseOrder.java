package com.steelai.erp.model;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ErpPurchaseOrder {
    private String orderNo;
    private String productCode;
    private LocalDate orderDate;
    private BigDecimal quantity;
    private BigDecimal price;
    private String supplierCode;
    private LocalDate expectedArrivalDate;
    private LocalDate actualArrivalDate;
}
