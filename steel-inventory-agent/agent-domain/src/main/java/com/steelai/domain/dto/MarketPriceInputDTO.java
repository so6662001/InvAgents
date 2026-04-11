package com.steelai.domain.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class MarketPriceInputDTO {
    private LocalDate priceDate;
    private String category;
    private String spec;
    private String material;
    private String region;
    private BigDecimal price;
    private BigDecimal priceChange;
}
