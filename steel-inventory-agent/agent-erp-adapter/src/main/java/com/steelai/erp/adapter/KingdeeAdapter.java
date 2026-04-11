package com.steelai.erp.adapter;

import com.steelai.erp.model.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 金蝶K3/KIS ERP适配器 — 通过SQL Server数据库直连
 */
@Slf4j
@Component
public class KingdeeAdapter implements ErpAdapter {

    @Override
    public String getType() {
        return "kingdee";
    }

    @Override
    public boolean testConnection(ErpConnectionConfig config) {
        try (Connection conn = getConnection(config)) {
            return conn.isValid(5);
        } catch (Exception e) {
            log.error("金蝶K3连接测试失败: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public List<ErpProduct> syncProducts(ErpConnectionConfig config) {
        String sql = "SELECT FNumber, FName, FModel, FUnitID FROM t_ICItem WHERE FDeleted = 0";
        try (Connection conn = getConnection(config);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            List<ErpProduct> list = new ArrayList<>();
            while (rs.next()) {
                ErpProduct p = new ErpProduct();
                p.setProductCode(rs.getString("FNumber"));
                p.setProductName(rs.getString("FName"));
                p.setSpec(rs.getString("FModel"));
                list.add(p);
            }
            log.info("金蝶K3同步商品 {} 条", list.size());
            return list;
        } catch (Exception e) {
            log.error("金蝶K3同步商品失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<ErpInventory> syncInventory(ErpConnectionConfig config) {
        String sql = "SELECT b.FNumber AS invCode, c.FNumber AS whCode, " +
                "a.FBatchNo, a.FQty, ISNULL(a.FBal, a.FQty) AS availQty " +
                "FROM ICInventory a " +
                "JOIN t_ICItem b ON a.FItemID = b.FItemID " +
                "JOIN t_Stock c ON a.FStockID = c.FItemID " +
                "WHERE a.FQty > 0";
        try (Connection conn = getConnection(config);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            List<ErpInventory> list = new ArrayList<>();
            while (rs.next()) {
                ErpInventory inv = new ErpInventory();
                inv.setProductCode(rs.getString("invCode"));
                inv.setWarehouseCode(rs.getString("whCode"));
                inv.setBatchNo(rs.getString("FBatchNo"));
                inv.setQuantity(rs.getBigDecimal("FQty"));
                inv.setAvailableQty(rs.getBigDecimal("availQty"));
                list.add(inv);
            }
            log.info("金蝶K3同步库存 {} 条", list.size());
            return list;
        } catch (Exception e) {
            log.error("金蝶K3同步库存失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<ErpSalesOrder> syncSalesOrders(ErpConnectionConfig config,
                                                LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT a.FBillNo, a.FDate, c.FNumber AS invCode, " +
                "b.FQty, ISNULL(b.FPrice, 0) AS price " +
                "FROM ICStockBill a " +
                "JOIN ICStockBillEntry b ON a.FInterID = b.FInterID " +
                "JOIN t_ICItem c ON b.FItemID = c.FItemID " +
                "WHERE a.FTranType = 21 AND a.FDate BETWEEN ? AND ?";
        try (Connection conn = getConnection(config);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            List<ErpSalesOrder> list = new ArrayList<>();
            while (rs.next()) {
                ErpSalesOrder order = new ErpSalesOrder();
                order.setOrderNo(rs.getString("FBillNo"));
                order.setOrderDate(rs.getDate("FDate").toLocalDate());
                order.setProductCode(rs.getString("invCode"));
                order.setQuantity(rs.getBigDecimal("FQty"));
                order.setPrice(rs.getBigDecimal("price"));
                list.add(order);
            }
            log.info("金蝶K3同步销售单 {} 条", list.size());
            return list;
        } catch (Exception e) {
            log.error("金蝶K3同步销售单失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<ErpPurchaseOrder> syncPurchaseOrders(ErpConnectionConfig config,
                                                      LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT a.FBillNo, a.FDate, c.FNumber AS invCode, " +
                "b.FQty, ISNULL(b.FPrice, 0) AS price " +
                "FROM ICStockBill a " +
                "JOIN ICStockBillEntry b ON a.FInterID = b.FInterID " +
                "JOIN t_ICItem c ON b.FItemID = c.FItemID " +
                "WHERE a.FTranType = 1 AND a.FDate BETWEEN ? AND ?";
        try (Connection conn = getConnection(config);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            List<ErpPurchaseOrder> list = new ArrayList<>();
            while (rs.next()) {
                ErpPurchaseOrder order = new ErpPurchaseOrder();
                order.setOrderNo(rs.getString("FBillNo"));
                order.setOrderDate(rs.getDate("FDate").toLocalDate());
                order.setProductCode(rs.getString("invCode"));
                order.setQuantity(rs.getBigDecimal("FQty"));
                order.setPrice(rs.getBigDecimal("price"));
                list.add(order);
            }
            log.info("金蝶K3同步采购单 {} 条", list.size());
            return list;
        } catch (Exception e) {
            log.error("金蝶K3同步采购单失败: {}", e.getMessage());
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
