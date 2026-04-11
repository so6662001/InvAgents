package com.steelai.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class RequisitionVO {
    private Long id;
    private String reqNo;
    private LocalDate reqDate;
    private String baseMode;
    private String replenishMode;
    private BigDecimal coefficient;
    private BigDecimal targetWeight;
    private int totalItems;
    private int totalPieces;
    private BigDecimal totalWeight;
    private BigDecimal totalAmount;
    private BigDecimal totalFreight;
    private String status;
    private String creator;
    private String remark;
    private LocalDateTime createTime;
    private List<ReplenishItemVO> items;
}
