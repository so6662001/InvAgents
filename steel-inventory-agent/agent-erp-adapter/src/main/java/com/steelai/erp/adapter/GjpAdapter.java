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
 * 管家婆ERP适配器 — 通过数据库直连（SQL Server或MySQL）
 */
@Slf4j
@Component
public class GjpAdapter implements ErpAdapter {

    @Override
    public String getType() {
        return "gjp";
    }

    @Override
    public boolean testConnection(ErpConnectionConfig config) {
        try (Connection conn = getConnection(config)) {
            return conn.isValid(5);
        } catch (Exception e) {
            log.error("管家婆连接测试失败: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public List<ErpProduct> syncProducts(ErpConnectionConfig config) {
        String sql = "SELECT ProductId, FullName, Standard, Unit FROM t_Product WHERE IsStop = 0";
        try (Connection conn = getConnection(config);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            List<ErpProduct> list = new ArrayList<>();
            while (rs.next()) {
                ErpProduct p = new ErpProduct();
                p.setProductCode(rs.getString("ProductId"));
                p.setProductName(rs.getString("FullName"));
                p.setSpec(rs.getString("Standard"));
                p.setUnit(rs.getString("Unit"));
                list.add(p);
            }
            log.info("管家婆同步商品 {} 条", list.size());
            return list;
        } catch (Exception e) {
            log.error("管家婆同步商品失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<ErpInventory> syncInventory(ErpConnectionConfig config) {
        String sql = "SELECT ProductId, StorageId, Qty, Price FROM t_Storage_Product WHERE Qty > 0";
        try (Connection conn = getConnection(config);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            List<ErpInventory> list = new ArrayList<>();
            while (rs.next()) {
                ErpInventory inv = new ErpInventory();
                inv.setProductCode(rs.getString("ProductId"));
                inv.setWarehouseCode(rs.getString("StorageId"));
                inv.setQuantity(rs.getBigDecimal("Qty"));
                inv.setAvailableQty(rs.getBigDecimal("Qty"));
                inv.setCostPrice(rs.getBigDecimal("Price"));
                list.add(inv);
            }
            log.info("管家婆同步库存 {} 条", list.size());
            return list;
        } catch (Exception e) {
            log.error("管家婆同步库存失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<ErpSalesOrder> syncSalesOrders(ErpConnectionConfig config,
                                                LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT a.BillId, a.BillDate, b.ProductId, b.Qty, " +
                "ISNULL(b.Price, 0) AS price, a.ClientId " +
                "FROM t_Bill a JOIN t_BillDetail b ON a.BillId = b.BillId " +
                "WHERE a.BillType = 2 AND a.IsVerify = 1 AND a.BillDate BETWEEN ? AND ?";
        try (Connection conn = getConnection(config);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            List<ErpSalesOrder> list = new ArrayList<>();
            while (rs.next()) {
                ErpSalesOrder order = new ErpSalesOrder();
                order.setOrderNo(rs.getString("BillId"));
                order.setOrderDate(rs.getDate("BillDate").toLocalDate());
                order.setProductCode(rs.getString("ProductId"));
                order.setQuantity(rs.getBigDecimal("Qty"));
                order.setPrice(rs.getBigDecimal("price"));
                order.setCustomerCode(rs.getString("ClientId"));
                list.add(order);
            }
            log.info("管家婆同步销售单 {} 条", list.size());
            return list;
        } catch (Exception e) {
            log.error("管家婆同步销售单失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<ErpPurchaseOrder> syncPurchaseOrders(ErpConnectionConfig config,
                                                      LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT a.BillId, a.BillDate, b.ProductId, b.Qty, " +
                "ISNULL(b.Price, 0) AS price, a.ClientId AS supplierId " +
                "FROM t_Bill a JOIN t_BillDetail b ON a.BillId = b.BillId " +
                "WHERE a.BillType = 1 AND a.IsVerify = 1 AND a.BillDate BETWEEN ? AND ?";
        try (Connection conn = getConnection(config);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(startDate));
            ps.setDate(2, Date.valueOf(endDate));
            ResultSet rs = ps.executeQuery();
            List<ErpPurchaseOrder> list = new ArrayList<>();
            while (rs.next()) {
                ErpPurchaseOrder order = new ErpPurchaseOrder();
                order.setOrderNo(rs.getString("BillId"));
                order.setOrderDate(rs.getDate("BillDate").toLocalDate());
                order.setProductCode(rs.getString("ProductId"));
                order.setQuantity(rs.getBigDecimal("Qty"));
                order.setPrice(rs.getBigDecimal("price"));
                order.setSupplierCode(rs.getString("supplierId"));
                list.add(order);
            }
            log.info("管家婆同步采购单 {} 条", list.size());
            return list;
        } catch (Exception e) {
            log.error("管家婆同步采购单失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private Connection getConnection(ErpConnectionConfig config) throws SQLException {
        String url = config.getDbUrl();
        if (url == null || url.isEmpty()) {
            String host = config.getExtra() != null ? config.getExtra().get("host") : "localhost";
            String port = config.getExtra() != null ? config.getExtra().getOrDefault("port", "1433") : "1433";
            String db = config.getExtra() != null ? config.getExtra().getOrDefault("database", "") : "";
            String dbType = config.getExtra() != null ? config.getExtra().getOrDefault("dbType", "sqlserver") : "sqlserver";
            if ("mysql".equalsIgnoreCase(dbType)) {
                url = String.format("jdbc:mysql://%s:%s/%s?useSSL=false&serverTimezone=Asia/Shanghai", host, port, db);
            } else {
                url = String.format("jdbc:sqlserver://%s:%s;databaseName=%s;encrypt=false", host, port, db);
            }
        }
        return DriverManager.getConnection(url, config.getDbUsername(), config.getDbPassword());
    }
}
