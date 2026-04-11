package com.steelai.service.sync;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import com.steelai.erp.adapter.ErpAdapter;
import com.steelai.erp.adapter.ErpAdapterFactory;
import com.steelai.erp.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * ERP数据同步服务
 * 支持全量同步和增量同步，自动字段映射+数据校验+去重+写入本地库
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ErpSyncService {

    private final ErpAdapterFactory adapterFactory;
    private final TenantMapper tenantMapper;
    private final ProductMapper productMapper;
    private final InventoryStockMapper stockMapper;
    private final SalesRecordMapper salesRecordMapper;
    private final PurchaseRecordMapper purchaseRecordMapper;
    private final SyncLogMapper syncLogMapper;
    private final ObjectMapper objectMapper;

    /**
     * 全量同步（商品+库存+近N天单据）
     */
    public Map<String, SyncLog> fullSync(int salesDays) {
        Map<String, SyncLog> results = new LinkedHashMap<>();
        results.put("PRODUCT", syncProducts());
        results.put("STOCK", syncInventory());
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(salesDays);
        results.put("SALES", syncSalesOrders(start, end));
        results.put("PURCHASE", syncPurchaseOrders(start, end));
        return results;
    }

    /**
     * 增量同步（最近N小时的单据）
     */
    public Map<String, SyncLog> incrementalSync(int hours) {
        Map<String, SyncLog> results = new LinkedHashMap<>();
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(Math.max(hours / 24, 1));
        results.put("SALES", syncSalesOrders(start, end));
        results.put("PURCHASE", syncPurchaseOrders(start, end));
        return results;
    }

    /**
     * 同步商品主数据
     */
    @Transactional
    public SyncLog syncProducts() {
        Long tenantId = TenantContext.getTenantId();
        SyncLog logEntry = createLog(tenantId, "FULL", "PRODUCT");

        try {
            ErpAdapter adapter = getAdapter(tenantId, logEntry);
            if (adapter == null) return logEntry;

            ErpConnectionConfig config = getConfig(tenantId);
            List<ErpProduct> erpProducts = adapter.syncProducts(config);
            logEntry.setTotalCount(erpProducts.size());

            int success = 0, skip = 0, fail = 0;
            StringBuilder errors = new StringBuilder();

            for (ErpProduct ep : erpProducts) {
                try {
                    if (ep.getProductCode() == null || ep.getProductCode().isEmpty()) {
                        skip++;
                        continue;
                    }

                    Product existing = productMapper.selectOne(
                            new LambdaQueryWrapper<Product>()
                                    .eq(Product::getTenantId, tenantId)
                                    .eq(Product::getProductCode, ep.getProductCode()));

                    if (existing != null) {
                        existing.setProductName(ep.getProductName() != null ? ep.getProductName() : existing.getProductName());
                        existing.setSpec(ep.getSpec() != null ? ep.getSpec() : existing.getSpec());
                        existing.setCategory(ep.getCategory() != null ? ep.getCategory() : existing.getCategory());
                        existing.setUnit(ep.getUnit() != null ? ep.getUnit() : existing.getUnit());
                        existing.setProducer(ep.getProducer());
                        existing.setMaterial(ep.getMaterial());
                        existing.setUnitWeight(ep.getUnitWeight());
                        existing.setUpdateTime(LocalDateTime.now());
                        productMapper.updateById(existing);
                    } else {
                        Product p = new Product();
                        p.setTenantId(tenantId);
                        p.setProductCode(ep.getProductCode());
                        p.setProductName(ep.getProductName() != null ? ep.getProductName() : ep.getProductCode());
                        p.setCategory(ep.getCategory() != null ? ep.getCategory() : "其他");
                        p.setSpec(ep.getSpec());
                        p.setMaterial(ep.getMaterial());
                        p.setProducer(ep.getProducer());
                        p.setUnit(ep.getUnit() != null ? ep.getUnit() : "吨");
                        p.setUnitWeight(ep.getUnitWeight());
                        p.setCreateTime(LocalDateTime.now());
                        p.setUpdateTime(LocalDateTime.now());
                        productMapper.insert(p);
                    }
                    success++;
                } catch (Exception e) {
                    fail++;
                    if (errors.length() < 2000) {
                        errors.append(ep.getProductCode()).append(": ").append(e.getMessage()).append("\n");
                    }
                }
            }

            finishLog(logEntry, success, fail, skip, errors.toString());
        } catch (Exception e) {
            failLog(logEntry, e);
        }
        return logEntry;
    }

    /**
     * 同步库存数据
     */
    @Transactional
    public SyncLog syncInventory() {
        Long tenantId = TenantContext.getTenantId();
        SyncLog logEntry = createLog(tenantId, "FULL", "STOCK");

        try {
            ErpAdapter adapter = getAdapter(tenantId, logEntry);
            if (adapter == null) return logEntry;

            ErpConnectionConfig config = getConfig(tenantId);
            List<ErpInventory> erpInventory = adapter.syncInventory(config);
            logEntry.setTotalCount(erpInventory.size());

            Map<String, Product> productMap = productMapper.selectList(
                    new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId))
                    .stream().collect(Collectors.toMap(Product::getProductCode, p -> p, (a, b) -> b));

            int success = 0, skip = 0, fail = 0;
            StringBuilder errors = new StringBuilder();

            for (ErpInventory ei : erpInventory) {
                try {
                    if (ei.getProductCode() == null || ei.getQuantity() == null
                            || ei.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                        skip++;
                        continue;
                    }

                    Product product = productMap.get(ei.getProductCode());
                    if (product == null) {
                        skip++;
                        continue;
                    }

                    InventoryStock existing = stockMapper.selectOne(
                            new LambdaQueryWrapper<InventoryStock>()
                                    .eq(InventoryStock::getTenantId, tenantId)
                                    .eq(InventoryStock::getProductId, product.getId())
                                    .eq(InventoryStock::getWarehouseCode,
                                            ei.getWarehouseCode() != null ? ei.getWarehouseCode() : "DEFAULT")
                                    .eq(ei.getBatchNo() != null, InventoryStock::getBatchNo, ei.getBatchNo())
                                    .last("LIMIT 1"));

                    if (existing != null) {
                        existing.setQuantity(ei.getQuantity());
                        existing.setAvailableQty(ei.getAvailableQty() != null ? ei.getAvailableQty() : ei.getQuantity());
                        if (ei.getCostPrice() != null) existing.setCostPrice(ei.getCostPrice());
                        existing.setUpdateTime(LocalDateTime.now());
                        stockMapper.updateById(existing);
                    } else {
                        InventoryStock stock = new InventoryStock();
                        stock.setTenantId(tenantId);
                        stock.setProductId(product.getId());
                        stock.setWarehouseCode(ei.getWarehouseCode() != null ? ei.getWarehouseCode() : "DEFAULT");
                        stock.setBatchNo(ei.getBatchNo());
                        stock.setInboundDate(ei.getInboundDate() != null ? ei.getInboundDate() : LocalDate.now());
                        stock.setQuantity(ei.getQuantity());
                        stock.setAvailableQty(ei.getAvailableQty() != null ? ei.getAvailableQty() : ei.getQuantity());
                        stock.setCostPrice(ei.getCostPrice());
                        stock.setStatus(0);
                        stock.setStockAge(0);
                        stock.setCreateTime(LocalDateTime.now());
                        stock.setUpdateTime(LocalDateTime.now());
                        stockMapper.insert(stock);
                    }
                    success++;
                } catch (Exception e) {
                    fail++;
                    if (errors.length() < 2000) {
                        errors.append(ei.getProductCode()).append(": ").append(e.getMessage()).append("\n");
                    }
                }
            }

            finishLog(logEntry, success, fail, skip, errors.toString());
        } catch (Exception e) {
            failLog(logEntry, e);
        }
        return logEntry;
    }

    /**
     * 同步销售单据
     */
    @Transactional
    public SyncLog syncSalesOrders(LocalDate startDate, LocalDate endDate) {
        Long tenantId = TenantContext.getTenantId();
        SyncLog logEntry = createLog(tenantId, "INCREMENTAL", "SALES");

        try {
            ErpAdapter adapter = getAdapter(tenantId, logEntry);
            if (adapter == null) return logEntry;

            ErpConnectionConfig config = getConfig(tenantId);
            List<ErpSalesOrder> orders = adapter.syncSalesOrders(config, startDate, endDate);
            logEntry.setTotalCount(orders.size());

            Map<String, Product> productMap = productMapper.selectList(
                    new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId))
                    .stream().collect(Collectors.toMap(Product::getProductCode, p -> p, (a, b) -> b));

            Set<String> existingOrders = salesRecordMapper.selectList(
                    new LambdaQueryWrapper<SalesRecord>()
                            .eq(SalesRecord::getTenantId, tenantId)
                            .between(SalesRecord::getOrderDate, startDate, endDate)
                            .select(SalesRecord::getOrderNo))
                    .stream().map(SalesRecord::getOrderNo).collect(Collectors.toSet());

            int success = 0, skip = 0, fail = 0;
            StringBuilder errors = new StringBuilder();

            for (ErpSalesOrder eo : orders) {
                try {
                    if (eo.getProductCode() == null || eo.getOrderDate() == null) { skip++; continue; }
                    if (eo.getQuantity() == null || eo.getQuantity().compareTo(BigDecimal.ZERO) <= 0) { skip++; continue; }

                    String dedupeKey = eo.getOrderNo() + "|" + eo.getProductCode();
                    if (existingOrders.contains(eo.getOrderNo())) { skip++; continue; }

                    Product product = productMap.get(eo.getProductCode());
                    if (product == null) { skip++; continue; }

                    SalesRecord sr = new SalesRecord();
                    sr.setTenantId(tenantId);
                    sr.setProductId(product.getId());
                    sr.setOrderNo(eo.getOrderNo());
                    sr.setOrderDate(eo.getOrderDate());
                    sr.setQuantity(eo.getQuantity());
                    sr.setPrice(eo.getPrice());
                    sr.setCustomerCode(eo.getCustomerCode());
                    sr.setPickupQty(eo.getPickupQty());
                    sr.setCreateTime(LocalDateTime.now());
                    salesRecordMapper.insert(sr);
                    existingOrders.add(eo.getOrderNo());
                    success++;
                } catch (Exception e) {
                    fail++;
                    if (errors.length() < 2000) {
                        errors.append(eo.getOrderNo()).append(": ").append(e.getMessage()).append("\n");
                    }
                }
            }

            finishLog(logEntry, success, fail, skip, errors.toString());
        } catch (Exception e) {
            failLog(logEntry, e);
        }
        return logEntry;
    }

    /**
     * 同步采购单据
     */
    @Transactional
    public SyncLog syncPurchaseOrders(LocalDate startDate, LocalDate endDate) {
        Long tenantId = TenantContext.getTenantId();
        SyncLog logEntry = createLog(tenantId, "INCREMENTAL", "PURCHASE");

        try {
            ErpAdapter adapter = getAdapter(tenantId, logEntry);
            if (adapter == null) return logEntry;

            ErpConnectionConfig config = getConfig(tenantId);
            List<ErpPurchaseOrder> orders = adapter.syncPurchaseOrders(config, startDate, endDate);
            logEntry.setTotalCount(orders.size());

            Map<String, Product> productMap = productMapper.selectList(
                    new LambdaQueryWrapper<Product>().eq(Product::getTenantId, tenantId))
                    .stream().collect(Collectors.toMap(Product::getProductCode, p -> p, (a, b) -> b));

            Set<String> existingOrders = purchaseRecordMapper.selectList(
                    new LambdaQueryWrapper<PurchaseRecord>()
                            .eq(PurchaseRecord::getTenantId, tenantId)
                            .between(PurchaseRecord::getOrderDate, startDate, endDate)
                            .select(PurchaseRecord::getOrderNo))
                    .stream().map(PurchaseRecord::getOrderNo).collect(Collectors.toSet());

            int success = 0, skip = 0, fail = 0;
            StringBuilder errors = new StringBuilder();

            for (ErpPurchaseOrder eo : orders) {
                try {
                    if (eo.getProductCode() == null || eo.getOrderDate() == null) { skip++; continue; }
                    if (eo.getQuantity() == null || eo.getQuantity().compareTo(BigDecimal.ZERO) <= 0) { skip++; continue; }
                    if (existingOrders.contains(eo.getOrderNo())) { skip++; continue; }

                    Product product = productMap.get(eo.getProductCode());
                    if (product == null) { skip++; continue; }

                    PurchaseRecord pr = new PurchaseRecord();
                    pr.setTenantId(tenantId);
                    pr.setProductId(product.getId());
                    pr.setOrderNo(eo.getOrderNo());
                    pr.setOrderDate(eo.getOrderDate());
                    pr.setQuantity(eo.getQuantity());
                    pr.setPrice(eo.getPrice());
                    pr.setSupplierCode(eo.getSupplierCode());
                    pr.setExpectedArrivalDate(eo.getExpectedArrivalDate());
                    pr.setActualArrivalDate(eo.getActualArrivalDate());
                    pr.setCreateTime(LocalDateTime.now());
                    purchaseRecordMapper.insert(pr);
                    existingOrders.add(eo.getOrderNo());
                    success++;
                } catch (Exception e) {
                    fail++;
                    if (errors.length() < 2000) {
                        errors.append(eo.getOrderNo()).append(": ").append(e.getMessage()).append("\n");
                    }
                }
            }

            finishLog(logEntry, success, fail, skip, errors.toString());
        } catch (Exception e) {
            failLog(logEntry, e);
        }
        return logEntry;
    }

    /**
     * 查询同步日志
     */
    public List<SyncLog> listLogs(int limit) {
        Long tenantId = TenantContext.getTenantId();
        return syncLogMapper.selectList(
                new LambdaQueryWrapper<SyncLog>()
                        .eq(SyncLog::getTenantId, tenantId)
                        .orderByDesc(SyncLog::getCreateTime)
                        .last("LIMIT " + limit));
    }

    // ===== helpers =====

    private ErpAdapter getAdapter(Long tenantId, SyncLog logEntry) {
        Tenant tenant = tenantMapper.selectById(tenantId);
        if (tenant == null || tenant.getErpType() == null || tenant.getErpType().isEmpty()) {
            failLog(logEntry, new RuntimeException("租户未配置ERP类型"));
            return null;
        }
        logEntry.setErpType(tenant.getErpType());
        if (!adapterFactory.hasAdapter(tenant.getErpType())) {
            failLog(logEntry, new RuntimeException("不支持的ERP类型: " + tenant.getErpType()));
            return null;
        }
        return adapterFactory.getAdapter(tenant.getErpType());
    }

    @SuppressWarnings("unchecked")
    private ErpConnectionConfig getConfig(Long tenantId) {
        Tenant tenant = tenantMapper.selectById(tenantId);
        ErpConnectionConfig config = new ErpConnectionConfig();
        if (tenant.getErpConfig() != null && !tenant.getErpConfig().isEmpty()) {
            try {
                Map<String, String> map = objectMapper.readValue(tenant.getErpConfig(), Map.class);
                config.setDbUrl(map.get("dbUrl"));
                config.setDbUsername(map.getOrDefault("dbUsername", map.get("username")));
                config.setDbPassword(map.getOrDefault("dbPassword", map.get("password")));
                config.setBaseUrl(map.get("baseUrl"));
                config.setApiKey(map.get("apiKey"));
                config.setExtra(map);
            } catch (Exception e) {
                log.warn("解析ERP配置JSON失败: {}", e.getMessage());
            }
        }
        return config;
    }

    private SyncLog createLog(Long tenantId, String syncType, String dataType) {
        SyncLog logEntry = new SyncLog();
        logEntry.setTenantId(tenantId);
        logEntry.setSyncType(syncType);
        logEntry.setDataType(dataType);
        logEntry.setStartTime(LocalDateTime.now());
        logEntry.setStatus("RUNNING");
        logEntry.setTotalCount(0);
        logEntry.setSuccessCount(0);
        logEntry.setFailCount(0);
        logEntry.setSkipCount(0);
        logEntry.setCreateTime(LocalDateTime.now());
        syncLogMapper.insert(logEntry);
        return logEntry;
    }

    private void finishLog(SyncLog logEntry, int success, int fail, int skip, String errors) {
        logEntry.setSuccessCount(success);
        logEntry.setFailCount(fail);
        logEntry.setSkipCount(skip);
        logEntry.setErrorDetail(errors.isEmpty() ? null : errors);
        logEntry.setEndTime(LocalDateTime.now());
        logEntry.setStatus(fail == 0 ? "SUCCESS" : "PARTIAL");
        syncLogMapper.updateById(logEntry);
        log.info("同步完成 [{}] 总{}条, 成功{}, 失败{}, 跳过{}",
                logEntry.getDataType(), logEntry.getTotalCount(), success, fail, skip);
    }

    private void failLog(SyncLog logEntry, Exception e) {
        logEntry.setEndTime(LocalDateTime.now());
        logEntry.setStatus("FAIL");
        logEntry.setErrorDetail(e.getMessage());
        syncLogMapper.updateById(logEntry);
        log.error("同步失败 [{}]: {}", logEntry.getDataType(), e.getMessage());
    }
}
