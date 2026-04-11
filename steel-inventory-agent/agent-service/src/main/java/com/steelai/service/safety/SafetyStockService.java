package com.steelai.service.safety;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.algorithm.safety.PriceScenarioAnalyzer;
import com.steelai.algorithm.safety.SafetyStockConfig;
import com.steelai.algorithm.safety.SteelSafetyStockCalculator;
import com.steelai.algorithm.safety.SteelSafetyStockCalculator.*;
import com.steelai.common.enums.SteelCategory;
import com.steelai.common.exception.BizException;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.dto.SafetyStockCoefficientDTO;
import com.steelai.domain.entity.MonthlyStats;
import com.steelai.domain.entity.Product;
import com.steelai.domain.entity.SafetyStock;
import com.steelai.domain.mapper.*;
import com.steelai.domain.vo.SafetyStockVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SafetyStockService {

    private final SafetyStockMapper safetyStockMapper;
    private final ProductMapper productMapper;
    private final SalesRecordMapper salesRecordMapper;
    private final PurchaseRecordMapper purchaseRecordMapper;
    private final MonthlyStatsMapper monthlyStatsMapper;
    private final SteelSafetyStockCalculator calculator;
    private final PriceScenarioAnalyzer scenarioAnalyzer;
    private final SafetyStockConfig safetyConfig;

    /**
     * 周期性批量计算所有商品的标准安全库存（v2量价联合版）
     */
    @Transactional
    public int calculateAll() {
        Long tenantId = TenantContext.getTenantId();
        List<Product> products = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId));
        if (products.isEmpty()) return 0;

        LocalDate now = LocalDate.now();
        int currentYear = now.getYear();
        int currentMonth = now.getMonthValue();
        int minYear = currentYear - safetyConfig.getHistoryYears();

        // 近90天实时销售统计
        LocalDate recentEnd = now;
        LocalDate recentStart = recentEnd.minusDays(90);
        List<Map<String, Object>> recentSalesStats = salesRecordMapper.selectSalesStats(
                tenantId, recentStart, recentEnd);
        Map<Long, Map<String, Object>> recentSalesMap = recentSalesStats.stream()
                .collect(Collectors.toMap(
                        m -> ((Number) m.get("product_id")).longValue(), m -> m, (a, b) -> b));

        // 近90天提前期统计
        List<Map<String, Object>> recentLeadTimeStats = purchaseRecordMapper.selectLeadTimeStats(
                tenantId, recentStart, recentEnd);
        Map<Long, Map<String, Object>> recentLtMap = recentLeadTimeStats.stream()
                .collect(Collectors.toMap(
                        m -> ((Number) m.get("product_id")).longValue(), m -> m, (a, b) -> b));

        // 计算全品种平均CV（用于动态品类系数）
        double allProductAvgCV = computeAllProductAvgCV(tenantId, minYear);

        // 判定当前价格情境（取最近1个月的月度统计）
        int prevMonth = currentMonth == 1 ? 12 : currentMonth - 1;
        int prevYear = currentMonth == 1 ? currentYear - 1 : currentYear;

        LocalDate periodStart = now;
        LocalDate periodEnd = periodStart.plusDays(30);
        int count = 0;

        for (Product product : products) {
            try {
                SafetyStockResult result = calculateForProduct(
                        tenantId, product, currentYear, currentMonth, minYear,
                        recentSalesMap, recentLtMap, allProductAvgCV,
                        prevYear, prevMonth);

                persistResult(tenantId, product.getId(), result, periodStart, periodEnd);
                count++;
            } catch (Exception e) {
                log.error("商品[{}]安全库存计算异常: {}", product.getProductName(), e.getMessage(), e);
            }
        }

        log.info("安全库存v2批量计算完成，租户={}, 商品数={}", tenantId, count);
        return count;
    }

    /**
     * 单个商品的安全库存计算（自动选择v2或v1降级）
     */
    private SafetyStockResult calculateForProduct(
            Long tenantId, Product product,
            int currentYear, int currentMonth, int minYear,
            Map<Long, Map<String, Object>> recentSalesMap,
            Map<Long, Map<String, Object>> recentLtMap,
            double allProductAvgCV,
            int prevYear, int prevMonth) {

        // 获取近3年同期窗口(目标月±1个月)的月度统计
        int m1 = currentMonth == 1 ? 12 : currentMonth - 1;
        int m2 = currentMonth;
        int m3 = currentMonth == 12 ? 1 : currentMonth + 1;

        List<MonthlyStats> historicalData = monthlyStatsMapper.selectHistoricalWindow(
                tenantId, product.getId(), minYear, m1, m2, m3);

        // 同时查全部历史数据用于趋势分析
        List<MonthlyStats> allHistory = monthlyStatsMapper.selectMultiYear(
                tenantId, product.getId(), minYear);

        // 判定数据充分度
        boolean hasEnoughHistory = historicalData.size() >= 3;

        // 近期实时数据
        Map<String, Object> recentSales = recentSalesMap.get(product.getId());
        double avgDailyDemand = 0, stdDailyDemand = 0;
        if (recentSales != null) {
            avgDailyDemand = toDouble(recentSales.get("avg_daily_qty"));
            stdDailyDemand = toDouble(recentSales.get("std_daily_qty"));
        }
        if (avgDailyDemand <= 0) {
            avgDailyDemand = 1.0;
            stdDailyDemand = 0.5;
        }

        // 提前期
        SteelCategory category = matchCategory(product.getCategory());
        double avgLeadTime = category.getLeadTimeDays();
        double stdLeadTime = 2.0;

        // 优先使用同期提前期
        if (hasEnoughHistory) {
            double[] ltFromHistory = computeHistoricalLeadTime(historicalData, currentMonth);
            if (ltFromHistory[0] > 0) avgLeadTime = ltFromHistory[0];
            if (ltFromHistory[1] > 0) stdLeadTime = ltFromHistory[1];
        }

        // 近期提前期修正
        Map<String, Object> recentLt = recentLtMap.get(product.getId());
        if (recentLt != null) {
            double rlt = toDouble(recentLt.get("avg_lead_time"));
            double rslt = toDouble(recentLt.get("std_lead_time"));
            if (rlt > 0) avgLeadTime = Math.max(avgLeadTime, rlt);
            if (rslt > 0) stdLeadTime = Math.max(stdLeadTime, rslt);
        }

        // 春节/旺季提前期硬底线
        avgLeadTime = applyLeadTimeFloor(avgLeadTime, currentMonth);

        if (hasEnoughHistory) {
            // ---- v2.0 量价联合计算 ----
            List<HistoricalMonth> hMonths = convertToHistoricalMonths(historicalData);
            List<HistoricalMonth> allHMonths = convertToHistoricalMonths(allHistory);

            // 当前情境
            String currentScenario = detectCurrentScenario(tenantId, product.getId(),
                    prevYear, prevMonth);
            double currentScenarioFactor = scenarioAnalyzer.getCurrentScenarioFactor(currentScenario);

            double elasticity = safetyConfig.getElasticity(product.getCategory());

            SafetyStockInputV2 input = SafetyStockInputV2.builder()
                    .productName(product.getProductName())
                    .avgDailyDemand(avgDailyDemand)
                    .recentStdDailyDemand(stdDailyDemand)
                    .avgLeadTime(avgLeadTime)
                    .stdLeadTime(stdLeadTime)
                    .serviceLevel(safetyConfig.getServiceLevel())
                    .currentMonth(currentMonth)
                    .defaultCategoryFactor(category.getVolatilityFactor())
                    .priceElasticity(elasticity)
                    .currentScenarioFactor(currentScenarioFactor)
                    .allProductAvgCV(allProductAvgCV)
                    .orderCost(safetyConfig.getDefaultOrderCost())
                    .holdingCostPerUnit(0)
                    .unitPrice(4000)
                    .yearWeights(safetyConfig.getYearWeights())
                    .historicalMonths(allHMonths.isEmpty() ? hMonths : allHMonths)
                    .build();

            return calculator.calculateV2(input);

        } else {
            // ---- v1.0 降级 ----
            log.info("商品[{}]历史数据不足({}/3)，降级为v1算法",
                    product.getProductName(), historicalData.size());

            SafetyStockInputV1 input = SafetyStockInputV1.builder()
                    .productName(product.getProductName())
                    .avgDailyDemand(avgDailyDemand)
                    .stdDailyDemand(stdDailyDemand)
                    .avgLeadTime(avgLeadTime)
                    .stdLeadTime(stdLeadTime)
                    .serviceLevel(safetyConfig.getServiceLevel())
                    .volatilityFactor(category.getVolatilityFactor())
                    .currentMonth(currentMonth)
                    .priceVolatilityRate(0.03)
                    .orderCost(safetyConfig.getDefaultOrderCost())
                    .unitPrice(4000)
                    .build();

            return calculator.calculateV1Fallback(input);
        }
    }

    /**
     * 从历史月度统计提取同期提前期（加权）
     */
    private double[] computeHistoricalLeadTime(List<MonthlyStats> data, int targetMonth) {
        DescriptiveStatistics stats = new DescriptiveStatistics();
        for (MonthlyStats ms : data) {
            if (ms.getStatMonth() == targetMonth && ms.getAvgLeadTime() != null
                    && ms.getAvgLeadTime().doubleValue() > 0) {
                stats.addValue(ms.getAvgLeadTime().doubleValue());
            }
        }
        if (stats.getN() == 0) return new double[]{0, 0};
        return new double[]{stats.getMean(), stats.getStandardDeviation()};
    }

    /**
     * 提前期硬底线：春节期间+3天，旺季+1天
     */
    private double applyLeadTimeFloor(double lt, int month) {
        return switch (month) {
            case 1, 2 -> Math.max(lt, lt + 3);
            case 3, 4, 5, 9, 10, 11 -> Math.max(lt, lt + 1);
            default -> lt;
        };
    }

    /**
     * 检测当前价格情境（取最近一个月的统计数据）
     */
    private String detectCurrentScenario(Long tenantId, Long productId,
                                          int prevYear, int prevMonth) {
        MonthlyStats latest = monthlyStatsMapper.selectOne(
                new LambdaQueryWrapper<MonthlyStats>()
                        .eq(MonthlyStats::getTenantId, tenantId)
                        .eq(MonthlyStats::getProductId, productId)
                        .eq(MonthlyStats::getStatYear, prevYear)
                        .eq(MonthlyStats::getStatMonth, prevMonth));

        if (latest != null && latest.getPriceMomentum() != null) {
            return scenarioAnalyzer.classifyScenario(latest.getPriceMomentum().doubleValue());
        }
        return "P3"; // 无数据时默认平稳
    }

    /**
     * 将MonthlyStats转为算法所需的HistoricalMonth
     */
    private List<HistoricalMonth> convertToHistoricalMonths(List<MonthlyStats> statsList) {
        List<HistoricalMonth> result = new ArrayList<>();
        for (MonthlyStats ms : statsList) {
            double restoredQty = ms.getRestoredSalesQty() != null ?
                    ms.getRestoredSalesQty().doubleValue() :
                    (ms.getSalesQty() != null ? ms.getSalesQty().doubleValue() : 0);
            double actualQty = ms.getSalesQty() != null ? ms.getSalesQty().doubleValue() : 0;
            double avgPrice = ms.getAvgPrice() != null ? ms.getAvgPrice().doubleValue() : 0;
            double momentum = ms.getPriceMomentum() != null ? ms.getPriceMomentum().doubleValue() : 0;
            String scenario = ms.getPriceScenario() != null ? ms.getPriceScenario() : "P3";
            double scenarioWeight = scenarioAnalyzer.getScenarioWeight(scenario);

            result.add(HistoricalMonth.builder()
                    .year(ms.getStatYear())
                    .month(ms.getStatMonth())
                    .actualSalesQty(actualQty)
                    .restoredSalesQty(restoredQty)
                    .avgPrice(avgPrice)
                    .priceMomentum(momentum)
                    .priceScenario(scenario)
                    .scenarioWeight(scenarioWeight)
                    .activeDays(ms.getActiveDays() != null ? ms.getActiveDays() : 20)
                    .avgLeadTime(ms.getAvgLeadTime() != null ? ms.getAvgLeadTime().doubleValue() : 0)
                    .build());
        }
        return result;
    }

    /**
     * 计算全品种平均CV（用于动态品类系数）
     */
    private double computeAllProductAvgCV(Long tenantId, int minYear) {
        List<Product> allProducts = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId));
        if (allProducts.isEmpty()) return 1.0;

        DescriptiveStatistics cvStats = new DescriptiveStatistics();
        for (Product p : allProducts) {
            List<MonthlyStats> pHistory = monthlyStatsMapper.selectMultiYear(
                    tenantId, p.getId(), minYear);
            if (pHistory.size() < 3) continue;

            DescriptiveStatistics qtyStats = new DescriptiveStatistics();
            for (MonthlyStats ms : pHistory) {
                double qty = ms.getRestoredSalesQty() != null ?
                        ms.getRestoredSalesQty().doubleValue() :
                        (ms.getSalesQty() != null ? ms.getSalesQty().doubleValue() : 0);
                qtyStats.addValue(qty);
            }
            if (qtyStats.getMean() > 0) {
                cvStats.addValue(qtyStats.getStandardDeviation() / qtyStats.getMean());
            }
        }
        return cvStats.getN() > 0 ? cvStats.getMean() : 1.0;
    }

    /**
     * 持久化计算结果
     */
    private void persistResult(Long tenantId, Long productId,
                                SafetyStockResult result,
                                LocalDate periodStart, LocalDate periodEnd) {
        SafetyStock existing = safetyStockMapper.selectOne(
                new LambdaQueryWrapper<SafetyStock>()
                        .eq(SafetyStock::getTenantId, tenantId)
                        .eq(SafetyStock::getProductId, productId)
                        .orderByDesc(SafetyStock::getId)
                        .last("LIMIT 1"));

        BigDecimal coefficient = BigDecimal.ONE;
        if (existing != null && existing.getCoefficient() != null) {
            coefficient = existing.getCoefficient();
        }

        SafetyStock ss = new SafetyStock();
        ss.setTenantId(tenantId);
        ss.setProductId(productId);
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
        }).filter(Objects::nonNull).collect(Collectors.toList());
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
        try { return Double.parseDouble(obj.toString()); } catch (Exception e) { return 0; }
    }
}
