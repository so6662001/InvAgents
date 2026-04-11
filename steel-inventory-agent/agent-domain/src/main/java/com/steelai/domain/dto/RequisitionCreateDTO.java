package com.steelai.domain.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class RequisitionCreateDTO {
    private String baseMode;
    private String replenishMode;
    private BigDecimal coefficient;
    private BigDecimal targetWeight;
    private BigDecimal targetAmount;
    private String allocStrategy;
    private String remark;
    private List<RequisitionItemDTO> items;

    @Data
    public static class RequisitionItemDTO {
        private Long productId;
        private String producer;
        private Integer pieces;
        private BigDecimal estPrice;
        private String transportMode;
        private Integer locked;
        private String remark;
    }
}
