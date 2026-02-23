package com.steelai.service.safety;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.algorithm.safety.SteelSafetyStockCalculator;
import com.steelai.common.enums.SteelCategory;
import com.steelai.common.exception.BizException;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.dto.SafetyStockCoefficientDTO;
import com.steelai.domain.entity.Product;
import com.steelai.domain.entity.SafetyStock;
import com.steelai.domain.mapper.ProductMapper;
import com.steelai.domain.mapper.PurchaseRecordMapper;
import com.steelai.domain.mapper.SafetyStockMapper;
import com.steelai.domain.mapper.SalesRecordMapper;
import com.steelai.domain.vo.SafetyStockVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SafetyStockService {

    private final SafetyStockMapper safetyStockMapper;
    private final ProductMapper productMapper;
    private final SalesRecordMapper salesRecordMapper;
    private final PurchaseRecordMapper purchaseRecordMapper;
    private final SteelSafetyStockCalculator calculator;

    /**
     * 周期性批量计算所有商品的标准安全库存
     */
    @Transactional
    public int calculateAll() {
        Long tenantId = TenantContext.getTenantId();
        List<Product> products = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId));

        if (products.isEmpty()) return 0;

        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(90);
        int currentMonth = endDate.getMonthValue();

        List<Map<String, Object>> salesStats = salesRecordMapper.selectSalesStats(
                tenantId, startDate, endDate);
        Map<Long, Map<String, Object>> salesMap = salesStats.stream()
                .collect(Collectors.toMap(
                        m -> ((Number) m.get("product_id")).longValue(),
                        m -> m));

        List<Map<String, Object>> leadTimeStats = purchaseRecordMapper.selectLeadTimeStats(
                tenantId, startDate, endDate);
        Map<Long, Map<String, Object>> leadTimeMap = leadTimeStats.stream()
                .collect(Collectors.toMap(
                        m -> ((Number) m.get("product_id")).longValue(),
                        m -> m));

        LocalDate periodStart = LocalDate.now();
        LocalDate periodEnd = periodStart.plusDays(30);
        int count = 0;

        for (Product product : products) {
            Map<String, Object> sales = salesMap.get(product.getId());
            Map<String, Object> leadTime = leadTimeMap.get(product.getId());

            double avgDailyDemand = 0, stdDailyDemand = 0;
            if (sales != null) {
                avgDailyDemand = toDouble(sales.get("avg_daily_qty"));
                stdDailyDemand = toDouble(sales.get("std_daily_qty"));
            }

            if (avgDailyDemand <= 0) {
                avgDailyDemand = 1.0;
                stdDailyDemand = 0.5;
            }

            SteelCategory category = matchCategory(product.getCategory());
            double avgLeadTime = category.getLeadTimeDays();
            double stdLeadTime = 2.0;
            if (leadTime != null) {
                double lt = toDouble(leadTime.get("avg_lead_time"));
                if (lt > 0) avgLeadTime = lt;
                double slt = toDouble(leadTime.get("std_lead_time"));
                if (slt > 0) stdLeadTime = slt;
            }

            SteelSafetyStockCalculator.SafetyStockInput input =
                    SteelSafetyStockCalculator.SafetyStockInput.builder()
                            .productName(product.getProductName())
                            .avgDailyDemand(avgDailyDemand)
                            .stdDailyDemand(stdDailyDemand)
                            .avgLeadTime(avgLeadTime)
                            .stdLeadTime(stdLeadTime)
                            .serviceLevel(0.95)
                            .volatilityFactor(category.getVolatilityFactor())
                            .currentMonth(currentMonth)
                            .priceVolatilityRate(0.03)
                            .orderCost(500)
                            .holdingCostPerUnit(0)
                            .unitPrice(4000)
                            .build();

            SteelSafetyStockCalculator.SafetyStockResult result = calculator.calculate(input);

            SafetyStock existing = safetyStockMapper.selectOne(
                    new LambdaQueryWrapper<SafetyStock>()
                            .eq(SafetyStock::getTenantId, tenantId)
                            .eq(SafetyStock::getProductId, product.getId())
                            .orderByDesc(SafetyStock::getId)
                            .last("LIMIT 1"));

            BigDecimal coefficient = BigDecimal.ONE;
            if (existing != null && existing.getCoefficient() != null) {
                coefficient = existing.getCoefficient();
            }

            SafetyStock ss = new SafetyStock();
            ss.setTenantId(tenantId);
            ss.setProductId(product.getId());
            ss.setStandardQty(result.getStandardSafetyStock());
            ss.setCoefficient(coefficient);
            ss.setActualQty(result.getStandardSafetyStock()
                    .multiply(coefficient).setScale(4, RoundingMode.HALF_UP));
            ss.setMaxQty(result.getMaxStock());
            ss.setReorderPoint(result.getReorderPoint());
            ss.setPeriodStart(periodStart);
            ss.setPeriodEnd(periodEnd);
            ss.setAlgorithmVersion(result.getAlgorithmVersion());
            ss.setCreateTime(LocalDateTime.now());
            ss.setUpdateTime(LocalDateTime.now());

            if (existing != null) {
                ss.setId(existing.getId());
                safetyStockMapper.updateById(ss);
            } else {
                safetyStockMapper.insert(ss);
            }
            count++;
        }

        log.info("安全库存批量计算完成，租户={}, 商品数={}", tenantId, count);
        return count;
    }

    /**
     * 采购员设置系数
     */
    @Transactional
    public void updateCoefficient(SafetyStockCoefficientDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        BigDecimal coeff = dto.getCoefficient();

        if (coeff.compareTo(new BigDecimal("0.5")) < 0
                || coeff.compareTo(new BigDecimal("3.0")) > 0) {
            throw new BizException("系数范围应在0.5~3.0之间");
        }

        SafetyStock ss = safetyStockMapper.selectOne(
                new LambdaQueryWrapper<SafetyStock>()
                        .eq(SafetyStock::getTenantId, tenantId)
                        .eq(SafetyStock::getProductId, dto.getProductId())
                        .orderByDesc(SafetyStock::getId)
                        .last("LIMIT 1"));

        if (ss == null) {
            throw new BizException("该商品尚未生成安全库存，请先执行安全库存计算");
        }

        ss.setCoefficient(coeff);
        ss.setActualQty(ss.getStandardQty().multiply(coeff).setScale(4, RoundingMode.HALF_UP));
        ss.setUpdateTime(LocalDateTime.now());
        safetyStockMapper.updateById(ss);
    }

    /**
     * 查询安全库存列表
     */
    public List<SafetyStockVO> list(String category, String keyword) {
        Long tenantId = TenantContext.getTenantId();

        LambdaQueryWrapper<Product> pq = new LambdaQueryWrapper<Product>()
                .eq(Product::getTenantId, tenantId);
        if (category != null) pq.eq(Product::getCategory, category);
        if (keyword != null) pq.like(Product::getProductName, keyword);

        List<Product> products = productMapper.selectList(pq);
        if (products.isEmpty()) return new ArrayList<>();

        Map<Long, Product> pm = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        List<SafetyStock> ssList = safetyStockMapper.selectList(
                new LambdaQueryWrapper<SafetyStock>()
                        .eq(SafetyStock::getTenantId, tenantId)
                        .in(SafetyStock::getProductId, pm.keySet()));

        return ssList.stream().map(ss -> {
            Product p = pm.get(ss.getProductId());
            if (p == null) return null;
            SafetyStockVO vo = new SafetyStockVO();
            vo.setId(ss.getId());
            vo.setProductId(ss.getProductId());
            vo.setProductCode(p.getProductCode());
            vo.setProductName(p.getProductName());
            vo.setCategory(p.getCategory());
            vo.setSpec(p.getSpec());
            vo.setStandardQty(ss.getStandardQty());
            vo.setCoefficient(ss.getCoefficient());
            vo.setActualQty(ss.getActualQty());
            vo.setReorderPoint(ss.getReorderPoint());
            vo.setMaxQty(ss.getMaxQty());
            vo.setAlgorithmVersion(ss.getAlgorithmVersion());
            if (ss.getPeriodStart() != null && ss.getPeriodEnd() != null) {
                vo.setPeriodRange(ss.getPeriodStart() + " ~ " + ss.getPeriodEnd());
            }
            return vo;
        }).filter(java.util.Objects::nonNull).collect(Collectors.toList());
    }

    private SteelCategory matchCategory(String category) {
        if (category == null) return SteelCategory.OTHER;
        for (SteelCategory sc : SteelCategory.values()) {
            if (sc.getDesc().equals(category)) return sc;
        }
        return SteelCategory.OTHER;
    }

    private double toDouble(Object obj) {
        if (obj == null) return 0;
        if (obj instanceof Number) return ((Number) obj).doubleValue();
        return Double.parseDouble(obj.toString());
    }
}
