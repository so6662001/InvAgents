package com.steelai.erp.adapter;

import com.steelai.erp.model.*;

import java.time.LocalDate;
import java.util.List;

/**
 * ERP适配器接口 - 统一不同ERP系统的数据交互协议
 * 每种ERP实现此接口即可接入
 */
public interface ErpAdapter {

    /**
     * 适配器类型标识
     */
    String getType();

    /**
     * 测试ERP连接
     */
    boolean testConnection(ErpConnectionConfig config);

    /**
     * 同步商品基础数据
     */
    List<ErpProduct> syncProducts(ErpConnectionConfig config);

    /**
     * 同步库存数据
     */
    List<ErpInventory> syncInventory(ErpConnectionConfig config);

    /**
     * 同步销售单据
     */
    List<ErpSalesOrder> syncSalesOrders(ErpConnectionConfig config,
                                         LocalDate startDate, LocalDate endDate);

    /**
     * 同步采购单据
     */
    List<ErpPurchaseOrder> syncPurchaseOrders(ErpConnectionConfig config,
                                               LocalDate startDate, LocalDate endDate);
}
