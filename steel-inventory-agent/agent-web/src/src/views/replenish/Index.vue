<template>
  <div class="page-container">
    <div class="section-title">智能补货</div>

    <!-- 参数面板 -->
    <el-card shadow="hover" style="margin-bottom: 16px">
      <el-form :inline="true" label-width="80px">
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="基准模式">
              <el-radio-group v-model="form.baseMode" size="small">
                <el-radio-button value="SAFETY_STOCK">安全库存基准</el-radio-button>
                <el-radio-button value="CONSUMPTION">消耗天数基准</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="补货模式">
              <el-radio-group v-model="form.replenishMode" size="small">
                <el-radio-button value="COEFFICIENT">按系数</el-radio-button>
                <el-radio-button value="TOTAL_WEIGHT">按总吨位</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :xs="12" :sm="6">
            <el-form-item v-if="form.replenishMode === 'COEFFICIENT'" label="补货系数">
              <el-input-number v-model="form.coefficient" :min="0.5" :max="5" :step="0.1" :precision="1" size="small" />
            </el-form-item>
            <el-form-item v-else label="目标吨位">
              <el-input-number v-model="form.targetWeight" :min="100" :step="500" size="small" />
            </el-form-item>
          </el-col>
          <el-col :xs="12" :sm="6">
            <el-form-item label="品类">
              <el-select v-model="form.category" placeholder="全部" clearable size="small">
                <el-option label="螺纹钢" value="螺纹钢" /><el-option label="线材" value="线材" />
                <el-option label="热轧卷板" value="热轧卷板" /><el-option label="中厚板" value="中厚板" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="12" :sm="6">
            <el-form-item label="扣在途">
              <el-switch v-model="form.includeInTransit" size="small" />
            </el-form-item>
          </el-col>
          <el-col :xs="12" :sm="6">
            <el-button type="primary" @click="calculate" :loading="loading" size="small">
              <el-icon><Aim /></el-icon>计算补货量
            </el-button>
          </el-col>
        </el-row>
      </el-form>
    </el-card>

    <!-- 行情面板 -->
    <el-card v-if="preview.marketTrends && preview.marketTrends.length" shadow="hover" style="margin-bottom: 16px">
      <template #header><span>当前行情参考</span></template>
      <el-row :gutter="12">
        <el-col :xs="8" :sm="4" v-for="t in preview.marketTrends" :key="t.category">
          <div class="trend-card" :class="trendClass(t.scenario)">
            <div class="trend-cat">{{ t.category }}</div>
            <div class="trend-arrow">{{ t.trend }} {{ t.weeklyMomentum > 0 ? '+' : '' }}{{ t.weeklyMomentum }}%</div>
            <div class="trend-advice">建议系数 {{ t.coefficientAdvice }}</div>
          </div>
        </el-col>
      </el-row>
    </el-card>

    <template v-if="preview.summary">
      <!-- 汇总 -->
      <el-row :gutter="12" style="margin-bottom: 16px">
        <el-col :xs="6" :sm="6"><div class="stat-card"><div class="stat-value">{{ preview.summary.totalItems }}</div><div class="stat-label">补货规格</div></div></el-col>
        <el-col :xs="6" :sm="6"><div class="stat-card"><div class="stat-value">{{ preview.summary.totalPieces }}</div><div class="stat-label">总件数</div></div></el-col>
        <el-col :xs="6" :sm="6"><div class="stat-card"><div class="stat-value">{{ preview.summary.totalWeight?.toFixed(0) }}</div><div class="stat-label">总吨位</div></div></el-col>
        <el-col :xs="6" :sm="6"><div class="stat-card"><div class="stat-value">{{ fmtAmt(preview.summary.totalAmount) }}</div><div class="stat-label">预估金额</div></div></el-col>
      </el-row>

      <!-- 紧迫度分布 -->
      <el-row :gutter="12" style="margin-bottom: 16px">
        <el-col :xs="8" :sm="8"><div class="stat-card" style="border-top:3px solid #f56c6c"><div class="stat-value" style="color:#f56c6c">{{ preview.summary.urgentCount }}</div><div class="stat-label">紧急(A)</div></div></el-col>
        <el-col :xs="8" :sm="8"><div class="stat-card" style="border-top:3px solid #e6a23c"><div class="stat-value" style="color:#e6a23c">{{ preview.summary.tightCount }}</div><div class="stat-label">偏紧(B)</div></div></el-col>
        <el-col :xs="8" :sm="8"><div class="stat-card" style="border-top:3px solid #67c23a"><div class="stat-value" style="color:#67c23a">{{ preview.summary.normalCount }}</div><div class="stat-label">正常(C)</div></div></el-col>
      </el-row>

      <!-- 运输批次 -->
      <el-card v-if="preview.transportBatches && preview.transportBatches.length" shadow="hover" style="margin-bottom: 16px">
        <template #header><span>运输批次</span></template>
        <div v-for="b in preview.transportBatches" :key="b.batchKey" class="batch-row">
          <el-tag :type="loadTagType(b.loadStatus)" size="small">{{ modeLabel(b.transportMode) }}</el-tag>
          <span class="batch-producer">{{ b.producer }}</span>
          <span>{{ b.itemCount }}个规格</span>
          <span class="batch-weight">{{ b.totalWeight }}吨 / {{ b.fullLoadWeight }}吨</span>
          <span :class="'load-' + b.loadStatus">{{ b.loadStatusDesc }}</span>
        </div>
        <div v-for="s in preview.loadSuggestions" :key="s" class="load-tip">💡 {{ s }}</div>
      </el-card>

      <!-- 明细表 -->
      <el-table :data="preview.items" stripe border size="small" v-loading="loading" max-height="500">
        <el-table-column prop="urgencyLevel" label="级别" width="55" align="center">
          <template #default="{ row }">
            <span :class="'urgency-' + row.urgencyLevel">{{ row.urgencyLevel }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="productName" label="商品" min-width="160" show-overflow-tooltip />
        <el-table-column prop="spec" label="规格" width="100" />
        <el-table-column prop="producer" label="钢厂" width="80" />
        <el-table-column prop="currentStock" label="当前库存" width="85" align="right">
          <template #default="{ row }">{{ row.currentStock?.toFixed(1) }}</template>
        </el-table-column>
        <el-table-column prop="safetyStock" label="安全库存" width="85" align="right">
          <template #default="{ row }">{{ row.safetyStock?.toFixed(1) }}</template>
        </el-table-column>
        <el-table-column prop="availableDays" label="可用天数" width="80" align="center">
          <template #default="{ row }">
            <span :class="row.availableDays < 5 ? 'text-danger' : ''">{{ row.availableDays?.toFixed(1) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="补货件数" width="110" align="center">
          <template #default="{ row }">
            <el-input-number v-model="row.pieces" :min="0" :max="999" size="small" controls-position="right"
              @change="onPiecesChange(row)" />
          </template>
        </el-table-column>
        <el-table-column prop="weight" label="重量(吨)" width="90" align="right">
          <template #default="{ row }">{{ row.weight?.toFixed(2) }}</template>
        </el-table-column>
        <el-table-column prop="estAmount" label="金额" width="90" align="right">
          <template #default="{ row }">{{ fmtAmt(row.estAmount) }}</template>
        </el-table-column>
        <el-table-column label="运输" width="70" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.transportMode === 'SHIP' ? 'primary' : row.transportMode === 'RAIL' ? 'warning' : 'info'">
              {{ modeLabel(row.transportMode) }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>

      <div class="action-bar">
        <el-button @click="preview = {}">取消</el-button>
        <el-button type="primary" @click="createReq" :loading="creating">生成请购单</el-button>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { previewReplenish, createRequisition } from '@/api/replenish'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'

const router = useRouter()
const loading = ref(false)
const creating = ref(false)
const form = ref({
  baseMode: 'SAFETY_STOCK', replenishMode: 'COEFFICIENT',
  coefficient: 1.5, targetWeight: 5000,
  category: '', includeInTransit: true
})
const preview = ref({})

const calculate = async () => {
  loading.value = true
  try {
    const res = await previewReplenish(form.value)
    preview.value = res.data || {}
  } finally { loading.value = false }
}

const onPiecesChange = (row) => {
  const wpb = row.weightPerBundle || 3
  const ppb = row.piecesPerBundle || 1
  row.weight = row.pieces * wpb
  row.quantity = row.pieces * ppb
  row.estAmount = row.weight * (row.estPrice || 4000)
}

const createReq = async () => {
  const items = (preview.value.items || []).filter(i => i.pieces > 0).map(i => ({
    productId: i.productId, producer: i.producer, pieces: i.pieces,
    estPrice: i.estPrice, transportMode: i.transportMode, locked: i.locked ? 1 : 0
  }))
  if (!items.length) return ElMessage.warning('没有需要补货的明细')
  creating.value = true
  try {
    const res = await createRequisition({
      baseMode: form.value.baseMode, replenishMode: form.value.replenishMode,
      coefficient: form.value.coefficient, targetWeight: form.value.targetWeight,
      items
    })
    ElMessage.success('请购单创建成功')
    router.push('/requisition')
  } finally { creating.value = false }
}

const fmtAmt = (v) => {
  if (!v) return '0'
  if (v >= 10000) return (v / 10000).toFixed(1) + '万'
  return v.toFixed(0)
}
const modeLabel = (m) => ({ RAIL: '火车', TRUCK: '汽运', SHIP: '船运' }[m] || m)
const trendClass = (s) => ({ P1: 'trend-up-strong', P2: 'trend-up', P3: 'trend-flat', P4: 'trend-down', P5: 'trend-down-strong' }[s] || '')
const loadTagType = (s) => ({ FULL: 'success', NEAR_FULL: 'warning', PARTIAL: 'info', UNDER_MIN: 'danger', MULTI: 'primary' }[s] || 'info')
</script>

<style lang="scss" scoped>
.stat-card { background: #fff; border-radius: 8px; padding: 16px; text-align: center;
  .stat-value { font-size: 24px; font-weight: 700; }
  .stat-label { font-size: 12px; color: #909399; margin-top: 4px; }
}
.trend-card { padding: 10px; border-radius: 6px; text-align: center; margin-bottom: 8px; background: #f5f7fa;
  .trend-cat { font-weight: 600; font-size: 13px; }
  .trend-arrow { font-size: 16px; margin: 4px 0; }
  .trend-advice { font-size: 11px; color: #909399; }
}
.trend-up-strong { border-left: 3px solid #f56c6c; }
.trend-up { border-left: 3px solid #e6a23c; }
.trend-flat { border-left: 3px solid #909399; }
.trend-down { border-left: 3px solid #67c23a; }
.trend-down-strong { border-left: 3px solid #409eff; }
.batch-row { display: flex; align-items: center; gap: 12px; padding: 6px 0; border-bottom: 1px solid #f2f2f2; flex-wrap: wrap;
  .batch-producer { font-weight: 600; }
  .batch-weight { color: #409eff; }
}
@media (max-width: 768px) {
  .action-bar { flex-direction: column; .el-button { width: 100%; } }
  .load-tip { font-size: 12px; }
}
.load-FULL { color: #67c23a; }
.load-NEAR_FULL { color: #e6a23c; }
.load-PARTIAL { color: #909399; }
.load-UNDER_MIN { color: #f56c6c; }
.load-tip { padding: 6px 12px; margin-top: 8px; background: #fdf6ec; border-radius: 4px; font-size: 13px; color: #e6a23c; }
.urgency-A { color: #f56c6c; font-weight: 700; }
.urgency-B { color: #e6a23c; font-weight: 600; }
.urgency-C { color: #67c23a; }
.text-danger { color: #f56c6c; font-weight: 600; }
.action-bar { display: flex; justify-content: flex-end; gap: 12px; margin-top: 16px; }
</style>
