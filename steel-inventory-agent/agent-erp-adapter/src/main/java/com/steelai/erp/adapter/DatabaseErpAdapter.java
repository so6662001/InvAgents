package com.steelai.erp.adapter;

import com.steelai.erp.model.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

/**
 * 数据库直连ERP适配器
 * 适用于可直接读取数据库的ERP系统（如部分国产ERP）
 */
@Slf4j
@Component
public class DatabaseErpAdapter implements ErpAdapter {

    @Override
    public String getType() {
        return "database";
    }

    @Override
    public boolean testConnection(ErpConnectionConfig config) {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            java.sql.Connection conn = java.sql.DriverManager.getConnection(
                    config.getDbUrl(), config.getDbUsername(), config.getDbPassword());
            boolean valid = conn.isValid(5);
            conn.close();
            return valid;
        } catch (Exception e) {
            log.error("ERP数据库连接测试失败: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public List<ErpProduct> syncProducts(ErpConnectionConfig config) {
        log.info("Database ERP adapter - syncProducts placeholder. 需要根据具体ERP表结构实现SQL查询");
        return Collections.emptyList();
    }

    @Override
    public List<ErpInventory> syncInventory(ErpConnectionConfig config) {
        log.info("Database ERP adapter - syncInventory placeholder");
        return Collections.emptyList();
    }

    @Override
    public List<ErpSalesOrder> syncSalesOrders(ErpConnectionConfig config,
                                                LocalDate startDate, LocalDate endDate) {
        log.info("Database ERP adapter - syncSalesOrders placeholder");
        return Collections.emptyList();
    }

    @Override
    public List<ErpPurchaseOrder> syncPurchaseOrders(ErpConnectionConfig config,
                                                      LocalDate startDate, LocalDate endDate) {
        log.info("Database ERP adapter - syncPurchaseOrders placeholder");
        return Collections.emptyList();
    }
}
