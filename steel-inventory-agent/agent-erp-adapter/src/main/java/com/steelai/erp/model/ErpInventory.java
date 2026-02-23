package com.steelai.erp.model;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ErpInventory {
    private String productCode;
    private String warehouseCode;
    private String locationCode;
    private String batchNo;
    private LocalDate inboundDate;
    private BigDecimal quantity;
    private BigDecimal availableQty;
    private BigDecimal costPrice;
}
