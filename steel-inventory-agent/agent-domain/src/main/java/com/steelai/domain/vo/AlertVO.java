package com.steelai.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class AlertVO {

    private Long id;
    private String productName;
    private String spec;
    private String alertType;
    private String alertLevel;
    private BigDecimal currentQty;
    private BigDecimal safetyQty;
    private BigDecimal deviationRate;
    private String message;
    private String suggestion;
    private Integer handled;
    private LocalDateTime createTime;
}
