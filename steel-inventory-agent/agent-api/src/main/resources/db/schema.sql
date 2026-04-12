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
    plan_type VARCHAR(20) DEFAULT 'FREE_TRIAL' COMMENT '版本',
    plan_start DATE COMMENT '版本生效起',
    plan_end DATE COMMENT '版本到期日',
    max_users INT DEFAULT 3 COMMENT '最大用户数',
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

-- 12. 运输路线配置表
CREATE TABLE inv_shipping_route (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    producer VARCHAR(100) NOT NULL COMMENT '钢厂',
    category VARCHAR(50) COMMENT '品类(空=该钢厂所有品类通用)',
    warehouse_code VARCHAR(50) COMMENT '目的仓库',
    transport_mode VARCHAR(20) NOT NULL COMMENT '运输方式 RAIL/TRUCK/SHIP',
    full_load_weight DECIMAL(10,2) NOT NULL COMMENT '满载量(吨)',
    min_load_weight DECIMAL(10,2) DEFAULT 0 COMMENT '最小起运量(吨)',
    est_transit_days INT DEFAULT 3 COMMENT '预计运输天数',
    freight_per_ton DECIMAL(8,2) COMMENT '参考运费(元/吨)',
    fixed_freight DECIMAL(10,2) COMMENT '固定运费(元/车或船)',
    priority INT DEFAULT 1 COMMENT '优先级(同路线多种方式时)',
    enabled INT DEFAULT 1,
    remark VARCHAR(200),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_producer (tenant_id, producer),
    INDEX idx_tenant_mode (tenant_id, transport_mode)
) COMMENT '运输路线配置表';

-- 13. 市场报价表
CREATE TABLE inv_market_price (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT DEFAULT 0 COMMENT '租户ID(0=公共数据)',
    price_date DATE NOT NULL COMMENT '报价日期',
    category VARCHAR(50) NOT NULL COMMENT '品类',
    spec VARCHAR(100) COMMENT '主流规格',
    material VARCHAR(50) COMMENT '材质',
    region VARCHAR(50) COMMENT '地区',
    price DECIMAL(12,2) NOT NULL COMMENT '当日报价(元/吨)',
    price_change DECIMAL(8,2) COMMENT '较前日涨跌(元/吨)',
    data_source VARCHAR(50) DEFAULT 'manual' COMMENT '数据源 mysteel/lange/manual',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_date_category (price_date, category),
    INDEX idx_tenant_date (tenant_id, price_date)
) COMMENT '市场报价表';

-- 14. 请购单主表
CREATE TABLE inv_purchase_requisition (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    req_no VARCHAR(30) NOT NULL COMMENT '请购单号',
    req_date DATE NOT NULL COMMENT '请购日期',
    base_mode VARCHAR(20) DEFAULT 'SAFETY_STOCK' COMMENT '基准模式 SAFETY_STOCK/CONSUMPTION',
    replenish_mode VARCHAR(20) COMMENT '补货模式 COEFFICIENT/TOTAL_WEIGHT/TOTAL_BUDGET',
    coefficient DECIMAL(5,2) COMMENT '补货系数',
    target_weight DECIMAL(14,4) COMMENT '目标总吨位',
    target_amount DECIMAL(16,2) COMMENT '目标预算(元)',
    alloc_strategy VARCHAR(20) DEFAULT 'GAP_PRIORITY' COMMENT '分摊策略',
    total_items INT DEFAULT 0,
    total_pieces INT DEFAULT 0,
    total_weight DECIMAL(14,4) DEFAULT 0,
    total_amount DECIMAL(16,2) DEFAULT 0,
    total_freight DECIMAL(12,2) DEFAULT 0 COMMENT '预估总运费',
    transport_batches INT DEFAULT 0 COMMENT '运输批次数',
    status VARCHAR(20) DEFAULT 'DRAFT' COMMENT 'DRAFT/PENDING/APPROVED/REJECTED/ORDERED',
    creator VARCHAR(50),
    auditor VARCHAR(50),
    audit_time DATETIME,
    remark VARCHAR(500),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_reqno (tenant_id, req_no),
    INDEX idx_tenant_status (tenant_id, status),
    INDEX idx_req_date (tenant_id, req_date)
) COMMENT '请购单主表';

-- 15. 请购单明细表
CREATE TABLE inv_purchase_requisition_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    req_id BIGINT NOT NULL COMMENT '请购单ID',
    product_id BIGINT NOT NULL,
    producer VARCHAR(100) COMMENT '采购钢厂',
    current_stock DECIMAL(14,4) COMMENT '下单时当前库存',
    safety_stock DECIMAL(14,4) COMMENT '下单时安全库存',
    reorder_point DECIMAL(14,4) COMMENT '下单时再订货点',
    in_transit_qty DECIMAL(14,4) DEFAULT 0 COMMENT '在途量',
    gap_qty DECIMAL(14,4) COMMENT '缺口量',
    urgency_level VARCHAR(10) COMMENT '紧迫度 A/B/C/D',
    pieces INT DEFAULT 0 COMMENT '补货件数',
    quantity DECIMAL(14,4) DEFAULT 0 COMMENT '补货数量(支/张)',
    weight DECIMAL(14,4) DEFAULT 0 COMMENT '补货重量(吨)',
    est_price DECIMAL(12,2) COMMENT '预估单价',
    est_amount DECIMAL(16,2) COMMENT '预估金额',
    transport_mode VARCHAR(20) COMMENT '运输方式 RAIL/TRUCK/SHIP',
    transport_batch VARCHAR(50) COMMENT '运输批次号',
    est_transit_days INT COMMENT '预计运输天数',
    est_freight DECIMAL(10,2) COMMENT '预估运费',
    locked INT DEFAULT 0 COMMENT '是否锁定(用户确认不参与重分配)',
    remark VARCHAR(200),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_req_id (req_id),
    INDEX idx_tenant_product (tenant_id, product_id)
) COMMENT '请购单明细表';

-- 16. 区域真实成交价表（每日计算缓存）
CREATE TABLE inv_regional_price (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    price_date DATE NOT NULL COMMENT '成交日期',
    product_id BIGINT COMMENT '商品ID(可空=品类级汇总)',
    category VARCHAR(50) NOT NULL COMMENT '品类',
    spec VARCHAR(100) COMMENT '规格',
    material VARCHAR(50) COMMENT '材质',
    region VARCHAR(50) COMMENT '区域',
    avg_price DECIMAL(12,2) NOT NULL COMMENT '加权均价(元/吨)',
    total_qty DECIMAL(14,4) COMMENT '成交总量(吨)',
    order_count INT COMMENT '成交单数',
    price_change_1d DECIMAL(8,2) COMMENT '较昨日涨跌(元)',
    price_change_7d DECIMAL(8,2) COMMENT '较7日前涨跌(元)',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_date (tenant_id, price_date),
    INDEX idx_tenant_cat_date (tenant_id, category, price_date)
) COMMENT '区域真实成交价(日级缓存)';

-- 17. 库存健康度评分快照表
CREATE TABLE inv_health_score (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    score_date DATE NOT NULL,
    total_score DECIMAL(5,1) NOT NULL COMMENT '总分(0-100)',
    score_level VARCHAR(10) COMMENT '等级 HEALTHY/NORMAL/DANGER',
    age_score DECIMAL(5,1) COMMENT '库龄得分(满30)',
    price_risk_score DECIMAL(5,1) COMMENT '跌价风险得分(满20)',
    turnover_score DECIMAL(5,1) COMMENT '周转速度得分(满20)',
    slow_moving_score DECIMAL(5,1) COMMENT '滞销占比得分(满10)',
    profit_loss_score DECIMAL(5,1) COMMENT '盈亏结构得分(满10)',
    warehouse_score DECIMAL(5,1) COMMENT '仓库集中度得分(满10)',
    risk_items VARCHAR(500) COMMENT '风险项列表(JSON)',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_date (tenant_id, score_date)
) COMMENT '库存健康度评分快照';

-- 18. 库存贬值风险快照表
CREATE TABLE inv_depreciation_snapshot (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    snapshot_date DATE NOT NULL,
    total_stock_qty DECIMAL(14,4) COMMENT '总库存量(吨)',
    total_cost_amount DECIMAL(16,2) COMMENT '总库存成本(元)',
    total_depreciation DECIMAL(16,2) COMMENT '总贬值金额(元,负数)',
    depreciation_rate DECIMAL(8,4) COMMENT '贬值率(%)',
    risk_level VARCHAR(10) COMMENT '风险等级 LIGHT/MODERATE/CRITICAL',
    loss_spec_count INT COMMENT '亏损规格数',
    profit_spec_count INT COMMENT '盈利规格数',
    consecutive_drop_days INT DEFAULT 0 COMMENT '连续下跌天数',
    detail_json TEXT COMMENT '明细JSON',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_date (tenant_id, snapshot_date)
) COMMENT '库存贬值风险快照';

-- 19. ERP数据同步日志表
CREATE TABLE inv_sync_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    sync_type VARCHAR(20) NOT NULL COMMENT 'FULL/INCREMENTAL',
    data_type VARCHAR(20) NOT NULL COMMENT 'PRODUCT/STOCK/SALES/PURCHASE',
    erp_type VARCHAR(20) COMMENT 'yonyou/kingdee/gjp/custom/generic_rest',
    total_count INT DEFAULT 0 COMMENT '总记录数',
    success_count INT DEFAULT 0 COMMENT '成功数',
    fail_count INT DEFAULT 0 COMMENT '失败数',
    skip_count INT DEFAULT 0 COMMENT '跳过数',
    error_detail TEXT COMMENT '错误详情',
    start_time DATETIME,
    end_time DATETIME,
    status VARCHAR(10) DEFAULT 'RUNNING' COMMENT 'RUNNING/SUCCESS/FAIL',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_time (tenant_id, create_time),
    INDEX idx_status (tenant_id, status)
) COMMENT 'ERP数据同步日志';

-- 20. 供应商档案表
CREATE TABLE inv_supplier (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    supplier_code VARCHAR(50) NOT NULL,
    supplier_name VARCHAR(200) NOT NULL,
    region VARCHAR(50) COMMENT '所属区域',
    address VARCHAR(300),
    contact_person VARCHAR(50),
    phone VARCHAR(20),
    supplier_type VARCHAR(20) DEFAULT 'TRADER' COMMENT 'MILL/TRADER',
    default_settlement VARCHAR(30) COMMENT '默认结算方式',
    credit_limit DECIMAL(16,2) DEFAULT 0,
    credit_balance DECIMAL(16,2) DEFAULT 0 COMMENT '余款(正=我方多付)',
    enabled INT DEFAULT 1,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_code (tenant_id, supplier_code),
    INDEX idx_tenant_region (tenant_id, region)
) COMMENT '供应商档案';

-- 21. 供应商库存表
CREATE TABLE inv_supplier_inventory (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    supplier_id BIGINT NOT NULL,
    product_id BIGINT,
    category VARCHAR(50),
    spec VARCHAR(100),
    material VARCHAR(50),
    wall_thickness DECIMAL(8,3),
    tolerance DECIMAL(8,3),
    producer VARCHAR(100),
    available_qty DECIMAL(14,4) DEFAULT 0,
    available_pieces INT DEFAULT 0,
    weight_per_piece DECIMAL(10,4),
    piece_length DECIMAL(8,2),
    piece_volume DECIMAL(8,4),
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_tenant_supplier (tenant_id, supplier_id),
    INDEX idx_spec (tenant_id, category, spec)
) COMMENT '供应商库存';

-- 22. 供应商报价表
CREATE TABLE inv_supplier_price (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    supplier_id BIGINT NOT NULL,
    product_id BIGINT,
    category VARCHAR(50),
    spec VARCHAR(100),
    material VARCHAR(50),
    wall_thickness DECIMAL(8,3),
    tolerance DECIMAL(8,3),
    base_price DECIMAL(12,2) COMMENT '现款价',
    acceptance_price DECIMAL(12,2) COMMENT '承兑价',
    credit_price DECIMAL(12,2) COMMENT '赊销价',
    processing_fee DECIMAL(12,2) DEFAULT 0 COMMENT '加工费(元/吨)',
    price_date DATE,
    valid_until DATE,
    remark VARCHAR(200),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_supplier (tenant_id, supplier_id),
    INDEX idx_spec (tenant_id, category, spec)
) COMMENT '供应商报价';

-- 23. 结算方式配置表
CREATE TABLE inv_settlement_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    settlement_type VARCHAR(30) NOT NULL,
    settlement_name VARCHAR(50) NOT NULL,
    cost_rate DECIMAL(6,4) DEFAULT 0 COMMENT '年化资金成本率(%)',
    term_days INT DEFAULT 0 COMMENT '账期天数',
    enabled INT DEFAULT 1,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_type (tenant_id, settlement_type)
) COMMENT '结算方式配置';

-- 24. 返利政策表
CREATE TABLE inv_rebate_policy (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    supplier_id BIGINT NOT NULL,
    category VARCHAR(50),
    min_qty DECIMAL(14,4) DEFAULT 0,
    max_qty DECIMAL(14,4) DEFAULT 999999,
    rebate_per_ton DECIMAL(8,2) DEFAULT 0,
    rebate_type VARCHAR(20) DEFAULT 'MONTHLY' COMMENT 'PER_ORDER/MONTHLY/QUARTERLY',
    valid_start DATE,
    valid_end DATE,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_supplier (tenant_id, supplier_id)
) COMMENT '返利政策';

-- 25. 车辆配置表
CREATE TABLE inv_vehicle_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    vehicle_type VARCHAR(30) NOT NULL,
    vehicle_name VARCHAR(50),
    max_weight DECIMAL(10,2) NOT NULL,
    max_length DECIMAL(8,2),
    max_width DECIMAL(8,2),
    max_height DECIMAL(8,2),
    max_volume DECIMAL(10,2),
    max_suppliers INT DEFAULT 3 COMMENT '最大经停供应商数',
    freight_base DECIMAL(8,2) DEFAULT 0,
    freight_per_km DECIMAL(6,2) DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant (tenant_id)
) COMMENT '车辆配置';

-- 26. 装车计划表
CREATE TABLE inv_loading_plan (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    plan_no VARCHAR(30),
    req_id BIGINT,
    vehicle_type VARCHAR(30),
    region VARCHAR(50),
    supplier_count INT DEFAULT 0,
    supplier_route TEXT COMMENT '供应商路线JSON',
    total_weight DECIMAL(14,4) DEFAULT 0,
    total_volume DECIMAL(10,4) DEFAULT 0,
    total_length_used DECIMAL(8,2) DEFAULT 0,
    total_cost DECIMAL(16,2) DEFAULT 0,
    freight DECIMAL(10,2) DEFAULT 0,
    status VARCHAR(20) DEFAULT 'DRAFT',
    efficiency_score DECIMAL(5,2),
    feedback VARCHAR(20) COMMENT 'GOOD/NORMAL/BAD',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant (tenant_id),
    INDEX idx_region (tenant_id, region)
) COMMENT '装车计划';

-- 27. 装车计划明细表
CREATE TABLE inv_loading_plan_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL,
    supplier_id BIGINT,
    product_id BIGINT,
    pieces INT DEFAULT 0,
    weight DECIMAL(14,4) DEFAULT 0,
    volume DECIMAL(10,4) DEFAULT 0,
    length_used DECIMAL(8,2) DEFAULT 0,
    unit_price DECIMAL(12,2),
    settlement_type VARCHAR(30),
    comprehensive_price DECIMAL(12,2),
    processing_fee DECIMAL(12,2) DEFAULT 0,
    rebate DECIMAL(8,2) DEFAULT 0,
    freight_share DECIMAL(10,2) DEFAULT 0,
    total_cost DECIMAL(16,2) DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_plan (plan_id)
) COMMENT '装车计划明细';

-- 28. 装车历史学习表
CREATE TABLE inv_loading_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    region VARCHAR(50),
    supplier_combo VARCHAR(200),
    supplier_count INT,
    vehicle_type VARCHAR(30),
    weight_utilization DECIMAL(5,2),
    volume_utilization DECIMAL(5,2),
    time_efficiency DECIMAL(5,2),
    cost_efficiency DECIMAL(5,2),
    overall_score DECIMAL(5,2),
    occurrence_count INT DEFAULT 1,
    last_used DATE,
    feedback VARCHAR(20),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_region (tenant_id, region),
    INDEX idx_combo (tenant_id, supplier_combo)
) COMMENT '装车历史学习';

-- 29. 价格矩阵模板表
CREATE TABLE inv_price_matrix_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    template_name VARCHAR(100),
    category VARCHAR(50),
    row_dimension VARCHAR(20) DEFAULT 'SPEC',
    sub_dimension VARCHAR(20) DEFAULT 'WALL_THICKNESS',
    supplier_ids VARCHAR(500),
    creator VARCHAR(50),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant (tenant_id)
) COMMENT '价格矩阵模板';

-- 30. 价格矩阵行规则表
CREATE TABLE inv_price_matrix_row (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    template_id BIGINT NOT NULL,
    row_order INT DEFAULT 0,
    spec_pattern VARCHAR(100),
    sub_label VARCHAR(50),
    sub_min DECIMAL(8,3),
    sub_max DECIMAL(8,3),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_template (template_id)
) COMMENT '价格矩阵行规则';

-- 31. 用户表
CREATE TABLE sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 0 COMMENT '租户ID(0=平台用户)',
    username VARCHAR(50) NOT NULL,
    password VARCHAR(200) NOT NULL,
    real_name VARCHAR(50),
    phone VARCHAR(20),
    role_code VARCHAR(30) NOT NULL,
    warehouse_codes VARCHAR(200) COMMENT '可管理仓库(逗号分隔,空=全部)',
    supplier_ids VARCHAR(200) COMMENT '可管理供应商(逗号分隔,空=全部)',
    wx_openid VARCHAR(64) COMMENT '微信OpenID',
    wx_unionid VARCHAR(64) COMMENT '微信UnionID',
    wx_nickname VARCHAR(100) COMMENT '微信昵称',
    wx_avatar VARCHAR(300) COMMENT '微信头像URL',
    status INT DEFAULT 1,
    last_login_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_username (username),
    INDEX idx_tenant_role (tenant_id, role_code)
) COMMENT '系统用户';

-- 32. 角色表
CREATE TABLE sys_role (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    role_code VARCHAR(30) NOT NULL,
    role_name VARCHAR(50) NOT NULL,
    role_level VARCHAR(20) DEFAULT 'TENANT' COMMENT 'PLATFORM/TENANT',
    description VARCHAR(200),
    permissions TEXT COMMENT '权限编码列表(逗号分隔)',
    is_system INT DEFAULT 1 COMMENT '系统内置不可删',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_code (role_code)
) COMMENT '角色';

-- 预置角色数据
INSERT INTO sys_role (role_code, role_name, role_level, description, permissions, is_system) VALUES
('SUPER_ADMIN', '超级管理员', 'PLATFORM', '平台最高权限', '*', 1),
('OPERATOR', '运营人员', 'PLATFORM', '查看行为分析和客户管理', 'analytics:view,tenant:view,risk:view,market:view', 1),
('TENANT_ADMIN', '企业管理员', 'TENANT', '本企业最高权限', 'risk:*,inventory:*,safety:*,replenish:*,requisition:*,market:*,alert:*,quickprice:*,procurement:*,supplier:*,vehicle:*,loading:*,matrix:*,learning:*,product:*,warehouse:*,route:*,sync:*', 1),
('PURCHASE_MGR', '采购经理', 'TENANT', '管理采购团队', 'inventory:*,safety:*,replenish:*,requisition:*,market:*,alert:view,alert:handle,quickprice:*,procurement:*,supplier:*,vehicle:*,loading:*,matrix:*,learning:view,product:*,route:*', 1),
('PURCHASER', '采购员', 'TENANT', '日常采购操作', 'inventory:view,safety:view,safety:edit,replenish:view,replenish:calc,replenish:create,requisition:view,requisition:submit,market:*,alert:view,quickprice:*,procurement:view,procurement:plan,supplier:view,supplier:price_view,supplier:price_edit,supplier:inv_view,supplier:inv_edit,loading:view,loading:confirm,matrix:view,matrix:edit,learning:view', 1),
('SALES_MGR', '销售经理', 'TENANT', '管理销售团队', 'risk:view,inventory:view,inventory:shortage,alert:view,market:view,quickprice:*,supplier:inv_view,matrix:view', 1),
('SALESMAN', '销售员', 'TENANT', '查库存查价格', 'inventory:view,quickprice:*,alert:view,market:view', 1),
('WAREHOUSE_MGR', '仓库主管', 'TENANT', '管库存库位', 'inventory:view,inventory:backlog,inventory:slow,inventory:shortage,alert:view,alert:handle,warehouse:*,vehicle:view,vehicle:edit,loading:*,product:view', 1),
('FINANCE', '财务', 'TENANT', '查看经营报表', 'risk:view,inventory:view,alert:view,requisition:view,market:view,supplier:rebate_view', 1);

-- 预置超管账号 (密码: admin123)
INSERT INTO sys_user (tenant_id, username, password, real_name, role_code, status) VALUES
(0, 'admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', '超级管理员', 'SUPER_ADMIN', 1);

-- 33. 页面访问日志表
CREATE TABLE analytics_page_view (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT,
    user_id VARCHAR(50),
    page_path VARCHAR(100),
    page_name VARCHAR(50),
    enter_time DATETIME,
    leave_time DATETIME,
    duration INT DEFAULT 0 COMMENT '停留秒数',
    from_path VARCHAR(100),
    device_type VARCHAR(10),
    create_date DATE,
    INDEX idx_tenant_date (tenant_id, create_date),
    INDEX idx_page_date (page_path, create_date)
) COMMENT '页面访问日志';

-- 34. 操作事件日志表
CREATE TABLE analytics_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT,
    user_id VARCHAR(50),
    page_path VARCHAR(100),
    event_type VARCHAR(20),
    event_name VARCHAR(50),
    event_target VARCHAR(50),
    event_params TEXT,
    event_time DATETIME,
    create_date DATE,
    INDEX idx_tenant_date (tenant_id, create_date),
    INDEX idx_event_date (event_name, create_date)
) COMMENT '操作事件日志';

-- 35. 页面日统计表
CREATE TABLE analytics_page_daily (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT,
    stat_date DATE,
    page_path VARCHAR(100),
    page_name VARCHAR(50),
    pv INT DEFAULT 0,
    uv INT DEFAULT 0,
    avg_duration INT DEFAULT 0,
    max_duration INT DEFAULT 0,
    bounce_count INT DEFAULT 0,
    pc_count INT DEFAULT 0,
    h5_count INT DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_date_page (tenant_id, stat_date, page_path)
) COMMENT '页面日统计';

-- 36. 功能使用日统计表
CREATE TABLE analytics_feature_daily (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT,
    stat_date DATE,
    event_name VARCHAR(50),
    page_path VARCHAR(100),
    trigger_count INT DEFAULT 0,
    user_count INT DEFAULT 0,
    total_value DECIMAL(16,2) DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_date_event (tenant_id, stat_date, event_name)
) COMMENT '功能使用日统计';

-- 37. 算账结果记录表
CREATE TABLE mkt_calculator_result (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT DEFAULT 0,
    user_id VARCHAR(50),
    stock_qty DECIMAL(14,4) COMMENT '库存量(吨)',
    monthly_purchase DECIMAL(14,4) COMMENT '月采购量',
    supplier_count INT COMMENT '供应商数',
    monthly_trips INT COMMENT '月发车次数',
    save_price_drop DECIMAL(16,2) COMMENT '避免跌价',
    save_comparison DECIMAL(16,2) COMMENT '比价节省',
    save_freight DECIMAL(16,2) COMMENT '运费节省',
    save_efficiency DECIMAL(16,2) COMMENT '效率提升',
    total_save DECIMAL(16,2) COMMENT '年省总额',
    recommended_plan VARCHAR(20) COMMENT '推荐版本',
    plan_cost DECIMAL(16,2) COMMENT '年费',
    roi DECIMAL(8,2) COMMENT 'ROI倍数',
    payback_days INT COMMENT '回本天数',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant (tenant_id)
) COMMENT '算账结果';

-- 38. 分享记录表
CREATE TABLE mkt_share_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    share_code VARCHAR(32) NOT NULL,
    sharer_user_id BIGINT,
    sharer_tenant_id BIGINT,
    template_code VARCHAR(10) COMMENT 'T1-T5',
    share_type VARCHAR(20) COMMENT 'CALCULATOR/HEALTH/CASE/INVITE',
    share_url VARCHAR(300),
    invitee_user_id BIGINT,
    invitee_tenant_id BIGINT,
    invitee_status VARCHAR(20) DEFAULT 'CREATED' COMMENT 'CREATED/CLICKED/REGISTERED/TRIAL/PAID',
    sharer_points INT DEFAULT 0 COMMENT '分享者已得积分',
    invitee_points INT DEFAULT 0 COMMENT '被邀请者已得积分',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_code (share_code),
    INDEX idx_sharer (sharer_user_id)
) COMMENT '分享记录';

-- 39. 案例表
CREATE TABLE mkt_case_study (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT COMMENT '案例来源租户',
    title VARCHAR(200),
    industry VARCHAR(50),
    scale VARCHAR(20) COMMENT 'SMALL/MEDIUM/LARGE',
    plan_type VARCHAR(20),
    highlight_tags VARCHAR(200),
    content TEXT COMMENT 'Markdown正文',
    metrics_json TEXT COMMENT '效果指标JSON',
    customer_quote VARCHAR(500),
    status VARCHAR(20) DEFAULT 'DRAFT',
    auto_generated INT DEFAULT 0,
    reviewer VARCHAR(50),
    review_time DATETIME,
    publish_time DATETIME,
    view_count INT DEFAULT 0,
    share_count INT DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_status (status),
    INDEX idx_industry_scale (industry, scale)
) COMMENT '成功案例';

-- 40. 消息模板表
CREATE TABLE mkt_message_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    template_code VARCHAR(50) NOT NULL,
    template_name VARCHAR(100),
    msg_type VARCHAR(20) COMMENT 'DAILY_REPORT/DEPRECIATION_ALERT/PRICE_ALERT/WEEKLY_REPORT/UPGRADE_GUIDE',
    channel VARCHAR(20) COMMENT 'WEWORK/WECHAT/INAPP/SMS',
    title_template VARCHAR(200),
    content_template TEXT COMMENT '内容模板(支持{变量})',
    enabled INT DEFAULT 1,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_code (template_code)
) COMMENT '消息模板';

-- 41. 消息发送日志表
CREATE TABLE mkt_message_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT,
    user_id BIGINT,
    template_code VARCHAR(50),
    channel VARCHAR(20),
    title VARCHAR(200),
    content TEXT,
    msg_type VARCHAR(20),
    status VARCHAR(20) DEFAULT 'SENT' COMMENT 'SENT/DELIVERED/READ/FAILED',
    clicked INT DEFAULT 0,
    send_time DATETIME,
    read_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_user (tenant_id, user_id),
    INDEX idx_send_time (send_time)
) COMMENT '消息发送日志';

-- 42. 用户消息偏好表
CREATE TABLE mkt_user_preference (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT,
    user_id BIGINT,
    daily_report INT DEFAULT 1 COMMENT '每日速报',
    depreciation_alert INT DEFAULT 1 COMMENT '贬值预警',
    price_alert INT DEFAULT 1 COMMENT '价格异动',
    weekly_report INT DEFAULT 1 COMMENT '周度报告',
    preferred_channel VARCHAR(20) DEFAULT 'INAPP' COMMENT 'WEWORK/WECHAT/INAPP',
    push_start_hour INT DEFAULT 8,
    push_end_hour INT DEFAULT 18,
    no_weekend INT DEFAULT 0,
    mute_until DATE COMMENT '免打扰截止日',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_tenant_user (tenant_id, user_id)
) COMMENT '用户消息偏好';

-- 43. 拼团表
CREATE TABLE mkt_group_buy (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_code VARCHAR(32) NOT NULL,
    plan_type VARCHAR(20) NOT NULL COMMENT '拼的版本',
    original_price DECIMAL(12,2),
    group_price DECIMAL(12,2),
    max_members INT DEFAULT 5,
    current_members INT DEFAULT 0,
    status VARCHAR(20) DEFAULT 'OPEN' COMMENT 'OPEN/SUCCESS/EXPIRED',
    expire_time DATETIME,
    creator_user_id BIGINT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_code (group_code)
) COMMENT '拼团';

-- 44. 拼团成员表
CREATE TABLE mkt_group_buy_member (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_id BIGINT NOT NULL,
    user_id BIGINT,
    tenant_id BIGINT,
    company_name VARCHAR(200),
    paid INT DEFAULT 0,
    join_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_group (group_id)
) COMMENT '拼团成员';

-- 45. 砍价表
CREATE TABLE mkt_bargain (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    bargain_code VARCHAR(32) NOT NULL,
    user_id BIGINT,
    original_price DECIMAL(12,2),
    current_price DECIMAL(12,2),
    floor_price DECIMAL(12,2) COMMENT '底价',
    cut_count INT DEFAULT 0,
    max_cuts INT DEFAULT 10,
    status VARCHAR(20) DEFAULT 'ACTIVE' COMMENT 'ACTIVE/COMPLETED/EXPIRED',
    expire_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_code (bargain_code)
) COMMENT '砍价';

-- 46. 砍价记录表
CREATE TABLE mkt_bargain_cut (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    bargain_id BIGINT NOT NULL,
    helper_name VARCHAR(50),
    helper_phone VARCHAR(20),
    cut_amount DECIMAL(8,2),
    cut_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_bargain (bargain_id)
) COMMENT '砍价记录';

-- 47. 师徒关系表
CREATE TABLE mkt_mentorship (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    mentor_user_id BIGINT NOT NULL,
    mentee_user_id BIGINT NOT NULL,
    mentee_tenant_id BIGINT,
    mentee_status VARCHAR(20) DEFAULT 'TRIAL' COMMENT 'TRIAL/PAID/RENEWED',
    mentor_total_earnings DECIMAL(12,2) DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_mentor (mentor_user_id)
) COMMENT '师徒关系';

-- 48. 功能解锁进度表
CREATE TABLE mkt_feature_unlock (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    feature_code VARCHAR(50) NOT NULL COMMENT '功能编码',
    feature_name VARCHAR(100),
    task_desc VARCHAR(200) COMMENT '解锁任务描述',
    task_target INT DEFAULT 1 COMMENT '目标数',
    task_progress INT DEFAULT 0 COMMENT '当前进度',
    unlocked INT DEFAULT 0,
    unlock_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_user_feature (user_id, feature_code)
) COMMENT '功能解锁进度';

-- 49. 协议文档表
CREATE TABLE sys_agreement (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    agreement_code VARCHAR(50) NOT NULL,
    agreement_name VARCHAR(100) NOT NULL,
    version VARCHAR(20) NOT NULL,
    oss_content_url VARCHAR(500) COMMENT 'OSS Markdown地址',
    oss_pdf_url VARCHAR(500) COMMENT 'OSS PDF地址',
    oss_changelog_url VARCHAR(500) COMMENT 'OSS修改说明地址',
    content_hash VARCHAR(64) COMMENT 'SHA256哈希',
    summary_of_changes VARCHAR(500) COMMENT '修改摘要',
    effective_date DATE,
    require_reconsent INT DEFAULT 1,
    consent_level VARCHAR(20) DEFAULT 'ENTERPRISE' COMMENT 'ENTERPRISE/EMPLOYEE',
    mandatory INT DEFAULT 1 COMMENT '1=强制 0=可选',
    status VARCHAR(20) DEFAULT 'DRAFT',
    publisher VARCHAR(50),
    publish_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_code_status (agreement_code, status)
) COMMENT '协议文档(版本化,只增不删)';

-- 预置协议
INSERT INTO sys_agreement (agreement_code, agreement_name, version, summary_of_changes, effective_date, require_reconsent, consent_level, mandatory, status, publish_time, content_hash) VALUES
('SERVICE_AGREEMENT', '用户服务协议', 'v1.0', '初始版本', '2026-02-23', 1, 'ENTERPRISE', 1, 'PUBLISHED', NOW(), ''),
('PRIVACY_POLICY', '隐私政策', 'v1.0', '初始版本', '2026-02-23', 1, 'ENTERPRISE', 1, 'PUBLISHED', NOW(), ''),
('DATA_CONSENT_ALGORITHM', '算法优化数据授权', 'v1.0', '初始版本', '2026-02-23', 0, 'ENTERPRISE', 0, 'PUBLISHED', NOW(), ''),
('DATA_CONSENT_INDUSTRY', '行业数据贡献授权', 'v1.0', '初始版本', '2026-02-23', 0, 'ENTERPRISE', 0, 'PUBLISHED', NOW(), ''),
('DATA_CONSENT_CASE', '案例展示授权', 'v1.0', '初始版本', '2026-02-23', 0, 'ENTERPRISE', 0, 'PUBLISHED', NOW(), ''),
('EMPLOYEE_USAGE_POLICY', '员工使用规范', 'v1.0', '初始版本', '2026-02-23', 0, 'EMPLOYEE', 1, 'PUBLISHED', NOW(), '');

-- 50. 授权存证表
CREATE TABLE sys_user_consent (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    user_role VARCHAR(30),
    agreement_code VARCHAR(50) NOT NULL,
    agreement_version VARCHAR(20),
    agreement_id BIGINT,
    content_hash VARCHAR(64),
    action VARCHAR(20) NOT NULL COMMENT 'AGREE/REVOKE',
    consent_scope VARCHAR(20) DEFAULT 'ENTERPRISE' COMMENT 'ENTERPRISE/PERSONAL',
    password_verified INT DEFAULT 0,
    consent_time DATETIME NOT NULL,
    ip_address VARCHAR(50),
    device_info VARCHAR(200),
    oss_snapshot_url VARCHAR(500),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_user (tenant_id, user_id),
    INDEX idx_agreement (agreement_code, agreement_version)
) COMMENT '授权存证(只增不改不删)';

-- 51. 支付订单表
CREATE TABLE pay_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    user_id BIGINT,
    order_no VARCHAR(32) NOT NULL,
    channel VARCHAR(20) COMMENT 'WECHAT/ALIPAY/BANK_TRANSFER/BANK_QR/NJ_BANK',
    channel_order_no VARCHAR(64),
    plan_type VARCHAR(20),
    order_type VARCHAR(20) DEFAULT 'NEW' COMMENT 'NEW/RENEW/UPGRADE',
    period_months INT DEFAULT 12,
    amount DECIMAL(12,2) NOT NULL,
    paid_amount DECIMAL(12,2),
    discount_desc VARCHAR(200),
    status VARCHAR(20) DEFAULT 'PENDING',
    paid_time DATETIME,
    expire_time DATETIME,
    plan_start DATE,
    plan_end DATE,
    share_code VARCHAR(32),
    group_code VARCHAR(32),
    bargain_code VARCHAR(32),
    record_hash VARCHAR(64) COMMENT 'SHA256防篡改哈希',
    prev_hash VARCHAR(64) COMMENT '上一条哈希(链式)',
    remark VARCHAR(200),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_order_no (order_no),
    INDEX idx_tenant (tenant_id),
    INDEX idx_status (status)
) COMMENT '支付订单';

-- 52. 支付操作日志表(只追加)
CREATE TABLE pay_order_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    order_no VARCHAR(32),
    action VARCHAR(20) NOT NULL COMMENT 'CREATE/PAY/CONFIRM/REFUND/EXPIRE',
    before_status VARCHAR(20),
    after_status VARCHAR(20),
    amount DECIMAL(12,2),
    channel VARCHAR(20),
    channel_order_no VARCHAR(64),
    operator VARCHAR(50),
    operator_ip VARCHAR(50),
    record_hash VARCHAR(64),
    raw_callback TEXT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_order (order_id),
    INDEX idx_order_no (order_no)
) COMMENT '支付操作日志(只追加不删)';

-- 53. 全局审计日志表
CREATE TABLE sys_audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT,
    user_id BIGINT,
    username VARCHAR(50),
    action VARCHAR(50) NOT NULL,
    target_type VARCHAR(30),
    target_id VARCHAR(50),
    before_value TEXT,
    after_value TEXT,
    ip_address VARCHAR(50),
    device_info VARCHAR(200),
    risk_level VARCHAR(10) DEFAULT 'NORMAL',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_tenant_time (tenant_id, create_time),
    INDEX idx_action (action),
    INDEX idx_risk (risk_level)
) COMMENT '审计日志(不可删)';

-- 54. 支付渠道配置表
CREATE TABLE pay_channel_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    channel VARCHAR(20) NOT NULL,
    channel_name VARCHAR(50),
    config_json TEXT,
    enabled INT DEFAULT 1,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE INDEX uk_channel (channel)
) COMMENT '支付渠道配置';
