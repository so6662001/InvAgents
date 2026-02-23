package com.steelai.service.monitor;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.algorithm.analysis.InventoryAnalyzer;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import com.steelai.domain.vo.AlertVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 库存监控服务 - 积压/滞销/缺货检测与预警
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryMonitorService {

    private final InventoryStockMapper stockMapper;
    private final SafetyStockMapper safetyStockMapper;
    private final ProductMapper productMapper;
    private final InventoryAlertMapper alertMapper;
    private final InventoryAnalyzer analyzer;

    /**
     * 全量库存状态检测（由定时任务调用）
     */
    @Transactional
    public int runFullCheck() {
        Long tenantId = TenantContext.getTenantId();
        int alertCount = 0;

        updateStockAge(tenantId);

        List<Product> products = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId));
        Map<Long, Product> pm = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        List<SafetyStock> safetyStocks = safetyStockMapper.selectList(
                new LambdaQueryWrapper<SafetyStock>().eq(SafetyStock::getTenantId, tenantId));
        Map<Long, SafetyStock> ssMap = safetyStocks.stream()
                .collect(Collectors.toMap(SafetyStock::getProductId, s -> s, (a, b) -> b));

        List<InventoryStock> allStock = stockMapper.selectList(
                new LambdaQueryWrapper<InventoryStock>()
                        .eq(InventoryStock::getTenantId, tenantId)
                        .gt(InventoryStock::getQuantity, 0));

        Map<Long, List<InventoryStock>> grouped = allStock.stream()
                .collect(Collectors.groupingBy(InventoryStock::getProductId));

        for (Map.Entry<Long, List<InventoryStock>> entry : grouped.entrySet()) {
            Long productId = entry.getKey();
            List<InventoryStock> stocks = entry.getValue();
            Product product = pm.get(productId);
            SafetyStock ss = ssMap.get(productId);

            BigDecimal totalQty = stocks.stream()
                    .map(InventoryStock::getQuantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            int maxAge = stocks.stream()
                    .mapToInt(s -> s.getStockAge() != null ? s.getStockAge() : 0)
                    .max().orElse(0);

            InventoryAnalyzer.InventoryJudgment judgment = analyzer.judge(
                    InventoryAnalyzer.JudgmentInput.builder()
                            .currentQty(totalQty)
                            .safetyQty(ss != null ? ss.getActualQty() : BigDecimal.ZERO)
                            .maxStockAge(maxAge)
                            .build());

            int statusCode = switch (judgment.getStatus()) {
                case "BACKLOG" -> 1;
                case "SLOW_MOVING" -> 2;
                case "SHORTAGE" -> 3;
                default -> 0;
            };

            for (InventoryStock stock : stocks) {
                stock.setStatus(statusCode);
                stockMapper.updateById(stock);
            }

            if (!"NORMAL".equals(judgment.getStatus())) {
                InventoryAlert alert = new InventoryAlert();
                alert.setTenantId(tenantId);
                alert.setProductId(productId);
                alert.setAlertType(judgment.getStatus());
                alert.setAlertLevel(judgment.getLevel());
                alert.setCurrentQty(totalQty);
                alert.setSafetyQty(ss != null ? ss.getActualQty() : BigDecimal.ZERO);
                alert.setDeviationRate(judgment.getDeviationRate());
                alert.setMessage(judgment.getMessage());
                alert.setSuggestion(judgment.getSuggestion());
                alert.setHandled(0);
                alert.setCreateTime(LocalDateTime.now());
                alertMapper.insert(alert);
                alertCount++;
            }
        }

        Set<Long> stockedProducts = grouped.keySet();
        for (Map.Entry<Long, SafetyStock> entry : ssMap.entrySet()) {
            if (!stockedProducts.contains(entry.getKey())) {
                Product product = pm.get(entry.getKey());
                SafetyStock ss = entry.getValue();

                InventoryAlert alert = new InventoryAlert();
                alert.setTenantId(tenantId);
                alert.setProductId(entry.getKey());
                alert.setAlertType("SHORTAGE");
                alert.setAlertLevel("CRITICAL");
                alert.setCurrentQty(BigDecimal.ZERO);
                alert.setSafetyQty(ss.getActualQty());
                alert.setDeviationRate(new BigDecimal("-1"));
                alert.setMessage(String.format("零库存！%s 当前无库存，安全库存%.2f",
                        product != null ? product.getProductName() : "", ss.getActualQty().doubleValue()));
                alert.setSuggestion("建议紧急采购补货");
                alert.setHandled(0);
                alert.setCreateTime(LocalDateTime.now());
                alertMapper.insert(alert);
                alertCount++;
            }
        }

        log.info("库存全量检测完成，租户={}, 预警数={}", tenantId, alertCount);
        return alertCount;
    }

    /**
     * 更新库龄
     */
    private void updateStockAge(Long tenantId) {
        List<InventoryStock> stocks = stockMapper.selectList(
                new LambdaQueryWrapper<InventoryStock>()
                        .eq(InventoryStock::getTenantId, tenantId)
                        .gt(InventoryStock::getQuantity, 0));

        LocalDate today = LocalDate.now();
        for (InventoryStock stock : stocks) {
            if (stock.getInboundDate() != null) {
                int age = (int) ChronoUnit.DAYS.between(stock.getInboundDate(), today);
                stock.setStockAge(Math.max(age, 0));
                stockMapper.updateById(stock);
            }
        }
    }

    /**
     * 查询预警列表
     */
    public List<AlertVO> listAlerts(String type, Integer handled) {
        Long tenantId = TenantContext.getTenantId();

        LambdaQueryWrapper<InventoryAlert> query = new LambdaQueryWrapper<InventoryAlert>()
                .eq(InventoryAlert::getTenantId, tenantId)
                .orderByDesc(InventoryAlert::getCreateTime);
        if (type != null) query.eq(InventoryAlert::getAlertType, type);
        if (handled != null) query.eq(InventoryAlert::getHandled, handled);

        List<InventoryAlert> alerts = alertMapper.selectList(query);

        List<Long> productIds = alerts.stream()
                .map(InventoryAlert::getProductId).distinct().collect(Collectors.toList());
        Map<Long, Product> pm = productIds.isEmpty() ? new HashMap<>() :
                productMapper.selectList(
                        new LambdaQueryWrapper<Product>().in(Product::getId, productIds))
                        .stream().collect(Collectors.toMap(Product::getId, p -> p));

        return alerts.stream().map(a -> {
            AlertVO vo = new AlertVO();
            vo.setId(a.getId());
            Product p = pm.get(a.getProductId());
            vo.setProductName(p != null ? p.getProductName() : "");
            vo.setSpec(p != null ? p.getSpec() : "");
            vo.setAlertType(a.getAlertType());
            vo.setAlertLevel(a.getAlertLevel());
            vo.setCurrentQty(a.getCurrentQty());
            vo.setSafetyQty(a.getSafetyQty());
            vo.setDeviationRate(a.getDeviationRate());
            vo.setMessage(a.getMessage());
            vo.setSuggestion(a.getSuggestion());
            vo.setHandled(a.getHandled());
            vo.setCreateTime(a.getCreateTime());
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * 处理预警
     */
    @Transactional
    public void handleAlert(Long alertId) {
        InventoryAlert alert = alertMapper.selectById(alertId);
        if (alert != null) {
            alert.setHandled(1);
            alertMapper.updateById(alert);
        }
    }
}
