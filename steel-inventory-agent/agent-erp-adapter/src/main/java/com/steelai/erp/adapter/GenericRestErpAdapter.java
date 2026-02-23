package com.steelai.erp.adapter;

import com.steelai.erp.model.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

/**
 * 通用REST API ERP适配器
 * 适用于提供RESTful API的ERP系统
 */
@Slf4j
@Component
public class GenericRestErpAdapter implements ErpAdapter {

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public String getType() {
        return "generic_rest";
    }

    @Override
    public boolean testConnection(ErpConnectionConfig config) {
        try {
            String url = config.getBaseUrl() + "/api/health";
            restTemplate.getForObject(url, String.class);
            return true;
        } catch (Exception e) {
            log.error("ERP连接测试失败: {}", e.getMessage());
            return false;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ErpProduct> syncProducts(ErpConnectionConfig config) {
        try {
            String url = config.getBaseUrl() + "/api/products";
            return restTemplate.getForObject(url, List.class);
        } catch (Exception e) {
            log.error("同步商品数据失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ErpInventory> syncInventory(ErpConnectionConfig config) {
        try {
            String url = config.getBaseUrl() + "/api/inventory";
            return restTemplate.getForObject(url, List.class);
        } catch (Exception e) {
            log.error("同步库存数据失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ErpSalesOrder> syncSalesOrders(ErpConnectionConfig config,
                                                LocalDate startDate, LocalDate endDate) {
        try {
            String url = String.format("%s/api/sales?start=%s&end=%s",
                    config.getBaseUrl(), startDate, endDate);
            return restTemplate.getForObject(url, List.class);
        } catch (Exception e) {
            log.error("同步销售单据失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ErpPurchaseOrder> syncPurchaseOrders(ErpConnectionConfig config,
                                                      LocalDate startDate, LocalDate endDate) {
        try {
            String url = String.format("%s/api/purchases?start=%s&end=%s",
                    config.getBaseUrl(), startDate, endDate);
            return restTemplate.getForObject(url, List.class);
        } catch (Exception e) {
            log.error("同步采购单据失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }
}
