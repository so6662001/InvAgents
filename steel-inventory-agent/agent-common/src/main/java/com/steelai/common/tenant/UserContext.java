package com.steelai.common.tenant;

/**
 * 当前用户上下文，用于数据级权限过滤
 */
public class UserContext {

    private static final ThreadLocal<String> ROLE_CODE = new ThreadLocal<>();
    private static final ThreadLocal<String> WAREHOUSE_CODES = new ThreadLocal<>();
    private static final ThreadLocal<String> SUPPLIER_IDS = new ThreadLocal<>();

    public static void setRoleCode(String code) { ROLE_CODE.set(code); }
    public static String getRoleCode() { return ROLE_CODE.get(); }

    public static void setWarehouseCodes(String codes) { WAREHOUSE_CODES.set(codes); }
    public static String getWarehouseCodes() { return WAREHOUSE_CODES.get(); }

    public static void setSupplierIds(String ids) { SUPPLIER_IDS.set(ids); }
    public static String getSupplierIds() { return SUPPLIER_IDS.get(); }

    public static boolean isSalesRole() {
        String role = getRoleCode();
        return "SALESMAN".equals(role) || "SALES_MGR".equals(role);
    }

    public static boolean isWarehouseRole() {
        return "WAREHOUSE_MGR".equals(getRoleCode());
    }

    public static void clear() {
        ROLE_CODE.remove();
        WAREHOUSE_CODES.remove();
        SUPPLIER_IDS.remove();
    }
}
