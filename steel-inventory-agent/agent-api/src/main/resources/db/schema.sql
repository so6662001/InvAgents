-- 钢贸库存智能体数据库建表脚本
-- 支持多租户模式

CREATE DATABASE IF NOT EXISTS steel_inventory DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE steel_inventory;

-- 1. 租户表
CREATE TABLE sys_tenant (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_name VARCHAR(200) NOT NULL COMMENT '企业名称',
    contact_person VARCHAR(50) COMMENT '联系人',
    phone VARCHAR(20) COMMENT '电话',
    erp_type VARCHAR(50) COMMENT 'ERP类型：yonyou/kingdee/sap/custom',
    erp_config TEXT COMMENT 'ERP连接配置JSON',
    status INT DEFAULT 1 COMMENT '状态 1启用 0禁用',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_status (status)
) COMMENT '租户企业表';

-- 2. 商品表
CREATE TABLE inv_product (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    product_code VARCHAR(50) NOT NULL COMMENT '商品编码',
    product_name VARCHAR(200) NOT NULL COMMENT '商品名称',
    category VARCHAR(50) NOT NULL COMMENT '品类：螺纹钢/线材/热卷等',
    spec VARCHAR(100) COMMENT '规格',
    material VARCHAR(50) COMMENT '材质',
    producer VARCHAR(100) COMMENT '产地/钢厂',
    unit VARCHAR(10) DEFAULT '吨' COMMENT '单位',
    unit_weight DECIMAL(10,4) COMMENT '单件重量(吨)',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_code (tenant_id, product_code),
    INDEX idx_tenant_category (tenant_id, category)
) COMMENT '商品表';

-- 3. 库存明细表（核心大表，约10万行）
CREATE TABLE inv_stock (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    warehouse_code VARCHAR(50) COMMENT '仓库编码',
    location_code VARCHAR(50) COMMENT '库位编码',
    batch_no VARCHAR(50) COMMENT '批次号',
    inbound_date DATE NOT NULL COMMENT '入库日期',
    quantity DECIMAL(14,4) NOT NULL DEFAULT 0 COMMENT '库存数量',
    available_qty DECIMAL(14,4) NOT NULL DEFAULT 0 COMMENT '可用数量',
    cost_price DECIMAL(12,2) COMMENT '入库单价',
    stock_age INT DEFAULT 0 COMMENT '库龄(天)',
    status INT DEFAULT 0 COMMENT '状态 0正常 1积压 2滞销 3缺货',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_tenant_product (tenant_id, product_id),
    INDEX idx_tenant_status (tenant_id, status),
    INDEX idx_stock_age (tenant_id, stock_age),
    INDEX idx_warehouse_location (tenant_id, warehouse_code, location_code),
    INDEX idx_inbound_date (inbound_date)
) COMMENT '库存明细表';

-- 4. 安全库存配置表
CREATE TABLE inv_safety_stock (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    standard_qty DECIMAL(14,4) NOT NULL COMMENT '标准安全库存',
    coefficient DECIMAL(5,2) DEFAULT 1.00 COMMENT '采购员调整系数',
    actual_qty DECIMAL(14,4) NOT NULL COMMENT '实际安全库存',
    max_qty DECIMAL(14,4) COMMENT '最大库存量',
    reorder_point DECIMAL(14,4) COMMENT '再订货点',
    period_start DATE COMMENT '有效期起始',
    period_end DATE COMMENT '有效期结束',
    algorithm_version VARCHAR(20) DEFAULT 'v1.0' COMMENT '算法版本',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_product_period (tenant_id, product_id, period_start),
    INDEX idx_tenant_product (tenant_id, product_id)
) COMMENT '安全库存配置表';

-- 5. 仓库库位表
CREATE TABLE inv_warehouse_location (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    warehouse_code VARCHAR(50) NOT NULL COMMENT '仓库编码',
    location_code VARCHAR(50) NOT NULL COMMENT '库位编码',
    zone VARCHAR(10) COMMENT '区域 A/B/C',
    row_num INT COMMENT '排',
    col_num INT COMMENT '列',
    layer_num INT COMMENT '层',
    max_capacity DECIMAL(14,4) COMMENT '最大承载(吨)',
    used_capacity DECIMAL(14,4) DEFAULT 0 COMMENT '已用容量(吨)',
    distance_to_exit DECIMAL(8,2) COMMENT '距出货口距离(米)',
    enabled INT DEFAULT 1 COMMENT '是否可用',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_warehouse_loc (tenant_id, warehouse_code, location_code),
    INDEX idx_zone (tenant_id, zone)
) COMMENT '仓库库位表';

-- 6. 库位建议表
CREATE TABLE inv_location_suggestion (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    warehouse_code VARCHAR(50) COMMENT '仓库编码',
    suggested_location_code VARCHAR(50) COMMENT '建议库位',
    suggested_zone VARCHAR(10) COMMENT '建议区域',
    score DECIMAL(8,2) COMMENT '推荐评分',
    daily_shipment_qty DECIMAL(14,4) COMMENT '日均出货量',
    daily_order_count DECIMAL(8,2) COMMENT '日均提单数',
    reason VARCHAR(500) COMMENT '建议理由',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_product (tenant_id, product_id)
) COMMENT '库位建议表';

-- 7. 销售记录表
CREATE TABLE inv_sales_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    order_no VARCHAR(50) COMMENT '订单号',
    order_date DATE NOT NULL COMMENT '订单日期',
    quantity DECIMAL(14,4) NOT NULL COMMENT '销售数量',
    price DECIMAL(12,2) COMMENT '销售单价',
    customer_code VARCHAR(50) COMMENT '客户编码',
    pickup_qty DECIMAL(14,4) COMMENT '每单提货量',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_product_date (tenant_id, product_id, order_date),
    INDEX idx_order_date (tenant_id, order_date)
) COMMENT '销售记录表';

-- 8. 采购记录表
CREATE TABLE inv_purchase_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    order_no VARCHAR(50) COMMENT '订单号',
    order_date DATE NOT NULL COMMENT '订单日期',
    quantity DECIMAL(14,4) NOT NULL COMMENT '采购数量',
    price DECIMAL(12,2) COMMENT '采购单价',
    supplier_code VARCHAR(50) COMMENT '供应商编码',
    expected_arrival_date DATE COMMENT '预计到货日',
    actual_arrival_date DATE COMMENT '实际到货日',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_product_date (tenant_id, product_id, order_date),
    INDEX idx_order_date (tenant_id, order_date)
) COMMENT '采购记录表';

-- 9. 库存预警表
CREATE TABLE inv_alert (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    alert_type VARCHAR(30) NOT NULL COMMENT '类型：BACKLOG/SLOW_MOVING/SHORTAGE',
    alert_level VARCHAR(20) NOT NULL COMMENT '等级：INFO/WARN/CRITICAL',
    current_qty DECIMAL(14,4) COMMENT '当前库存',
    safety_qty DECIMAL(14,4) COMMENT '安全库存',
    deviation_rate DECIMAL(8,4) COMMENT '偏差率',
    message VARCHAR(500) COMMENT '预警内容',
    suggestion VARCHAR(500) COMMENT '建议操作',
    handled INT DEFAULT 0 COMMENT '是否已处理',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_type (tenant_id, alert_type),
    INDEX idx_tenant_handled (tenant_id, handled),
    INDEX idx_create_time (create_time)
) COMMENT '库存预警表';

-- 10. 月度统计快照表（量价联合分析基础）
CREATE TABLE inv_monthly_stats (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    stat_year INT NOT NULL COMMENT '统计年份',
    stat_month INT NOT NULL COMMENT '统计月份 1-12',
    sales_qty DECIMAL(14,4) DEFAULT 0 COMMENT '月销售总量',
    sales_amount DECIMAL(16,2) DEFAULT 0 COMMENT '月销售总额',
    purchase_qty DECIMAL(14,4) DEFAULT 0 COMMENT '月采购总量',
    avg_price DECIMAL(12,2) COMMENT '月均价(元/吨)',
    month_start_price DECIMAL(12,2) COMMENT '月初价格',
    month_end_price DECIMAL(12,2) COMMENT '月末价格',
    price_momentum DECIMAL(8,4) COMMENT '价格动量(%)：(本月均价-上月均价)/上月均价×100',
    price_acceleration DECIMAL(8,4) COMMENT '价格加速度(%)：本月动量-上月动量',
    price_scenario VARCHAR(5) COMMENT '价格情境编码 P1-P5',
    demand_restore_factor DECIMAL(5,2) DEFAULT 1.00 COMMENT '需求还原系数',
    restored_sales_qty DECIMAL(14,4) COMMENT '还原后销量 = sales_qty × restore_factor',
    order_count INT DEFAULT 0 COMMENT '月订单数',
    avg_pickup_qty DECIMAL(14,4) COMMENT '平均每单提货量',
    active_days INT DEFAULT 0 COMMENT '有销售的天数',
    avg_lead_time DECIMAL(8,2) COMMENT '本月平均采购提前期(天)',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_product_ym (tenant_id, product_id, stat_year, stat_month),
    INDEX idx_tenant_ym (tenant_id, stat_year, stat_month),
    INDEX idx_product_ym (tenant_id, product_id, stat_year)
) COMMENT '月度统计快照表 - 保留至少3年数据用于量价联合分析';

-- 11. 系统配置表
CREATE TABLE sys_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    config_key VARCHAR(100) NOT NULL COMMENT '配置键',
    config_value TEXT COMMENT '配置值',
    description VARCHAR(200) COMMENT '说明',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_key (config_key)
) COMMENT '系统配置表';
