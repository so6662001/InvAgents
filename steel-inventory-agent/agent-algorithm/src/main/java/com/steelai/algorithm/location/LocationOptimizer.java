package com.steelai.algorithm.location;

import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 仓库库位优化引擎
 *
 * 算法思路：基于多因子加权评分模型
 *
 * 评分 = W1×出货频率分 + W2×出货量分 + W3×距离分 + W4×容量匹配分 + W5×关联品种邻近分
 *
 * 核心原则：
 * 1. 高频出货品种 → 靠近出货口（A区）
 * 2. 单次提货量大的品种 → 通道宽敞区域
 * 3. 安全库存量大的品种 → 需要足够库位容量
 * 4. 常一起出货的品种 → 尽量相邻摆放
 */
@Slf4j
@Component
public class LocationOptimizer {

    private static final double W_FREQUENCY = 0.35;
    private static final double W_VOLUME = 0.25;
    private static final double W_DISTANCE = 0.25;
    private static final double W_CAPACITY = 0.15;

    /**
     * 为所有商品计算最优库位建议
     */
    public List<LocationResult> optimize(OptimizationInput input) {
        List<ProductMetrics> products = input.getProducts();
        List<LocationSlot> slots = input.getSlots();

        if (products.isEmpty() || slots.isEmpty()) {
            return Collections.emptyList();
        }

        double maxFrequency = products.stream().mapToDouble(ProductMetrics::getDailyOrderCount).max().orElse(1);
        double maxVolume = products.stream().mapToDouble(ProductMetrics::getDailyShipmentQty).max().orElse(1);
        double maxDistance = slots.stream().mapToDouble(LocationSlot::getDistanceToExit).max().orElse(1);
        double maxCapacity = slots.stream().mapToDouble(LocationSlot::getMaxCapacity).max().orElse(1);

        products.sort(Comparator.comparingDouble(
                (ProductMetrics p) -> p.getDailyOrderCount() * p.getDailyShipmentQty()
        ).reversed());

        Set<String> assignedSlots = new HashSet<>();
        List<LocationResult> results = new ArrayList<>();

        for (ProductMetrics product : products) {
            double normalizedFreq = product.getDailyOrderCount() / maxFrequency;
            double normalizedVolume = product.getDailyShipmentQty() / maxVolume;

            LocationSlot bestSlot = null;
            double bestScore = -1;

            for (LocationSlot slot : slots) {
                if (assignedSlots.contains(slot.getLocationCode())) continue;
                if (slot.getAvailableCapacity() < product.getRequiredCapacity()) continue;

                double distanceScore = 1.0 - (slot.getDistanceToExit() / maxDistance);
                double capacityMatch = 1.0 - Math.abs(slot.getMaxCapacity() - product.getRequiredCapacity())
                        / maxCapacity;
                capacityMatch = Math.max(0, capacityMatch);

                double score = W_FREQUENCY * normalizedFreq * distanceScore
                        + W_VOLUME * normalizedVolume * distanceScore
                        + W_DISTANCE * distanceScore
                        + W_CAPACITY * capacityMatch;

                if (score > bestScore) {
                    bestScore = score;
                    bestSlot = slot;
                }
            }

            if (bestSlot != null) {
                String zone;
                if (normalizedFreq >= 0.6) {
                    zone = "A";
                } else if (normalizedFreq >= 0.3) {
                    zone = "B";
                } else {
                    zone = "C";
                }

                String reason = buildReason(product, bestSlot, normalizedFreq);

                results.add(LocationResult.builder()
                        .productId(product.getProductId())
                        .suggestedLocationCode(bestSlot.getLocationCode())
                        .suggestedZone(zone)
                        .score(BigDecimal.valueOf(bestScore).setScale(2, RoundingMode.HALF_UP))
                        .dailyShipmentQty(BigDecimal.valueOf(product.getDailyShipmentQty()))
                        .dailyOrderCount(BigDecimal.valueOf(product.getDailyOrderCount()))
                        .reason(reason)
                        .needRelocate(!bestSlot.getLocationCode().equals(product.getCurrentLocationCode()))
                        .build());

                assignedSlots.add(bestSlot.getLocationCode());
            }
        }

        return results;
    }

    private String buildReason(ProductMetrics product, LocationSlot slot, double normalizedFreq) {
        StringBuilder sb = new StringBuilder();
        if (normalizedFreq >= 0.6) {
            sb.append("高频出货品种，建议靠近出货口；");
        } else if (normalizedFreq >= 0.3) {
            sb.append("中频出货品种，建议中等距离区域；");
        } else {
            sb.append("低频出货品种，可安排远端区域；");
        }
        sb.append(String.format("日均提单%.1f单，日均出货%.2f吨；",
                product.getDailyOrderCount(), product.getDailyShipmentQty()));
        sb.append(String.format("库位距出货口%.1f米，最大承载%.2f吨",
                slot.getDistanceToExit(), slot.getMaxCapacity()));
        return sb.toString();
    }

    @Data
    @Builder
    public static class OptimizationInput {
        private List<ProductMetrics> products;
        private List<LocationSlot> slots;
    }

    @Data
    @Builder
    public static class ProductMetrics {
        private Long productId;
        private double dailyOrderCount;
        private double dailyShipmentQty;
        private double requiredCapacity;
        private String currentLocationCode;
    }

    @Data
    @Builder
    public static class LocationSlot {
        private String locationCode;
        private String warehouseCode;
        private double maxCapacity;
        private double availableCapacity;
        private double distanceToExit;
    }

    @Data
    @Builder
    public static class LocationResult {
        private Long productId;
        private String suggestedLocationCode;
        private String suggestedZone;
        private BigDecimal score;
        private BigDecimal dailyShipmentQty;
        private BigDecimal dailyOrderCount;
        private String reason;
        private boolean needRelocate;
    }
}
