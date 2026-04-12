<template>
  <div class="page-container">
    <div class="section-title">ERP数据同步</div>

    <!-- 同步操作 -->
    <el-card shadow="hover" style="margin-bottom: 16px">
      <template #header><span>手动同步</span></template>
      <el-alert type="info" :closable="false" style="margin-bottom: 16px">
        系统每日凌晨0:30自动全量同步，每2小时自动增量同步销售/采购单据。如需立即同步，请点击下方按钮。
      </el-alert>
      <div class="sync-actions">
        <div class="sync-card">
          <div class="sync-title">全量同步</div>
          <div class="sync-desc">同步商品+库存+近N天销售/采购单据</div>
          <el-input-number v-model="fullDays" :min="1" :max="365" size="small" style="width: 120px; margin-bottom: 8px" />
          <span style="font-size: 12px; color: #909399; margin-left: 4px">天</span>
          <br />
          <el-button type="primary" @click="doFullSync" :loading="fullLoading" style="margin-top: 8px">
            开始全量同步
          </el-button>
        </div>
        <div class="sync-card">
          <div class="sync-title">增量同步</div>
          <div class="sync-desc">仅同步最近变更的销售/采购单据</div>
          <el-input-number v-model="incHours" :min="1" :max="168" size="small" style="width: 120px; margin-bottom: 8px" />
          <span style="font-size: 12px; color: #909399; margin-left: 4px">小时</span>
          <br />
          <el-button type="success" @click="doIncrementalSync" :loading="incLoading" style="margin-top: 8px">
            开始增量同步
          </el-button>
        </div>
        <div class="sync-card">
          <div class="sync-title">单项同步</div>
          <div class="sync-desc">仅同步商品或库存数据</div>
          <el-button @click="doSyncProducts" :loading="prodLoading" size="small" style="margin-top: 8px">
            同步商品
          </el-button>
          <el-button @click="doSyncInventory" :loading="invLoading" size="small" style="margin-top: 8px">
            同步库存
          </el-button>
        </div>
      </div>
    </el-card>

    <!-- 同步结果 -->
    <el-card v-if="syncResult" shadow="hover" style="margin-bottom: 16px">
      <template #header><span>同步结果</span></template>
      <div v-for="(log, key) in syncResult" :key="key" class="result-row">
        <el-tag :type="statusType(log.status)" size="small">{{ log.status }}</el-tag>
        <span class="result-type">{{ dataTypeLabel(log.dataType) }}</span>
        <span>总{{ log.totalCount }}条</span>
        <span class="text-success">成功{{ log.successCount }}</span>
        <span v-if="log.failCount > 0" class="text-danger">失败{{ log.failCount }}</span>
        <span v-if="log.skipCount > 0" class="text-muted">跳过{{ log.skipCount }}</span>
      </div>
    </el-card>

    <!-- 同步日志 -->
    <el-card shadow="hover">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span>同步日志</span>
          <el-button type="primary" link @click="loadLogs">刷新</el-button>
        </div>
      </template>
      <el-table :data="logs" stripe border size="small" v-loading="logLoading">
        <el-table-column prop="createTime" label="时间" width="160" />
        <el-table-column prop="syncType" label="类型" width="80" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.syncType === 'FULL' ? 'primary' : 'info'">
              {{ row.syncType === 'FULL' ? '全量' : '增量' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="dataType" label="数据" width="80" align="center">
          <template #default="{ row }">{{ dataTypeLabel(row.dataType) }}</template>
        </el-table-column>
        <el-table-column prop="erpType" label="ERP" width="80" align="center" />
        <el-table-column prop="status" label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="totalCount" label="总数" width="60" align="center" />
        <el-table-column prop="successCount" label="成功" width="60" align="center" />
        <el-table-column prop="failCount" label="失败" width="60" align="center">
          <template #default="{ row }">
            <span :class="row.failCount > 0 ? 'text-danger' : ''">{{ row.failCount }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="skipCount" label="跳过" width="60" align="center" />
        <el-table-column prop="errorDetail" label="错误信息" min-width="200" show-overflow-tooltip />
      </el-table>
      <el-empty v-if="!logLoading && logs.length === 0" description="暂无同步日志" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { fullSync, incrementalSync, syncProducts, syncInventory, getSyncLogs } from '@/api/sync'
import { ElMessage } from 'element-plus'

const fullDays = ref(30)
const incHours = ref(48)
const fullLoading = ref(false)
const incLoading = ref(false)
const prodLoading = ref(false)
const invLoading = ref(false)
const logLoading = ref(false)
const syncResult = ref(null)
const logs = ref([])

const doFullSync = async () => {
  fullLoading.value = true
  try {
    const res = await fullSync(fullDays.value)
    syncResult.value = res.data
    ElMessage.success('全量同步完成')
    loadLogs()
  } catch (e) { /* interceptor handles */ }
  finally { fullLoading.value = false }
}

const doIncrementalSync = async () => {
  incLoading.value = true
  try {
    const res = await incrementalSync(incHours.value)
    syncResult.value = res.data
    ElMessage.success('增量同步完成')
    loadLogs()
  } finally { incLoading.value = false }
}

const doSyncProducts = async () => {
  prodLoading.value = true
  try {
    const res = await syncProducts()
    syncResult.value = { PRODUCT: res.data }
    ElMessage.success('商品同步完成')
    loadLogs()
  } finally { prodLoading.value = false }
}

const doSyncInventory = async () => {
  invLoading.value = true
  try {
    const res = await syncInventory()
    syncResult.value = { STOCK: res.data }
    ElMessage.success('库存同步完成')
    loadLogs()
  } finally { invLoading.value = false }
}

const loadLogs = async () => {
  logLoading.value = true
  try {
    const res = await getSyncLogs(50)
    logs.value = res.data || []
  } finally { logLoading.value = false }
}

const dataTypeLabel = (t) => ({ PRODUCT: '商品', STOCK: '库存', SALES: '销售', PURCHASE: '采购' }[t] || t)
const statusType = (s) => ({ SUCCESS: 'success', PARTIAL: 'warning', FAIL: 'danger', RUNNING: 'primary' }[s] || 'info')
const statusLabel = (s) => ({ SUCCESS: '成功', PARTIAL: '部分成功', FAIL: '失败', RUNNING: '运行中' }[s] || s)

onMounted(loadLogs)
</script>

<style lang="scss" scoped>
.sync-actions { display: flex; gap: 16px; flex-wrap: wrap; }
@media (max-width: 768px) {
  .sync-card { min-width: 100%; }
  .result-row { flex-wrap: wrap; gap: 6px; }
}
.sync-card {
  flex: 1; min-width: 200px; padding: 16px; background: #f5f7fa; border-radius: 8px;
  .sync-title { font-size: 15px; font-weight: 600; margin-bottom: 6px; }
  .sync-desc { font-size: 12px; color: #909399; margin-bottom: 12px; }
}
.result-row {
  display: flex; align-items: center; gap: 12px; padding: 8px 0; border-bottom: 1px solid #f2f2f2;
  .result-type { font-weight: 600; }
}
.text-success { color: #67c23a; }
.text-danger { color: #f56c6c; font-weight: 600; }
.text-muted { color: #909399; }
</style>
