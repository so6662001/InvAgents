<template>
  <div class="page-container">
    <div class="section-title">采购配货中心</div>
    <el-tabs v-model="tab">
      <!-- 综合比价 -->
      <el-tab-pane label="综合比价" name="compare">
        <el-card shadow="hover" style="margin-bottom:16px">
          <el-form :inline="true">
            <el-form-item label="请购单ID">
              <el-input-number v-model="reqId" :min="1" style="width:160px" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="doPlan" :loading="planLoading">自动比价配货</el-button>
            </el-form-item>
          </el-form>
        </el-card>
        <template v-if="plan.sourcingResults">
          <el-row :gutter="12" style="margin-bottom:16px">
            <el-col :xs="8" :sm="6"><div class="stat-card"><div class="stat-value">{{plan.matchedCount}}</div><div class="stat-label">已匹配规格</div></div></el-col>
            <el-col :xs="8" :sm="6"><div class="stat-card"><div class="stat-value">{{plan.supplierCount}}</div><div class="stat-label">涉及供应商</div></div></el-col>
            <el-col :xs="8" :sm="6"><div class="stat-card"><div class="stat-value">{{plan.totalCost}}</div><div class="stat-label">总综合成本</div></div></el-col>
          </el-row>
          <div class="section-title" style="font-size:14px">配货明细</div>
          <div v-for="sr in plan.sourcingResults" :key="sr.productId" style="margin-bottom:12px">
            <div v-if="sr.matched" style="padding:8px;background:#f5f7fa;border-radius:6px">
              <b>商品#{{sr.productId}}</b> | 综合成本: <span style="color:#409eff;font-weight:700">{{sr.avgComprehensiveCost}}</span> 元/吨 | 较次低省: {{sr.savingVsSecond}} 元
              <div v-for="a in sr.allocations" :key="a.supplierId" style="padding:4px 0 4px 16px;font-size:13px">
                → {{a.supplierName}} | {{a.quantity}}吨 | {{a.comprehensiveCost}}元/吨 | {{a.settlementType}}
                <span v-if="a.processingFee>0" style="color:#e6a23c"> +加工费{{a.processingFee}}元/吨</span>
              </div>
            </div>
            <div v-else style="padding:8px;background:#fef0f0;border-radius:6px;color:#f56c6c">
              商品#{{sr.productId}} — 无供应商匹配
            </div>
          </div>
          <div v-if="plan.truckPlans && plan.truckPlans.length" style="margin-top:16px">
            <div class="section-title" style="font-size:14px">装车方案</div>
            <div v-for="tp in plan.truckPlans" :key="tp.planSeq" style="padding:8px;background:#f0f9eb;border-radius:6px;margin-bottom:8px">
              车次{{tp.planSeq}} | {{tp.region}} | {{tp.supplierCount}}家供应商 | {{tp.totalWeight.toFixed(1)}}吨 | 利用率{{tp.weightUtilization.toFixed(0)}}%
              <span v-if="tp.historyScore>=80" style="color:#67c23a"> ★ 历史评分{{tp.historyScore.toFixed(0)}}</span>
              <div style="font-size:12px;color:#909399;margin-top:4px">
                路线: <span v-for="sl in tp.supplierLoads" :key="sl.supplierId">{{sl.supplierName}}({{sl.totalWeight.toFixed(1)}}吨) → </span>
              </div>
            </div>
          </div>
        </template>
      </el-tab-pane>
      <!-- 快速查价 -->
      <el-tab-pane label="快速查价" name="quick">
        <div class="filter-bar">
          <el-input v-model="searchKeyword" placeholder="输入规格关键字，如 20×20 或 Φ16" clearable style="width:300px" @keyup.enter="doQuickSearch">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-button type="primary" @click="doQuickSearch">查询</el-button>
        </div>
        <el-table :data="quickResults" stripe border size="small" v-loading="quickLoading">
          <el-table-column prop="supplierName" label="供应商" min-width="140" />
          <el-table-column prop="spec" label="规格" width="110" />
          <el-table-column prop="material" label="材质" width="80" />
          <el-table-column prop="basePrice" label="现款价" width="90" align="right">
            <template #default="{row}"><span :class="isLowest(row,'basePrice')?'text-green':''">{{row.basePrice}}</span></template>
          </el-table-column>
          <el-table-column prop="acceptancePrice" label="承兑价" width="90" align="right" />
          <el-table-column prop="creditPrice" label="赊销价" width="90" align="right" />
          <el-table-column prop="processingFee" label="加工费" width="80" align="right">
            <template #default="{row}">{{row.processingFee||0}}</template>
          </el-table-column>
          <el-table-column prop="availableQty" label="库存(吨)" width="90" align="right">
            <template #default="{row}"><span :class="row.availableQty>0?'':'text-muted'">{{row.availableQty?.toFixed(1)||'0'}}</span></template>
          </el-table-column>
          <el-table-column prop="settlement" label="结算" width="90" />
        </el-table>
        <el-empty v-if="!quickLoading && quickResults.length===0 && searchKeyword" description="未找到匹配的报价" />
      </el-tab-pane>
      <!-- 价格矩阵 -->
      <el-tab-pane label="价格矩阵" name="matrix">
        <div class="filter-bar">
          <el-select v-model="selectedTemplate" placeholder="选择模板" style="width:200px" @change="loadMatrix">
            <el-option v-for="t in templates" :key="t.id" :label="t.templateName" :value="t.id" />
          </el-select>
          <el-button type="primary" @click="loadMatrix">加载</el-button>
        </div>
        <div v-if="matrix.rows && matrix.rows.length">
          <el-table :data="matrix.rows" stripe border size="small">
            <el-table-column prop="specPattern" label="规格" width="120" fixed />
            <el-table-column prop="subLabel" label="子维度" width="120" fixed />
            <el-table-column v-for="sid in matrix.supplierIds" :key="sid" :label="matrix.supplierNames[sid]||''" width="100" align="right">
              <template #default="{row}">
                <span v-if="row.prices[sid]" :class="isMinInRow(row,sid)?'text-green font-bold':isMaxInRow(row,sid)?'text-red':''">
                  {{row.prices[sid]}}
                </span>
                <span v-else class="text-muted">--</span>
              </template>
            </el-table-column>
          </el-table>
          <div style="margin-top:8px;font-size:12px;color:#909399">
            <span class="text-green font-bold">■</span> 最低价 &nbsp;
            <span class="text-red">■</span> 最高价 &nbsp;
            <span class="text-muted">--</span> 无报价
          </div>
        </div>
        <el-empty v-else description="请选择价格矩阵模板" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { generatePlan, quickPrice, getMatrixTemplates, getMatrixData } from '@/api/procurement'
import { ElMessage } from 'element-plus'
const tab = ref('compare')
const reqId = ref(1)
const plan = ref({})
const planLoading = ref(false)
const searchKeyword = ref('')
const quickResults = ref([])
const quickLoading = ref(false)
const templates = ref([])
const selectedTemplate = ref(null)
const matrix = ref({})

const doPlan = async () => { planLoading.value=true; try { const r = await generatePlan(reqId.value); plan.value=r.data||{} } finally { planLoading.value=false } }
const doQuickSearch = async () => { if(!searchKeyword.value) return; quickLoading.value=true; try { const r = await quickPrice(searchKeyword.value); quickResults.value=r.data||[] } finally { quickLoading.value=false } }
const loadTemplates = async () => { const r = await getMatrixTemplates(); templates.value=r.data||[] }
const loadMatrix = async () => { if(!selectedTemplate.value) return; const r = await getMatrixData(selectedTemplate.value); matrix.value=r.data||{} }

const isLowest = (row, field) => {
  if(!quickResults.value.length) return false
  const min = Math.min(...quickResults.value.filter(r=>r[field]).map(r=>Number(r[field])))
  return Number(row[field])===min
}
const isMinInRow = (row, sid) => {
  const vals = Object.values(row.prices).filter(v=>v!=null).map(Number)
  return vals.length>0 && Number(row.prices[sid])===Math.min(...vals)
}
const isMaxInRow = (row, sid) => {
  const vals = Object.values(row.prices).filter(v=>v!=null).map(Number)
  return vals.length>1 && Number(row.prices[sid])===Math.max(...vals)
}
onMounted(loadTemplates)
</script>
<style scoped>
.stat-card{background:#fff;border-radius:8px;padding:16px;text-align:center}
.stat-value{font-size:24px;font-weight:700;color:#303133}
.stat-label{font-size:12px;color:#909399;margin-top:4px}
.text-green{color:#67c23a}
.text-red{color:#f56c6c}
.text-muted{color:#c0c4cc}
.font-bold{font-weight:700}
</style>
