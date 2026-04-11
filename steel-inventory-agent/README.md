# 钢贸库存智能体系统

钢贸现货批发商库存智能管理系统，基于钢铁行业特性设计的库存智能体，支持多企业（多租户）使用。

## 系统架构

```
steel-inventory-agent/
├── agent-common        # 公共模块：多租户、枚举、异常处理
├── agent-domain        # 领域模型：实体、DTO、VO、Mapper
├── agent-algorithm     # 算法模块：安全库存、库位优化、ABC分析
├── agent-erp-adapter   # ERP适配器：多ERP系统对接
├── agent-service       # 业务服务：库存管理、预警、定时任务
├── agent-api           # API层：Spring Boot启动、REST控制器
└── agent-web           # 前端：Vue3 + Element Plus (PC+H5响应式)
```

## 核心功能

### 1. 积压库存管理
- 库龄 ≥ 30天自动标记为积压库存
- 库龄 ≥ 60天标记为严重积压，建议降价5-10%
- 每日凌晨自动更新库龄并检测

### 2. 滞销库存管理
- 库存量 > 安全库存量 × 1.5 标记为滞销
- 库存量 > 安全库存量 × 2.0 标记为严重滞销
- 自动生成促销/减采建议

### 3. 缺货管理
- 库存量 < 安全库存量自动标记为缺货
- 库存量 < 安全库存量 × 50% 标记为严重缺货
- 零库存品种紧急预警

### 4. 安全库存智能化（v2.0 量价联合模型）

**算法公式：**

```
标准安全库存 = Z × σ_combined × 动态品类系数 × 动态季节系数
             × 趋势修正系数 × 价格波动修正 × 当前情境修正
```

**v2.0 核心特性 - 结合近3年同期数据+价格波动情境：**

1. **价格情境模型(P1-P5)**：将每个历史月份按价格动量标注为急涨/温涨/平稳/温跌/急跌五级情境
2. **需求还原**：去除价格波动导致的虚假销量（急涨期囤货降权、急跌期观望还原）
3. **动态季节系数**：基于3年同期还原后需求加权计算（年份权重3:2:1 × 情境权重，平稳期数据×1.5加权）
4. **趋势修正**：对还原后需求做线性回归，去除价格干扰的趋势判断
5. **三维组合波动率**：近期σ(50%) + 历史需求σ(30%) + 价格不确定性σ(20%)
6. **价格-需求弹性**：按品类配置弹性系数γ（不锈钢-1.2 > 热卷-1.0 > 螺纹钢-0.8 > 中厚板-0.4）
7. **当前情境前瞻修正**：涨时保供(×1.15)、跌时控仓(×0.80)
8. **动态品类系数**：默认值 × 企业自身CV/全品种CV修正
9. **同期提前期**：加权同期提前期 + 春节/旺季硬底线保护
10. **数据降级策略**：3年数据→完整v2、数据不足→自动退化到v1兼容算法
11. **采购员可设置0.5-3.0系数调整实际安全库存**
12. **全部算法参数通过application.yml可配置**

### 5. 库位优化

**多因子加权评分模型：**
- 出货频率权重 35%
- 出货量权重 25%
- 距离权重 25%
- 容量匹配权重 15%

ABC分区策略：
- A区（靠近出货口）：高频出货品种
- B区（中间区域）：中频出货品种
- C区（远端区域）：低频出货品种

### 6. 多ERP对接

适配器模式(Adapter Pattern)，支持：
- `generic_rest`：通用REST API对接
- `database`：数据库直连对接
- 可扩展新的ERP适配器

### 7. 多租户支持

- 基于`tenant_id`字段隔离
- MyBatis-Plus自动注入租户条件
- HTTP Header `X-Tenant-Id` 传递租户标识

## 技术栈

| 层次 | 技术 |
|------|------|
| 后端框架 | Spring Boot 3.2.5 / Java 21 |
| ORM | MyBatis-Plus 3.5.6 |
| 数据库 | MySQL 8.0+ |
| 连接池 | Druid |
| 认证 | Sa-Token |
| API文档 | Knife4j / OpenAPI 3 |
| 统计计算 | Apache Commons Math 3 |
| 前端框架 | Vue 3 + Vite |
| PC端UI | Element Plus |
| 移动端UI | Vant 4 |

## 快速开始

### 环境要求
- JDK 21+
- Maven 3.8+
- MySQL 8.0+
- Node.js 18+ (前端开发)

### 数据库初始化
```bash
mysql -u root -p < agent-api/src/main/resources/db/schema.sql
```

### 后端启动
```bash
# 修改数据库连接配置
vi agent-api/src/main/resources/application.yml

# 编译 & 启动
mvn clean package -pl agent-api -am -DskipTests
java -jar agent-api/target/agent-api-1.0.0-SNAPSHOT.jar
```

### 前端启动
```bash
cd agent-web/src
npm install
npm run dev    # 开发模式，http://localhost:3000
npm run build  # 生产构建
```

## API 接口

| 模块 | 接口 | 说明 |
|------|------|------|
| 库存管理 | GET /api/inventory/overview | 库存概览仪表板 |
| | GET /api/inventory/list | 库存明细查询 |
| | GET /api/inventory/backlog | 积压库存列表 |
| | GET /api/inventory/slow-moving | 滞销库存列表 |
| | GET /api/inventory/shortage | 缺货商品列表 |
| 安全库存 | GET /api/safety-stock/list | 安全库存列表 |
| | POST /api/safety-stock/calculate | 触发安全库存计算 |
| | POST /api/safety-stock/coefficient | 调整系数 |
| 库位优化 | GET /api/location/suggestions | 库位建议列表 |
| | POST /api/location/optimize | 触发库位优化 |
| 预警管理 | GET /api/alert/list | 预警列表 |
| | POST /api/alert/check | 触发库存检测 |
| | POST /api/alert/handle/{id} | 处理预警 |

## 定时任务

| 任务 | 执行时间 | 说明 |
|------|---------|------|
| 月度统计汇总 | 每月1日 01:00 | 汇总上月量价数据、标注价格情境、计算还原后需求 |
| 每日库存检测 | 每日 02:00 | 更新库龄、检测积压/滞销/缺货状态 |
| 安全库存计算 | 每周一 03:00 | v2量价联合算法（含3年同期数据）|
| 库位优化 | 每周三 04:00 | 基于近30天出货数据优化 |

## 性能设计

- 库存表支持10万行级别，合理索引覆盖
- 每日2000单采购/销售单据处理
- Druid连接池50个活跃连接
- 分页查询避免全表扫描
