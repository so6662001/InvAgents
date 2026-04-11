package com.steelai.erp.adapter;

import com.steelai.erp.model.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 用友U8/U8+ ERP适配器 — 通过SQL Server数据库直连
 */
@Slf4j
@Component
public class YonyouAdapter implements ErpAdapter {

    @Override
    public String getType() {
        return "yonyou";
    }

    @Override
    public boolean testConnection(ErpConnectionConfig config) {
        try (Connection conn = getConnection(config)) {
            return conn.isValid(5);
        } catch (Exception e) {
            log.error("用友U8连接测试失败: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public List<ErpProduct> syncProducts(ErpConnectionConfig config) {
        String sql = "SELECT cInvCode, cInvName, cInvCCode, cInvStd, cComUnitName, iInvWeight " +
                "FROM Inventory WHERE bInvEnd = 0";
        try (Connection conn = getConnection(config);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            List<ErpProduct> list = new ArrayList<>();
            while (rs.next()) {
                ErpProduct p = new ErpProduct();
                p.setProductCode(rs.getString("cInvCode"));
                p.setProductName(rs.getString("cInvName"));
                p.setCategory(rs.getString("cInvCCode"));
                p.setSpec(rs.getString("cInvStd"));
                p.setUnit(rs.getString("cComUnitName"));
                p.setUnitWeight(rs.getBigDecimal("iInvWeight"));
                list.add(p);
            }
            log.info("用友U8同步商品 {} 条", list.size());
            return list;
        } catch (Exception e) {
            log.error("用友U8同步商品失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<ErpInventory> syncInventory(ErpConnectionConfig config) {
        String sql = "SELECT a.cInvCode, a.cWhCode, a.cBatch, a.iQuantity, " +
                "ISNULL(a.iNum, a.iQuantity) AS availQty " +
                "FROM CurrentStock a WHERE a.iQuantity > 0";
        try (Connection conn = getConnection(config);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            List<ErpInventory> list = new ArrayList<>();
            while (rs.next()) {
                ErpInventory inv = new ErpInventory();
                inv.setProductCode(rs.getString("cInvCode"));
                inv.setWarehouseCode(rs.getString("cWhCode"));
                inv.setBatchNo(rs.getString("cBatch"));
                inv.setQuantity(rs.getBigDecimal("iQuantity"));
                inv.setAvailableQty(rs.getBigDecimal("availQty"));
                list.add(inv);
            }
            log.info("用友U8同步库存 {} 条", list.size());
            return list;
        } catch (Exception e) {
            log.error("用友U8同步库存失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<ErpSalesOrder> syncSalesOrders(ErpConnectionConfig config,
                                                LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT a.cDLCode, a.dDate, b.cInvCode, b.iQuantity, " +
                "ISNULL(b.iUnitPrice, 0) AS price, a.cCusCode " +
                "FROM DispatchList a JOIN DispatchLists b ON a.DLID = b.DLID " +
                "WHERE a.cVouchType = '32' AND a.dDate BETWEEN ? AND ?";
        try (Connection conn = getConnection(config);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            List<ErpSalesOrder> list = new ArrayList<>();
            while (rs.next()) {
                ErpSalesOrder order = new ErpSalesOrder();
                order.setOrderNo(rs.getString("cDLCode"));
                order.setOrderDate(rs.getDate("dDate").toLocalDate());
                order.setProductCode(rs.getString("cInvCode"));
                order.setQuantity(rs.getBigDecimal("iQuantity"));
                order.setPrice(rs.getBigDecimal("price"));
                order.setCustomerCode(rs.getString("cCusCode"));
                list.add(order);
            }
            log.info("用友U8同步销售单 {} 条 ({} ~ {})", list.size(), startDate, endDate);
            return list;
        } catch (Exception e) {
            log.error("用友U8同步销售单失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<ErpPurchaseOrder> syncPurchaseOrders(ErpConnectionConfig config,
                                                      LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT a.cCode, a.dDate, b.cInvCode, b.iQuantity, " +
                "CASE WHEN b.iQuantity > 0 THEN b.iOriCost / b.iQuantity ELSE 0 END AS price, " +
                "a.cVenCode " +
                "FROM RdRecord01 a JOIN rdrecords01 b ON a.ID = b.ID " +
                "WHERE a.cBusType LIKE '%采购%' AND a.dDate BETWEEN ? AND ?";
        try (Connection conn = getConnection(config);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            List<ErpPurchaseOrder> list = new ArrayList<>();
            while (rs.next()) {
                ErpPurchaseOrder order = new ErpPurchaseOrder();
                order.setOrderNo(rs.getString("cCode"));
                order.setOrderDate(rs.getDate("dDate").toLocalDate());
                order.setProductCode(rs.getString("cInvCode"));
                order.setQuantity(rs.getBigDecimal("iQuantity"));
                order.setPrice(rs.getBigDecimal("price"));
                order.setSupplierCode(rs.getString("cVenCode"));
                list.add(order);
            }
            log.info("用友U8同步采购单 {} 条 ({} ~ {})", list.size(), startDate, endDate);
            return list;
        } catch (Exception e) {
            log.error("用友U8同步采购单失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private Connection getConnection(ErpConnectionConfig config) throws SQLException {
        String url = config.getDbUrl();
        if (url == null || url.isEmpty()) {
            String host = config.getExtra() != null ? config.getExtra().get("host") : "localhost";
            String port = config.getExtra() != null ? config.getExtra().getOrDefault("port", "1433") : "1433";
            String db = config.getExtra() != null ? config.getExtra().getOrDefault("database", "") : "";
            url = String.format("jdbc:sqlserver://%s:%s;databaseName=%s;encrypt=false", host, port, db);
        }
        return DriverManager.getConnection(url, config.getDbUsername(), config.getDbPassword());
    }
}
