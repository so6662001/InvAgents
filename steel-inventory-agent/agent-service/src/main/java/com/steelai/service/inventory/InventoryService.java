package com.steelai.service.inventory;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.steelai.algorithm.analysis.InventoryAnalyzer;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.dto.InventoryQueryDTO;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import com.steelai.domain.vo.InventoryDetailVO;
import com.steelai.domain.vo.InventoryOverviewVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryStockMapper stockMapper;
    private final ProductMapper productMapper;
    private final SafetyStockMapper safetyStockMapper;
    private final InventoryAlertMapper alertMapper;
    private final InventoryAnalyzer analyzer;

    /**
     * 库存概览仪表板
     */
    public InventoryOverviewVO getOverview() {
        Long tenantId = TenantContext.getTenantId();
        InventoryOverviewVO vo = new InventoryOverviewVO();

        List<InventoryStock> allStock = stockMapper.selectList(
                new LambdaQueryWrapper<InventoryStock>()
                        .eq(InventoryStock::getTenantId, tenantId)
                        .gt(InventoryStock::getQuantity, 0));

        BigDecimal totalStock = allStock.stream()
                .map(InventoryStock::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setTotalStock(totalStock);

        Set<Long> productIds = allStock.stream()
                .map(InventoryStock::getProductId).collect(Collectors.toSet());
        vo.setTotalProducts(productIds.size());

        long backlogCount = allStock.stream()
                .filter(s -> s.getStatus() != null && s.getStatus() == 1).count();
        BigDecimal backlogStock = allStock.stream()
                .filter(s -> s.getStatus() != null && s.getStatus() == 1)
                .map(InventoryStock::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setBacklogStock(backlogStock);
        vo.setBacklogProducts((int) allStock.stream()
                .filter(s -> s.getStatus() != null && s.getStatus() == 1)
                .map(InventoryStock::getProductId).distinct().count());

        BigDecimal slowStock = allStock.stream()
                .filter(s -> s.getStatus() != null && s.getStatus() == 2)
                .map(InventoryStock::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setSlowMovingStock(slowStock);
        vo.setSlowMovingProducts((int) allStock.stream()
                .filter(s -> s.getStatus() != null && s.getStatus() == 2)
                .map(InventoryStock::getProductId).distinct().count());

        vo.setShortageProducts((int) allStock.stream()
                .filter(s -> s.getStatus() != null && s.getStatus() == 3)
                .map(InventoryStock::getProductId).distinct().count());

        BigDecimal totalValue = allStock.stream()
                .map(s -> s.getQuantity().multiply(
                        s.getCostPrice() != null ? s.getCostPrice() : BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setTotalValue(totalValue);

        double avgAge = allStock.stream()
                .mapToInt(s -> s.getStockAge() != null ? s.getStockAge() : 0)
                .average().orElse(0);
        vo.setAvgStockAge(avgAge);

        Long todayAlerts = alertMapper.selectCount(
                new LambdaQueryWrapper<InventoryAlert>()
                        .eq(InventoryAlert::getTenantId, tenantId)
                        .eq(InventoryAlert::getHandled, 0));
        vo.setTodayAlerts(todayAlerts.intValue());

        return vo;
    }

    /**
     * 分页查询库存明细
     */
    public IPage<InventoryDetailVO> queryInventory(InventoryQueryDTO query) {
        Long tenantId = TenantContext.getTenantId();

        LambdaQueryWrapper<Product> productQuery = new LambdaQueryWrapper<Product>()
                .eq(Product::getTenantId, tenantId);
        if (query.getCategory() != null) {
            productQuery.eq(Product::getCategory, query.getCategory());
        }
        if (query.getSpec() != null) {
            productQuery.like(Product::getSpec, query.getSpec());
        }
        if (query.getMaterial() != null) {
            productQuery.like(Product::getMaterial, query.getMaterial());
        }
        if (query.getKeyword() != null) {
            productQuery.and(w -> w.like(Product::getProductName, query.getKeyword())
                    .or().like(Product::getProductCode, query.getKeyword()));
        }

        List<Product> products = productMapper.selectList(productQuery);
        if (products.isEmpty()) {
            return new Page<>(query.getPage(), query.getSize());
        }

        Map<Long, Product> productMap = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        List<SafetyStock> safetyStocks = safetyStockMapper.selectList(
                new LambdaQueryWrapper<SafetyStock>()
                        .eq(SafetyStock::getTenantId, tenantId)
                        .in(SafetyStock::getProductId, productMap.keySet()));
        Map<Long, SafetyStock> safetyMap = safetyStocks.stream()
                .collect(Collectors.toMap(SafetyStock::getProductId, s -> s, (a, b) -> b));

        LambdaQueryWrapper<InventoryStock> stockQuery = new LambdaQueryWrapper<InventoryStock>()
                .eq(InventoryStock::getTenantId, tenantId)
                .in(InventoryStock::getProductId, productMap.keySet())
                .gt(InventoryStock::getQuantity, 0);

        if (query.getStatus() != null) {
            int statusCode = switch (query.getStatus()) {
                case "BACKLOG" -> 1;
                case "SLOW_MOVING" -> 2;
                case "SHORTAGE" -> 3;
                default -> 0;
            };
            stockQuery.eq(InventoryStock::getStatus, statusCode);
        }
        if (query.getMinStockAge() != null) {
            stockQuery.ge(InventoryStock::getStockAge, query.getMinStockAge());
        }
        if (query.getMaxStockAge() != null) {
            stockQuery.le(InventoryStock::getStockAge, query.getMaxStockAge());
        }

        List<InventoryStock> stockList = stockMapper.selectList(stockQuery);

        Map<Long, List<InventoryStock>> grouped = stockList.stream()
                .collect(Collectors.groupingBy(InventoryStock::getProductId));

        List<InventoryDetailVO> voList = new ArrayList<>();
        for (Map.Entry<Long, List<InventoryStock>> entry : grouped.entrySet()) {
            Long productId = entry.getKey();
            List<InventoryStock> stocks = entry.getValue();
            Product product = productMap.get(productId);
            if (product == null) continue;

            InventoryDetailVO vo = new InventoryDetailVO();
            vo.setProductId(productId);
            vo.setProductCode(product.getProductCode());
            vo.setProductName(product.getProductName());
            vo.setCategory(product.getCategory());
            vo.setSpec(product.getSpec());
            vo.setMaterial(product.getMaterial());
            vo.setProducer(product.getProducer());

            BigDecimal totalQty = stocks.stream()
                    .map(InventoryStock::getQuantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            vo.setTotalQty(totalQty);

            BigDecimal availQty = stocks.stream()
                    .map(InventoryStock::getAvailableQty)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            vo.setAvailableQty(availQty);

            int maxAge = stocks.stream()
                    .mapToInt(s -> s.getStockAge() != null ? s.getStockAge() : 0)
                    .max().orElse(0);
            vo.setMaxStockAge(maxAge);

            BigDecimal value = stocks.stream()
                    .map(s -> s.getQuantity().multiply(
                            s.getCostPrice() != null ? s.getCostPrice() : BigDecimal.ZERO))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            vo.setStockValue(value);

            SafetyStock ss = safetyMap.get(productId);
            if (ss != null) {
                vo.setSafetyQty(ss.getActualQty());
                if (ss.getActualQty().compareTo(BigDecimal.ZERO) > 0) {
                    vo.setDeviationRate(totalQty.divide(ss.getActualQty(), 4, RoundingMode.HALF_UP));
                }
            }

            InventoryAnalyzer.InventoryJudgment judgment = analyzer.judge(
                    InventoryAnalyzer.JudgmentInput.builder()
                            .currentQty(totalQty)
                            .safetyQty(ss != null ? ss.getActualQty() : BigDecimal.ZERO)
                            .maxStockAge(maxAge)
                            .build());
            vo.setStatus(judgment.getStatus());

            voList.add(vo);
        }

        voList.sort(Comparator.comparing(InventoryDetailVO::getStatus,
                Comparator.comparingInt(s -> switch (s) {
                    case "SHORTAGE" -> 0;
                    case "BACKLOG" -> 1;
                    case "SLOW_MOVING" -> 2;
                    default -> 3;
                })));

        int start = (query.getPage() - 1) * query.getSize();
        int end = Math.min(start + query.getSize(), voList.size());
        List<InventoryDetailVO> pageList = start < voList.size()
                ? voList.subList(start, end) : Collections.emptyList();

        Page<InventoryDetailVO> page = new Page<>(query.getPage(), query.getSize(), voList.size());
        page.setRecords(pageList);
        return page;
    }
}
