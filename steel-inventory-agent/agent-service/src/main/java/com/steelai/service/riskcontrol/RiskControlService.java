package com.steelai.service.riskcontrol;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.algorithm.riskcontrol.*;
import com.steelai.algorithm.riskcontrol.AdvisorEngine.AdviceContext;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
public class RiskControlService {

    private final RegionalPriceCalculator priceCalculator;
    private final InventoryHealthScorer healthScorer;
    private final DepreciationCalculator depreciationCalc;
    private final SteelPriceTrendAnalyzer trendAnalyzer;
    private final AdvisorEngine advisorEngine;

    private final ProductMapper productMapper;
    private final InventoryStockMapper stockMapper;
    private final SalesRecordMapper salesRecordMapper;
    private final RegionalPriceMapper regionalPriceMapper;
    private final HealthScoreMapper healthScoreMapper;
    private final DepreciationSnapshotMapper depreciationMapper;
    private final MarketPriceMapper marketPriceMapper;

    /**
     * 获取风控看板全部数据（老板首页）
     */
    public RiskDashboard getDashboard() {
        Long tenantId = TenantContext.getTenantId();
        LocalDate today = LocalDate.now();

        // 1. 区域真实成交价（今日,取最新缓存或实时计算）
        List<RegionalPrice> todayPrices = regionalPriceMapper.selectByDate(tenantId, today);
        if (todayPrices.isEmpty()) {
            todayPrices = regionalPriceMapper.selectByDate(tenantId, today.minusDays(1));
        }

        // 2. 价格趋势（取主力品类）
        Map<String, SteelPriceTrendAnalyzer.TrendResult> trendMap = new LinkedHashMap<>();
        List<String> mainCategories = getMainCategories(tenantId);
        SteelPriceTrendAnalyzer.TrendResult overallTrend = null;

        for (String cat : mainCategories) {
            List<RegionalPrice> history = regionalPriceMapper.selectCategoryHistory(
                    tenantId, cat, today.minusDays(7), today);
            if (history.size() >= 2) {
                List<Double> prices = history.stream()
                        .map(p -> p.getAvgPrice().doubleValue()).collect(Collectors.toList());
                SteelPriceTrendAnalyzer.TrendResult tr = trendAnalyzer.analyze(prices, null);
                trendMap.put(cat, tr);
                if (overallTrend == null) overallTrend = tr;
            }
        }

        // 3. 健康度评分（取今日或最新）
        HealthScore healthScore = healthScoreMapper.selectOne(
                new LambdaQueryWrapper<HealthScore>()
                        .eq(HealthScore::getTenantId, tenantId)
                        .orderByDesc(HealthScore::getScoreDate)
                        .last("LIMIT 1"));

        // 4. 贬值风险（取今日或最新）
        DepreciationSnapshot depreciation = depreciationMapper.selectOne(
                new LambdaQueryWrapper<DepreciationSnapshot>()
                        .eq(DepreciationSnapshot::getTenantId, tenantId)
                        .orderByDesc(DepreciationSnapshot::getSnapshotDate)
                        .last("LIMIT 1"));

        // 5. 系统建议
        AdviceContext ctx = new AdviceContext();
        ctx.setTrendStatus(overallTrend != null ? overallTrend.getStatus() : "STABLE");
        ctx.setDepreciationLevel(depreciation != null ? depreciation.getRiskLevel() : "LIGHT");
        ctx.setHealthScore(healthScore != null ? healthScore.getTotalScore().doubleValue() : 80);
        ctx.setVolumeTrend(overallTrend != null ? overallTrend.getVolumeTrend() : "UNKNOWN");
        String advice = advisorEngine.generateAdvice(ctx);

        // 组装
        RiskDashboard dashboard = new RiskDashboard();
        dashboard.setRegionalPrices(todayPrices);

        if (overallTrend != null) {
            RiskDashboard.TrendInfo ti = new RiskDashboard.TrendInfo();
            ti.setStatus(overallTrend.getStatus());
            ti.setStatusLabel(trendAnalyzer.getStatusLabel(overallTrend.getStatus()));
            ti.setChange7d(overallTrend.getChange7d());
            ti.setAdvice(overallTrend.getAdvice());
            ti.setConsecutiveUpDays(overallTrend.getConsecutiveUpDays());
            ti.setConsecutiveDownDays(overallTrend.getConsecutiveDownDays());
            dashboard.setTrend(ti);
        }

        List<RiskDashboard.CategoryTrendItem> catTrends = new ArrayList<>();
        for (Map.Entry<String, SteelPriceTrendAnalyzer.TrendResult> entry : trendMap.entrySet()) {
            RiskDashboard.CategoryTrendItem ct = new RiskDashboard.CategoryTrendItem();
            ct.setCategory(entry.getKey());
            ct.setStatus(trendAnalyzer.getStatusLabel(entry.getValue().getStatus()));
            ct.setChange7d(entry.getValue().getChange7d());
            catTrends.add(ct);
        }
        dashboard.setCategoryTrends(catTrends);

        if (healthScore != null) {
            RiskDashboard.HealthInfo hi = new RiskDashboard.HealthInfo();
            hi.setTotalScore(healthScore.getTotalScore());
            hi.setScoreLevel(healthScore.getScoreLevel());
            hi.setAgeScore(healthScore.getAgeScore());
            hi.setPriceRiskScore(healthScore.getPriceRiskScore());
            hi.setTurnoverScore(healthScore.getTurnoverScore());
            hi.setSlowMovingScore(healthScore.getSlowMovingScore());
            hi.setProfitLossScore(healthScore.getProfitLossScore());
            hi.setWarehouseScore(healthScore.getWarehouseScore());
            hi.setRiskItems(healthScore.getRiskItems());
            dashboard.setHealth(hi);
        }

        if (depreciation != null) {
            RiskDashboard.DepreciationInfo di = new RiskDashboard.DepreciationInfo();
            di.setTotalStockQty(depreciation.getTotalStockQty());
            di.setTotalDepreciation(depreciation.getTotalDepreciation());
            di.setDepreciationRate(depreciation.getDepreciationRate());
            di.setRiskLevel(depreciation.getRiskLevel());
            di.setLossSpecCount(depreciation.getLossSpecCount());
            di.setProfitSpecCount(depreciation.getProfitSpecCount());
            dashboard.setDepreciation(di);
        }

        dashboard.setSystemAdvice(advice);
        return dashboard;
    }

    /**
     * 执行每日风控计算（定时任务调用）
     */
    @Transactional
    public void runDailyCalculation() {
        Long tenantId = TenantContext.getTenantId();
        LocalDate today = LocalDate.now();

        // Step1: 计算区域真实成交价
        calculateRegionalPrices(tenantId, today);

        // Step2: 计算健康度评分
        calculateHealthScore(tenantId, today);

        // Step3: 计算贬值风险
        calculateDepreciation(tenantId, today);

        log.info("风控每日计算完成，租户={}", tenantId);
    }

    private void calculateRegionalPrices(Long tenantId, LocalDate today) {
        LocalDate start = today.minusDays(7);
        List<Product> products = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId));

        Map<String, List<Product>> byCat = products.stream()
                .collect(Collectors.groupingBy(Product::getCategory));

        RegionalPrice yesterday = null;
        RegionalPrice day7Ago = null;

        for (Map.Entry<String, List<Product>> entry : byCat.entrySet()) {
            String category = entry.getKey();

            List<Map<String, Object>> dailySales = new ArrayList<>();
            for (Product p : entry.getValue()) {
                var ds = salesRecordMapper.selectDailySales(tenantId, p.getId(), start, today);
                if (ds != null) dailySales.addAll(ds);
            }

            List<RegionalPriceCalculator.TradeRecord> trades = new ArrayList<>();
            for (Map<String, Object> ds : dailySales) {
                // simplified: use quantity as both qty and price proxy
                double qty = ds.get("total_qty") != null ? ((Number) ds.get("total_qty")).doubleValue() : 0;
                if (qty > 0) trades.add(RegionalPriceCalculator.TradeRecord.builder().qty(qty).price(0).build());
            }

            // Use market price as fallback for actual price
            List<MarketPrice> mps = marketPriceMapper.selectList(
                    new LambdaQueryWrapper<MarketPrice>()
                            .and(w -> w.eq(MarketPrice::getTenantId, tenantId).or().eq(MarketPrice::getTenantId, 0L))
                            .eq(MarketPrice::getCategory, category)
                            .between(MarketPrice::getPriceDate, start, today)
                            .orderByDesc(MarketPrice::getPriceDate));

            BigDecimal currentPrice = BigDecimal.ZERO;
            BigDecimal prevPrice = BigDecimal.ZERO;
            BigDecimal price7dAgo = BigDecimal.ZERO;

            if (!mps.isEmpty()) {
                currentPrice = mps.get(0).getPrice();
                if (mps.size() >= 2) prevPrice = mps.get(1).getPrice();
                if (mps.size() >= 7) price7dAgo = mps.get(6).getPrice();
                else price7dAgo = mps.get(mps.size() - 1).getPrice();
            }

            if (currentPrice.compareTo(BigDecimal.ZERO) > 0) {
                RegionalPrice rp = new RegionalPrice();
                rp.setTenantId(tenantId);
                rp.setPriceDate(today);
                rp.setCategory(category);
                rp.setAvgPrice(currentPrice);
                rp.setPriceChange1d(priceCalculator.calcChange(currentPrice, prevPrice));
                rp.setPriceChange7d(priceCalculator.calcChange(currentPrice, price7dAgo));
                rp.setCreateTime(LocalDateTime.now());

                regionalPriceMapper.delete(new LambdaQueryWrapper<RegionalPrice>()
                        .eq(RegionalPrice::getTenantId, tenantId)
                        .eq(RegionalPrice::getPriceDate, today)
                        .eq(RegionalPrice::getCategory, category));
                regionalPriceMapper.insert(rp);
            }
        }
    }

    private void calculateHealthScore(Long tenantId, LocalDate today) {
        List<InventoryStock> allStock = stockMapper.selectList(
                new LambdaQueryWrapper<InventoryStock>()
                        .eq(InventoryStock::getTenantId, tenantId)
                        .gt(InventoryStock::getQuantity, 0));
        if (allStock.isEmpty()) return;

        double totalQty = allStock.stream()
                .mapToDouble(s -> s.getQuantity() != null ? s.getQuantity().doubleValue() : 0).sum();

        // 库龄分布
        double qty0_15 = 0, qty16_30 = 0, qty31_60 = 0, qty60plus = 0;
        for (InventoryStock s : allStock) {
            int age = s.getStockAge() != null ? s.getStockAge() : 0;
            double q = s.getQuantity() != null ? s.getQuantity().doubleValue() : 0;
            if (age <= 15) qty0_15 += q;
            else if (age <= 30) qty16_30 += q;
            else if (age <= 60) qty31_60 += q;
            else qty60plus += q;
        }

        // 7日价格变动（加权平均）
        List<RegionalPrice> todayPrices = regionalPriceMapper.selectByDate(tenantId, today);
        double avgChange7d = todayPrices.stream()
                .filter(p -> p.getPriceChange7d() != null)
                .mapToDouble(p -> p.getPriceChange7d().doubleValue())
                .average().orElse(0);

        // 周转天数
        LocalDate salesStart = today.minusDays(7);
        var salesStats = salesRecordMapper.selectSalesStats(tenantId, salesStart, today);
        double totalDailySales = salesStats.stream()
                .mapToDouble(m -> ((Number) m.get("avg_daily_qty")).doubleValue()).sum();
        double turnoverDays = totalDailySales > 0 ? totalQty / totalDailySales : 999;

        // 滞销占比
        Set<Long> productIds = allStock.stream().map(InventoryStock::getProductId).collect(Collectors.toSet());
        Set<Long> activeProducts = salesStats.stream()
                .map(m -> ((Number) m.get("product_id")).longValue())
                .collect(Collectors.toSet());
        long slowCount = productIds.stream().filter(id -> !activeProducts.contains(id)).count();
        double slowRatio = productIds.isEmpty() ? 0 : (double) slowCount / productIds.size();

        // 盈亏结构 - 按品类匹配区域成交价
        Map<String, BigDecimal> categoryPriceMap = todayPrices.stream()
                .filter(p -> p.getAvgPrice() != null)
                .collect(Collectors.toMap(RegionalPrice::getCategory, RegionalPrice::getAvgPrice,
                        (a, b) -> b));

        Map<Long, Product> productMap = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId))
                .stream().collect(Collectors.toMap(Product::getId, p -> p));

        double profitQty = 0;
        for (InventoryStock s : allStock) {
            if (s.getCostPrice() == null || s.getQuantity() == null) continue;
            Product p = productMap.get(s.getProductId());
            String cat = p != null ? p.getCategory() : null;
            BigDecimal marketPrice = cat != null ? categoryPriceMap.get(cat) : null;
            if (marketPrice != null && marketPrice.compareTo(s.getCostPrice()) >= 0) {
                profitQty += s.getQuantity().doubleValue();
            }
        }
        double profitRatio = totalQty > 0 ? profitQty / totalQty : 1.0;

        // 仓库集中度
        Map<String, Double> warehouseQty = allStock.stream()
                .collect(Collectors.groupingBy(
                        s -> s.getWarehouseCode() != null ? s.getWarehouseCode() : "DEFAULT",
                        Collectors.summingDouble(s -> s.getQuantity().doubleValue())));
        double maxWhRatio = warehouseQty.isEmpty() ? 1.0 :
                warehouseQty.values().stream().max(Double::compare).orElse(totalQty) / totalQty;

        InventoryHealthScorer.ScoreInput input = InventoryHealthScorer.ScoreInput.builder()
                .age0to15Ratio(totalQty > 0 ? qty0_15 / totalQty : 1)
                .age16to30Ratio(totalQty > 0 ? qty16_30 / totalQty : 0)
                .age31to60Ratio(totalQty > 0 ? qty31_60 / totalQty : 0)
                .ageOver60Ratio(totalQty > 0 ? qty60plus / totalQty : 0)
                .priceChange7d(avgChange7d)
                .turnoverDays(turnoverDays)
                .slowMovingRatio(slowRatio)
                .profitRatio(profitRatio)
                .maxWarehouseRatio(maxWhRatio)
                .build();

        InventoryHealthScorer.ScoreResult result = healthScorer.score(input);

        HealthScore hs = new HealthScore();
        hs.setTenantId(tenantId);
        hs.setScoreDate(today);
        hs.setTotalScore(result.getTotalScore());
        hs.setScoreLevel(result.getScoreLevel());
        hs.setAgeScore(result.getAgeScore());
        hs.setPriceRiskScore(result.getPriceRiskScore());
        hs.setTurnoverScore(result.getTurnoverScore());
        hs.setSlowMovingScore(result.getSlowMovingScore());
        hs.setProfitLossScore(result.getProfitLossScore());
        hs.setWarehouseScore(result.getWarehouseScore());
        hs.setRiskItems(String.join(",", result.getRiskItems()));
        hs.setCreateTime(LocalDateTime.now());

        healthScoreMapper.delete(new LambdaQueryWrapper<HealthScore>()
                .eq(HealthScore::getTenantId, tenantId).eq(HealthScore::getScoreDate, today));
        healthScoreMapper.insert(hs);
    }

    private void calculateDepreciation(Long tenantId, LocalDate today) {
        List<InventoryStock> allStock = stockMapper.selectList(
                new LambdaQueryWrapper<InventoryStock>()
                        .eq(InventoryStock::getTenantId, tenantId)
                        .gt(InventoryStock::getQuantity, 0));
        if (allStock.isEmpty()) return;

        Map<Long, Product> pm = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId))
                .stream().collect(Collectors.toMap(Product::getId, p -> p));

        List<RegionalPrice> todayPrices = regionalPriceMapper.selectByDate(tenantId, today);
        Map<String, BigDecimal> categoryPriceMap = todayPrices.stream()
                .collect(Collectors.toMap(RegionalPrice::getCategory, RegionalPrice::getAvgPrice, (a, b) -> b));

        // 连续下跌天数
        int dropDays = 0;
        for (int i = 1; i <= 7; i++) {
            List<RegionalPrice> dayPrices = regionalPriceMapper.selectByDate(tenantId, today.minusDays(i));
            boolean anyDrop = dayPrices.stream()
                    .anyMatch(p -> p.getPriceChange1d() != null && p.getPriceChange1d().doubleValue() < 0);
            if (anyDrop) dropDays++;
            else break;
        }

        List<DepreciationCalculator.StockItem> items = new ArrayList<>();
        for (InventoryStock s : allStock) {
            Product p = pm.get(s.getProductId());
            if (p == null || s.getCostPrice() == null) continue;

            BigDecimal marketPrice = categoryPriceMap.getOrDefault(p.getCategory(), s.getCostPrice());

            items.add(DepreciationCalculator.StockItem.builder()
                    .productId(p.getId())
                    .productName(p.getProductName())
                    .spec(p.getSpec())
                    .quantity(s.getQuantity())
                    .costPrice(s.getCostPrice())
                    .marketPrice(marketPrice)
                    .build());
        }

        DepreciationCalculator.DepreciationResult result = depreciationCalc.calculate(items, dropDays);

        DepreciationSnapshot snap = new DepreciationSnapshot();
        snap.setTenantId(tenantId);
        snap.setSnapshotDate(today);
        snap.setTotalStockQty(result.getTotalStockQty());
        snap.setTotalCostAmount(result.getTotalCostAmount());
        snap.setTotalDepreciation(result.getTotalDepreciation());
        snap.setDepreciationRate(result.getDepreciationRate());
        snap.setRiskLevel(result.getRiskLevel());
        snap.setLossSpecCount(result.getLossSpecCount());
        snap.setProfitSpecCount(result.getProfitSpecCount());
        snap.setConsecutiveDropDays(dropDays);
        snap.setCreateTime(LocalDateTime.now());

        depreciationMapper.delete(new LambdaQueryWrapper<DepreciationSnapshot>()
                .eq(DepreciationSnapshot::getTenantId, tenantId)
                .eq(DepreciationSnapshot::getSnapshotDate, today));
        depreciationMapper.insert(snap);
    }

    private List<String> getMainCategories(Long tenantId) {
        List<Product> products = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId));
        return products.stream().map(Product::getCategory).distinct()
                .sorted().limit(8).collect(Collectors.toList());
    }

    // ===== VO =====
    @lombok.Data
    public static class RiskDashboard {
        private List<RegionalPrice> regionalPrices;
        private TrendInfo trend;
        private List<CategoryTrendItem> categoryTrends;
        private HealthInfo health;
        private DepreciationInfo depreciation;
        private String systemAdvice;

        @lombok.Data
        public static class TrendInfo {
            private String status;
            private String statusLabel;
            private double change7d;
            private String advice;
            private int consecutiveUpDays;
            private int consecutiveDownDays;
        }

        @lombok.Data
        public static class CategoryTrendItem {
            private String category;
            private String status;
            private double change7d;
        }

        @lombok.Data
        public static class HealthInfo {
            private BigDecimal totalScore;
            private String scoreLevel;
            private BigDecimal ageScore;
            private BigDecimal priceRiskScore;
            private BigDecimal turnoverScore;
            private BigDecimal slowMovingScore;
            private BigDecimal profitLossScore;
            private BigDecimal warehouseScore;
            private String riskItems;
        }

        @lombok.Data
        public static class DepreciationInfo {
            private BigDecimal totalStockQty;
            private BigDecimal totalDepreciation;
            private BigDecimal depreciationRate;
            private String riskLevel;
            private int lossSpecCount;
            private int profitSpecCount;
        }
    }
}
