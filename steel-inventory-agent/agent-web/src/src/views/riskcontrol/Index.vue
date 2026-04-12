<template>
  <div class="risk-dashboard">
    <div class="dashboard-header">
      <h2>钢贸经营风控中心</h2>
      <span class="sub-title">实时行情 | 价格趋势 | 库存风险 | 贬值预警</span>
      <el-button type="primary" size="small" @click="refresh" :loading="loading" style="margin-left:auto">
        <el-icon><Refresh /></el-icon>刷新数据
      </el-button>
    </div>

    <!-- 卡片1: 区域真实成交价 -->
    <el-card shadow="hover" class="dash-card">
      <template #header><span class="card-title">区域真实成交价（今日有效）</span></template>
      <div v-if="data.regionalPrices && data.regionalPrices.length">
        <div v-for="p in data.regionalPrices" :key="p.id" class="price-row">
          <span class="price-cat">{{ p.category }}</span>
          <span class="price-spec">{{ p.spec || '' }}</span>
          <span class="price-value">{{ p.avgPrice }} 元/吨</span>
          <span :class="changeClass(p.priceChange1d)">
            较昨日: {{ fmtChange(p.priceChange1d) }}
          </span>
          <span :class="changeClass(p.priceChange7d)">
            较7日前: {{ fmtChange(p.priceChange7d) }}
          </span>
        </div>
      </div>
      <div v-else class="empty">暂无成交价数据，请先录入市场报价或产生销售数据</div>
    </el-card>

    <!-- 卡片2: 价格趋势 -->
    <el-card shadow="hover" class="dash-card" v-if="data.trend">
      <template #header><span class="card-title">价格趋势监测</span></template>
      <div class="trend-main">
        <div class="trend-status" :class="trendColorClass(data.trend.status)">
          {{ data.trend.statusLabel }}
        </div>
        <div class="trend-detail">
          <span>近7天: <b :class="changeClass(data.trend.change7d)">{{ data.trend.change7d > 0 ? '+' : '' }}{{ data.trend.change7d }} 元/吨</b></span>
          <span v-if="data.trend.consecutiveUpDays > 0">连涨 {{ data.trend.consecutiveUpDays }} 天</span>
          <span v-if="data.trend.consecutiveDownDays > 0">连跌 {{ data.trend.consecutiveDownDays }} 天</span>
        </div>
        <div class="trend-advice">建议: {{ data.trend.advice }}</div>
      </div>
      <!-- 分品类趋势 -->
      <div v-if="data.categoryTrends && data.categoryTrends.length" class="cat-trends">
        <div v-for="ct in data.categoryTrends" :key="ct.category" class="cat-trend-item">
          <span class="cat-name">{{ ct.category }}</span>
          <span :class="changeClass(ct.change7d)">{{ ct.change7d > 0 ? '+' : '' }}{{ ct.change7d }}元</span>
          <span class="cat-status">{{ ct.status }}</span>
        </div>
      </div>
    </el-card>

    <el-row :gutter="16">
      <!-- 卡片3: 库存健康度 -->
      <el-col :xs="24" :sm="12">
        <el-card shadow="hover" class="dash-card" v-if="data.health">
          <template #header><span class="card-title">库存健康度评分</span></template>
          <div class="health-score" :class="healthColorClass(data.health.scoreLevel)">
            <div class="score-num">{{ data.health.totalScore }}</div>
            <div class="score-label">分</div>
          </div>
          <div class="health-level" :class="healthColorClass(data.health.scoreLevel)">
            {{ levelText(data.health.scoreLevel) }}
          </div>
          <div class="health-bars">
            <div class="bar-item"><span>库龄</span><el-progress :percentage="data.health.ageScore / 30 * 100" :stroke-width="8" /></div>
            <div class="bar-item"><span>跌价</span><el-progress :percentage="data.health.priceRiskScore / 20 * 100" :stroke-width="8" /></div>
            <div class="bar-item"><span>周转</span><el-progress :percentage="data.health.turnoverScore / 20 * 100" :stroke-width="8" /></div>
            <div class="bar-item"><span>滞销</span><el-progress :percentage="data.health.slowMovingScore / 10 * 100" :stroke-width="8" /></div>
            <div class="bar-item"><span>盈亏</span><el-progress :percentage="data.health.profitLossScore / 10 * 100" :stroke-width="8" /></div>
            <div class="bar-item"><span>集中</span><el-progress :percentage="data.health.warehouseScore / 10 * 100" :stroke-width="8" /></div>
          </div>
          <div v-if="data.health.riskItems" class="risk-tags">
            <el-tag v-for="r in data.health.riskItems.split(',')" :key="r" type="danger" size="small" style="margin:2px">{{ r }}</el-tag>
          </div>
        </el-card>
      </el-col>

      <!-- 卡片4: 库存贬值风险 -->
      <el-col :xs="24" :sm="12">
        <el-card shadow="hover" class="dash-card" v-if="data.depreciation">
          <template #header><span class="card-title">库存贬值风险监测</span></template>
          <div class="dep-main">
            <div class="dep-row"><span>当前库存</span><b>{{ data.depreciation.totalStockQty?.toFixed(0) }} 吨</b></div>
            <div class="dep-row dep-loss"><span>累计贬值</span><b>{{ fmtAmt(data.depreciation.totalDepreciation) }} 元</b></div>
            <div class="dep-row"><span>贬值率</span><b>{{ data.depreciation.depreciationRate }}%</b></div>
            <div class="dep-level" :class="depColorClass(data.depreciation.riskLevel)">
              风险等级: {{ depLevelText(data.depreciation.riskLevel) }}
            </div>
            <div class="dep-specs">
              <span>亏损规格: {{ data.depreciation.lossSpecCount }} 个</span>
              <span>盈利规格: {{ data.depreciation.profitSpecCount }} 个</span>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 系统建议 -->
    <el-card shadow="hover" class="dash-card advice-card" v-if="data.systemAdvice">
      <div class="advice-icon">💡</div>
      <div class="advice-text">{{ data.systemAdvice }}</div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import request from '@/utils/request'

const loading = ref(false)
const data = ref({})

const load = async () => {
  loading.value = true
  try {
    const res = await request.get('/risk/dashboard')
    data.value = res.data || {}
  } finally { loading.value = false }
}

const refresh = async () => {
  loading.value = true
  try {
    await request.post('/risk/calculate')
    await load()
  } finally { loading.value = false }
}

const fmtChange = (v) => {
  if (v === null || v === undefined) return '--'
  return (v > 0 ? '↑' : v < 0 ? '↓' : '') + Math.abs(v) + '元'
}
const fmtAmt = (v) => {
  if (!v) return '0'
  return v.toLocaleString('zh-CN')
}
const changeClass = (v) => v > 0 ? 'change-up' : v < 0 ? 'change-down' : 'change-flat'
const trendColorClass = (s) => {
  if (s === 'STRONG_UP' || s === 'MILD_UP') return 'trend-up'
  if (s === 'CRASH' || s === 'DOWN') return 'trend-down'
  return 'trend-flat'
}
const healthColorClass = (l) => ({ HEALTHY: 'health-green', NORMAL: 'health-yellow', DANGER: 'health-red' }[l] || '')
const levelText = (l) => ({ HEALTHY: '健康', NORMAL: '一般', DANGER: '危险' }[l] || l)
const depColorClass = (l) => ({ LIGHT: 'dep-light', MODERATE: 'dep-moderate', CRITICAL: 'dep-critical' }[l] || '')
const depLevelText = (l) => ({ LIGHT: '轻度', MODERATE: '中度风险', CRITICAL: '高危' }[l] || l)

onMounted(load)
</script>

<style lang="scss" scoped>
.risk-dashboard { max-width: 900px; margin: 0 auto; }
.dashboard-header {
  display: flex; align-items: center; gap: 12px; margin-bottom: 16px; flex-wrap: wrap;
  h2 { margin: 0; font-size: 20px; }
  .sub-title { color: #909399; font-size: 13px; }
}
@media (max-width: 768px) {
  .dashboard-header { h2 { font-size: 17px; } .sub-title { display: none; } }
  .trend-detail { flex-wrap: wrap; }
  .dep-specs { flex-wrap: wrap; }
}
.dash-card { margin-bottom: 16px; }
.card-title { font-weight: 600; }

.price-row {
  display: flex; align-items: center; gap: 16px; padding: 8px 0; border-bottom: 1px solid #f2f2f2;
  .price-cat { font-weight: 600; min-width: 70px; }
  .price-spec { color: #606266; min-width: 100px; }
  .price-value { font-size: 18px; font-weight: 700; color: #303133; }
}
.change-up { color: #f56c6c; font-weight: 600; }
.change-down { color: #67c23a; font-weight: 600; }
.change-flat { color: #909399; }

.trend-main {
  .trend-status { font-size: 24px; font-weight: 700; margin-bottom: 8px; }
  .trend-detail { display: flex; gap: 16px; margin-bottom: 8px; color: #606266; }
  .trend-advice { padding: 10px; background: #f5f7fa; border-radius: 6px; color: #303133; font-size: 14px; }
}
.trend-up { color: #f56c6c; }
.trend-down { color: #67c23a; }
.trend-flat { color: #909399; }

.cat-trends { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; padding-top: 12px; border-top: 1px solid #f2f2f2; }
.cat-trend-item { display: flex; align-items: center; gap: 6px; padding: 4px 10px; background: #f5f7fa; border-radius: 4px; font-size: 13px;
  .cat-name { font-weight: 600; }
}

.health-score { display: flex; align-items: baseline; justify-content: center; margin: 12px 0;
  .score-num { font-size: 48px; font-weight: 800; }
  .score-label { font-size: 16px; margin-left: 4px; }
}
.health-green { color: #67c23a; }
.health-yellow { color: #e6a23c; }
.health-red { color: #f56c6c; }
.health-level { text-align: center; font-size: 16px; font-weight: 600; margin-bottom: 16px; }
.health-bars { .bar-item { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; span { min-width: 30px; font-size: 12px; color: #909399; } } }

.dep-main { .dep-row { display: flex; justify-content: space-between; padding: 8px 0; border-bottom: 1px solid #f2f2f2; } }
.dep-loss b { color: #f56c6c; font-size: 20px; }
.dep-level { text-align: center; font-size: 16px; font-weight: 700; margin: 16px 0 8px; padding: 8px; border-radius: 6px; }
.dep-light { background: #f0f9eb; color: #67c23a; }
.dep-moderate { background: #fdf6ec; color: #e6a23c; }
.dep-critical { background: #fef0f0; color: #f56c6c; }
.dep-specs { display: flex; justify-content: center; gap: 24px; color: #909399; font-size: 13px; }

.advice-card { display: flex; align-items: center; gap: 12px; padding: 20px;
  .advice-icon { font-size: 28px; }
  .advice-text { font-size: 15px; color: #303133; line-height: 1.6; }
}
.empty { text-align: center; color: #c0c4cc; padding: 20px; }

@media (max-width: 768px) {
  .price-row { flex-wrap: wrap; gap: 6px; }
  .health-score .score-num { font-size: 36px; }
}
</style>
