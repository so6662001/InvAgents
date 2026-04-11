package com.steelai.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class ReplenishPreviewVO {
    private String baseMode;
    private String replenishMode;
    private BigDecimal coefficient;
    private BigDecimal targetWeight;
    private ReplenishSummary summary;
    private List<CategoryTrend> marketTrends;
    private List<TransportBatch> transportBatches;
    private List<String> loadSuggestions;
    private List<ReplenishItemVO> items;

    @Data
    public static class ReplenishSummary {
        private int totalItems;
        private int totalPieces;
        private BigDecimal totalWeight;
        private BigDecimal totalAmount;
        private BigDecimal totalFreight;
        private int urgentCount;
        private int tightCount;
        private int normalCount;
        private BigDecimal urgentWeight;
        private BigDecimal tightWeight;
        private BigDecimal normalWeight;
    }

    @Data
    public static class CategoryTrend {
        private String category;
        private double weeklyMomentum;
        private String trend;
        private String scenario;
        private String coefficientAdvice;
    }

    @Data
    public static class TransportBatch {
        private String batchKey;
        private String producer;
        private String transportMode;
        private int itemCount;
        private BigDecimal totalWeight;
        private BigDecimal fullLoadWeight;
        private String loadStatus;
        private String loadStatusDesc;
    }
}
