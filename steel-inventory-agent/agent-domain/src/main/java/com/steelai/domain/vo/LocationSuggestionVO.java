package com.steelai.domain.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 库位建议视图VO
 */
@Data
public class LocationSuggestionVO {

    private Long productId;
    private String productName;
    private String spec;

    private String currentLocation;
    private String suggestedLocation;
    private String suggestedZone;
    private BigDecimal score;
    private String reason;

    /** 日均出货量 */
    private BigDecimal dailyShipmentQty;

    /** 日均提单数 */
    private BigDecimal dailyOrderCount;

    /** 是否需要移库 */
    private Boolean needRelocate;
}
