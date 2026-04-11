<template>
  <div class="page-container">
    <div class="section-title">库存数据看板</div>

    <!-- 统计卡片 -->
    <el-row :gutter="16" class="stat-row">
      <el-col :xs="12" :sm="6" :lg="6" v-for="card in statCards" :key="card.label">
        <div class="stat-card" :style="{ borderTop: `3px solid ${card.color}` }">
          <div class="stat-value" :style="{ color: card.color }">{{ card.value }}</div>
          <div class="stat-label">{{ card.label }}</div>
        </div>
      </el-col>
    </el-row>

    <!-- 第二行统计 -->
    <el-row :gutter="16" class="stat-row" style="margin-top: 16px">
      <el-col :xs="12" :sm="6" :lg="6" v-for="card in statCards2" :key="card.label">
        <div class="stat-card" :style="{ borderTop: `3px solid ${card.color}` }">
          <div class="stat-value" :style="{ color: card.color }">{{ card.value }}</div>
          <div class="stat-label">{{ card.label }}</div>
        </div>
      </el-col>
    </el-row>

    <!-- 预警和快捷操作 -->
    <el-row :gutter="16" style="margin-top: 20px">
      <el-col :xs="24" :sm="12">
        <el-card shadow="hover">
          <template #header>
            <div class="card-header">
              <span>最新预警</span>
              <el-button type="primary" link @click="$router.push('/alerts')">查看全部</el-button>
            </div>
          </template>
          <div v-if="recentAlerts.length === 0" class="empty-tip">暂无预警</div>
          <div v-else>
            <div v-for="alert in recentAlerts" :key="alert.id" class="alert-item">
              <el-tag :type="alertTagType(alert.alertLevel)" size="small">
                {{ alert.alertType === 'BACKLOG' ? '积压' : alert.alertType === 'SLOW_MOVING' ? '滞销' : '缺货' }}
              </el-tag>
              <span class="alert-text">{{ alert.productName }} {{ alert.spec }}</span>
              <span class="alert-msg">{{ alert.message }}</span>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12">
        <el-card shadow="hover">
          <template #header>
            <span>快捷操作</span>
          </template>
          <div class="quick-actions">
            <el-button type="primary" @click="runSafetyCalc" :loading="calcLoading">
              <el-icon><Aim /></el-icon>计算安全库存
            </el-button>
            <el-button type="warning" @click="runCheckAction" :loading="checkLoading">
              <el-icon><Search /></el-icon>库存检测
            </el-button>
            <el-button type="success" @click="runLocationOpt" :loading="optLoading">
              <el-icon><MapLocation /></el-icon>库位优化
            </el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { getOverview, getAlertList, calculateSafetyStock, runCheck, optimizeLocations } from '@/api/inventory'
import { ElMessage } from 'element-plus'

const overview = ref({})
const recentAlerts = ref([])
const calcLoading = ref(false)
const checkLoading = ref(false)
const optLoading = ref(false)

const fmt = (v) => {
  if (v === undefined || v === null) return '0'
  if (typeof v === 'number' && v >= 10000) return (v / 10000).toFixed(1) + '万'
  return String(v)
}

const statCards = computed(() => [
  { label: '总库存(吨)', value: fmt(overview.value.totalStock), color: '#409eff' },
  { label: '库存品种', value: fmt(overview.value.totalProducts), color: '#67c23a' },
  { label: '库存金额(元)', value: fmt(overview.value.totalValue), color: '#e6a23c' },
  { label: '平均库龄(天)', value: overview.value.avgStockAge?.toFixed(1) || '0', color: '#909399' }
])

const statCards2 = computed(() => [
  { label: '积压品种', value: fmt(overview.value.backlogProducts), color: '#e6a23c' },
  { label: '滞销品种', value: fmt(overview.value.slowMovingProducts), color: '#f56c6c' },
  { label: '缺货品种', value: fmt(overview.value.shortageProducts), color: '#f56c6c' },
  { label: '待处理预警', value: fmt(overview.value.todayAlerts), color: '#f56c6c' }
])

const alertTagType = (level) => {
  if (level === 'CRITICAL') return 'danger'
  if (level === 'WARN') return 'warning'
  return 'info'
}

const loadData = async () => {
  try {
    const res = await getOverview()
    overview.value = res.data || {}
  } catch (e) { console.warn('加载概览失败', e) }
  try {
    const res = await getAlertList({ handled: 0 })
    recentAlerts.value = (res.data || []).slice(0, 5)
  } catch (e) { console.warn('加载预警失败', e) }
}

const runSafetyCalc = async () => {
  calcLoading.value = true
  try {
    const res = await calculateSafetyStock()
    ElMessage.success(`安全库存计算完成，更新${res.data}个商品`)
    loadData()
  } finally { calcLoading.value = false }
}

const runCheckAction = async () => {
  checkLoading.value = true
  try {
    const res = await runCheck()
    ElMessage.success(`库存检测完成，生成${res.data}条预警`)
    loadData()
  } finally { checkLoading.value = false }
}

const runLocationOpt = async () => {
  optLoading.value = true
  try {
    const res = await optimizeLocations()
    ElMessage.success(`库位优化完成，生成${res.data}条建议`)
  } finally { optLoading.value = false }
}

onMounted(loadData)
</script>

<style lang="scss" scoped>
.stat-row { margin-bottom: 0; }
.stat-card { position: relative; }

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.alert-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 0;
  border-bottom: 1px solid #f2f2f2;
  &:last-child { border-bottom: none; }
  .alert-text { font-weight: 500; white-space: nowrap; }
  .alert-msg { color: #909399; font-size: 12px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
}

.empty-tip {
  text-align: center;
  color: #c0c4cc;
  padding: 30px 0;
}

.quick-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

@media (max-width: 768px) {
  .stat-row .el-col { margin-bottom: 12px; }
  .quick-actions {
    flex-direction: column;
    .el-button { width: 100%; }
  }
}
</style>
