package com.steelai.domain.vo;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class ReplenishItemVO {
    private Long productId;
    private String productCode;
    private String productName;
    private String category;
    private String spec;
    private String material;
    private String producer;
    private BigDecimal currentStock;
    private BigDecimal safetyStock;
    private BigDecimal reorderPoint;
    private BigDecimal maxStock;
    private BigDecimal inTransitQty;
    private BigDecimal gapQty;
    private BigDecimal availableDays;
    private String urgencyLevel;
    private int pieces;
    private BigDecimal quantity;
    private BigDecimal weight;
    private BigDecimal weightPerBundle;
    private Integer piecesPerBundle;
    private BigDecimal estPrice;
    private BigDecimal estAmount;
    private String transportMode;
    private String transportBatch;
    private Integer estTransitDays;
    private BigDecimal estFreight;
    private boolean locked;
}
