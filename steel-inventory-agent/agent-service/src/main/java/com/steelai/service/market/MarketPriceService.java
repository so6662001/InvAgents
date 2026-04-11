package com.steelai.service.market;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.algorithm.analysis.MarketTrendAnalyzer;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.dto.MarketPriceInputDTO;
import com.steelai.domain.entity.MarketPrice;
import com.steelai.domain.entity.MonthlyStats;
import com.steelai.domain.mapper.MarketPriceMapper;
import com.steelai.domain.mapper.MonthlyStatsMapper;
import com.steelai.domain.mapper.SalesRecordMapper;
import com.steelai.domain.vo.ReplenishPreviewVO.CategoryTrend;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MarketPriceService {

    private final MarketPriceMapper marketPriceMapper;
    private final SalesRecordMapper salesRecordMapper;
    private final MonthlyStatsMapper monthlyStatsMapper;
    private final MarketTrendAnalyzer trendAnalyzer;

    /**
     * 手动录入市场报价
     */
    public void addPrice(MarketPriceInputDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        MarketPrice mp = new MarketPrice();
        mp.setTenantId(tenantId);
        mp.setPriceDate(dto.getPriceDate() != null ? dto.getPriceDate() : LocalDate.now());
        mp.setCategory(dto.getCategory());
        mp.setSpec(dto.getSpec());
        mp.setMaterial(dto.getMaterial());
        mp.setRegion(dto.getRegion());
        mp.setPrice(dto.getPrice());
        mp.setPriceChange(dto.getPriceChange());
        mp.setDataSource("manual");
        mp.setCreateTime(LocalDateTime.now());
        marketPriceMapper.insert(mp);
    }

    /**
     * 获取分品类行情趋势
     */
    public List<CategoryTrend> getCategoryTrends(List<String> categories) {
        Long tenantId = TenantContext.getTenantId();
        LocalDate today = LocalDate.now();
        LocalDate recentStart = today.minusDays(7);
        LocalDate prevStart = today.minusDays(14);

        List<CategoryTrend> results = new ArrayList<>();

        for (String category : categories) {
            MarketTrendAnalyzer.TrendInput.TrendInputBuilder inputBuilder =
                    MarketTrendAnalyzer.TrendInput.builder().category(category);

            // Layer 1: external market price
            double extRecent = getExternalAvgPrice(tenantId, category, recentStart, today);
            double extPrev = getExternalAvgPrice(tenantId, category, prevStart, recentStart.minusDays(1));
            inputBuilder.externalRecentAvg(extRecent).externalPrevAvg(extPrev);

            // Layer 2: internal trade price
            double intRecent = getInternalAvgPrice(tenantId, category, recentStart, today);
            double intPrev = getInternalAvgPrice(tenantId, category, prevStart, recentStart.minusDays(1));
            inputBuilder.internalRecentAvg(intRecent).internalPrevAvg(intPrev);

            // Layer 3: monthly stats fallback
            Double monthlyMomentum = getMonthlyMomentum(tenantId, category);
            inputBuilder.monthlyMomentum(monthlyMomentum);

            MarketTrendAnalyzer.TrendResult tr = trendAnalyzer.analyze(inputBuilder.build());

            CategoryTrend ct = new CategoryTrend();
            ct.setCategory(category);
            ct.setWeeklyMomentum(tr.getWeeklyMomentum());
            ct.setTrend(tr.getTrend());
            ct.setScenario(tr.getScenario());
            ct.setCoefficientAdvice(tr.getCoefficientAdvice());
            results.add(ct);
        }

        return results;
    }

    /**
     * 获取品类的当前情境
     */
    public String getCategoryScenario(String category) {
        List<CategoryTrend> trends = getCategoryTrends(List.of(category));
        return trends.isEmpty() ? "P3" : trends.get(0).getScenario();
    }

    private double getExternalAvgPrice(Long tenantId, String category,
                                        LocalDate start, LocalDate end) {
        List<MarketPrice> prices = marketPriceMapper.selectList(
                new LambdaQueryWrapper<MarketPrice>()
                        .and(w -> w.eq(MarketPrice::getTenantId, tenantId)
                                .or().eq(MarketPrice::getTenantId, 0L))
                        .eq(MarketPrice::getCategory, category)
                        .between(MarketPrice::getPriceDate, start, end)
                        .gt(MarketPrice::getPrice, 0));
        if (prices.isEmpty()) return 0;
        return prices.stream().mapToDouble(p -> p.getPrice().doubleValue()).average().orElse(0);
    }

    private double getInternalAvgPrice(Long tenantId, String category,
                                        LocalDate start, LocalDate end) {
        List<Map<String, Object>> stats = salesRecordMapper.selectSalesStats(tenantId, start, end);
        // Simplified: actual implementation would join product table for category filter
        return 0;
    }

    private Double getMonthlyMomentum(Long tenantId, String category) {
        int year = LocalDate.now().getYear();
        int month = LocalDate.now().getMonthValue();
        int prevMonth = month == 1 ? 12 : month - 1;
        int prevYear = month == 1 ? year - 1 : year;

        // Get latest monthly stats for any product in category
        List<MonthlyStats> stats = monthlyStatsMapper.selectAllProductsByMonth(
                tenantId, prevYear, prevMonth);
        if (stats.isEmpty()) return null;

        double avgMomentum = stats.stream()
                .filter(s -> s.getPriceMomentum() != null)
                .mapToDouble(s -> s.getPriceMomentum().doubleValue())
                .average().orElse(0);
        return avgMomentum;
    }
}
