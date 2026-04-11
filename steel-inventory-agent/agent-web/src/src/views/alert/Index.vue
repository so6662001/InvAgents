<template>
  <div class="page-container">
    <div class="section-title">预警中心</div>

    <div class="filter-bar">
      <el-select v-model="query.type" placeholder="预警类型" clearable style="width: 130px" @change="load">
        <el-option label="积压" value="BACKLOG" />
        <el-option label="滞销" value="SLOW_MOVING" />
        <el-option label="缺货" value="SHORTAGE" />
      </el-select>
      <el-select v-model="query.handled" placeholder="处理状态" clearable style="width: 130px" @change="load">
        <el-option label="未处理" :value="0" />
        <el-option label="已处理" :value="1" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <el-button type="warning" @click="runCheckAction" :loading="checkLoading">
        <el-icon><Refresh /></el-icon>执行检测
      </el-button>
    </div>

    <el-table :data="list" stripe border v-loading="loading">
      <el-table-column prop="createTime" label="时间" width="160" />
      <el-table-column prop="alertType" label="类型" width="80" align="center">
        <template #default="{ row }">
          <el-tag :type="typeTag(row.alertType)" size="small">{{ typeText(row.alertType) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="alertLevel" label="等级" width="80" align="center">
        <template #default="{ row }">
          <el-tag :type="levelTag(row.alertLevel)" size="small" effect="dark">
            {{ row.alertLevel }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="productName" label="商品" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">{{ row.productName }} {{ row.spec }}</template>
      </el-table-column>
      <el-table-column prop="currentQty" label="当前库存" width="100" align="right">
        <template #default="{ row }">{{ row.currentQty?.toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="safetyQty" label="安全库存" width="100" align="right">
        <template #default="{ row }">{{ row.safetyQty?.toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="message" label="预警内容" min-width="250" show-overflow-tooltip />
      <el-table-column prop="suggestion" label="建议操作" min-width="200" show-overflow-tooltip />
      <el-table-column label="操作" width="90" align="center" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="row.handled === 0"
            type="primary" link size="small"
            @click="handleOne(row.id)"
          >处理</el-button>
          <el-tag v-else type="success" size="small">已处理</el-tag>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && list.length === 0" description="暂无预警记录" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getAlertList, runCheck, handleAlert } from '@/api/inventory'
import { ElMessage } from 'element-plus'

const query = ref({ type: '', handled: null })
const list = ref([])
const loading = ref(false)
const checkLoading = ref(false)

const typeText = (t) => ({ BACKLOG: '积压', SLOW_MOVING: '滞销', SHORTAGE: '缺货' }[t] || t)
const typeTag = (t) => ({ BACKLOG: 'warning', SLOW_MOVING: 'info', SHORTAGE: 'danger' }[t] || 'info')
const levelTag = (l) => ({ CRITICAL: 'danger', WARN: 'warning', INFO: 'info' }[l] || 'info')

const load = async () => {
  loading.value = true
  try {
    const params = { ...query.value }
    if (params.handled === null) delete params.handled
    const res = await getAlertList(params)
    list.value = res.data || []
  } finally { loading.value = false }
}

const handleOne = async (id) => {
  await handleAlert(id)
  ElMessage.success('已处理')
  load()
}

const runCheckAction = async () => {
  checkLoading.value = true
  try {
    const res = await runCheck()
    ElMessage.success(`检测完成，生成${res.data}条预警`)
    load()
  } finally { checkLoading.value = false }
}

onMounted(load)
</script>
