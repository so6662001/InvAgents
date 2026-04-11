<template>
  <div class="page-container">
    <div class="section-title">请购单管理</div>

    <div class="filter-bar">
      <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px" @change="load">
        <el-option label="草稿" value="DRAFT" />
        <el-option label="待审核" value="PENDING" />
        <el-option label="已审核" value="APPROVED" />
        <el-option label="已驳回" value="REJECTED" />
      </el-select>
      <el-button type="primary" @click="$router.push('/replenish')">
        <el-icon><Plus /></el-icon>新建补货
      </el-button>
    </div>

    <el-table :data="list" stripe border v-loading="loading" size="small">
      <el-table-column prop="reqNo" label="请购单号" width="170" />
      <el-table-column prop="reqDate" label="日期" width="110" />
      <el-table-column prop="replenishMode" label="模式" width="80" align="center">
        <template #default="{ row }">
          {{ row.replenishMode === 'COEFFICIENT' ? '按系数' : '按吨位' }}
        </template>
      </el-table-column>
      <el-table-column prop="coefficient" label="系数" width="60" align="center" />
      <el-table-column prop="totalItems" label="规格数" width="70" align="center" />
      <el-table-column prop="totalPieces" label="总件数" width="70" align="center" />
      <el-table-column prop="totalWeight" label="总吨位" width="90" align="right">
        <template #default="{ row }">{{ row.totalWeight?.toFixed(1) }}</template>
      </el-table-column>
      <el-table-column prop="totalAmount" label="总金额" width="100" align="right">
        <template #default="{ row }">{{ fmtAmt(row.totalAmount) }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="180" align="center" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="viewDetail(row.id)">查看</el-button>
          <el-button v-if="row.status === 'DRAFT'" type="success" link size="small" @click="doSubmit(row.id)">提交</el-button>
          <el-button v-if="row.status === 'PENDING'" type="success" link size="small" @click="doApprove(row.id)">审核</el-button>
          <el-button v-if="row.status === 'PENDING'" type="danger" link size="small" @click="doReject(row.id)">驳回</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 详情弹窗 -->
    <el-dialog v-model="showDetail" :title="'请购单 ' + (detailData.reqNo || '')" width="90%" top="5vh">
      <el-descriptions :column="4" border size="small" style="margin-bottom: 16px">
        <el-descriptions-item label="单号">{{ detailData.reqNo }}</el-descriptions-item>
        <el-descriptions-item label="日期">{{ detailData.reqDate }}</el-descriptions-item>
        <el-descriptions-item label="模式">{{ detailData.replenishMode === 'COEFFICIENT' ? '按系数' : '按吨位' }}</el-descriptions-item>
        <el-descriptions-item label="系数">{{ detailData.coefficient }}</el-descriptions-item>
        <el-descriptions-item label="总件数">{{ detailData.totalPieces }}</el-descriptions-item>
        <el-descriptions-item label="总重量">{{ detailData.totalWeight?.toFixed(1) }} 吨</el-descriptions-item>
        <el-descriptions-item label="总金额">¥{{ fmtAmt(detailData.totalAmount) }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusType(detailData.status)" size="small">{{ statusText(detailData.status) }}</el-tag>
        </el-descriptions-item>
      </el-descriptions>

      <el-table :data="detailData.items || []" stripe border size="small" max-height="400">
        <el-table-column prop="productName" label="商品" min-width="150" show-overflow-tooltip />
        <el-table-column prop="spec" label="规格" width="100" />
        <el-table-column prop="producer" label="钢厂" width="80" />
        <el-table-column prop="urgencyLevel" label="级别" width="55" align="center">
          <template #default="{ row }">
            <span :class="'urgency-' + row.urgencyLevel">{{ row.urgencyLevel }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="pieces" label="件数" width="60" align="center" />
        <el-table-column prop="weight" label="重量(吨)" width="90" align="right">
          <template #default="{ row }">{{ row.weight?.toFixed(2) }}</template>
        </el-table-column>
        <el-table-column prop="estPrice" label="单价" width="80" align="right" />
        <el-table-column prop="estAmount" label="金额" width="90" align="right">
          <template #default="{ row }">{{ fmtAmt(row.estAmount) }}</template>
        </el-table-column>
        <el-table-column label="运输" width="70" align="center">
          <template #default="{ row }">
            {{ ({ RAIL: '火车', TRUCK: '汽运', SHIP: '船运' })[row.transportMode] || '' }}
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getRequisitionList, getRequisitionDetail, submitRequisition, approveRequisition, rejectRequisition } from '@/api/replenish'
import { ElMessage, ElMessageBox } from 'element-plus'

const query = ref({ status: '' })
const list = ref([])
const loading = ref(false)
const showDetail = ref(false)
const detailData = ref({})

const load = async () => {
  loading.value = true
  try {
    const params = {}
    if (query.value.status) params.status = query.value.status
    const res = await getRequisitionList(params)
    list.value = res.data || []
  } finally { loading.value = false }
}

const viewDetail = async (id) => {
  const res = await getRequisitionDetail(id)
  detailData.value = res.data || {}
  showDetail.value = true
}

const doSubmit = async (id) => { await submitRequisition(id); ElMessage.success('已提交'); load() }
const doApprove = async (id) => {
  try {
    await ElMessageBox.confirm('确认审核通过该请购单？', '审核确认', { type: 'warning' })
    await approveRequisition(id)
    ElMessage.success('已审核')
    load()
  } catch (e) { /* cancelled */ }
}
const doReject = async (id) => {
  try {
    await ElMessageBox.confirm('确认驳回该请购单？', '驳回确认', { type: 'warning' })
    await rejectRequisition(id)
    ElMessage.success('已驳回')
    load()
  } catch (e) { /* cancelled */ }
}

const statusType = (s) => ({ DRAFT: 'info', PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger', ORDERED: 'primary' }[s] || 'info')
const statusText = (s) => ({ DRAFT: '草稿', PENDING: '待审核', APPROVED: '已审核', REJECTED: '已驳回', ORDERED: '已转采购' }[s] || s)
const fmtAmt = (v) => { if (!v) return '0'; if (v >= 10000) return (v / 10000).toFixed(1) + '万'; return v.toFixed(0) }

onMounted(load)
</script>

<style scoped>
.urgency-A { color: #f56c6c; font-weight: 700; }
.urgency-B { color: #e6a23c; font-weight: 600; }
.urgency-C { color: #67c23a; }
</style>
