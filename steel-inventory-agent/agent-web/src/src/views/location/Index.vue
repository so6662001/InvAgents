<template>
  <div class="page-container">
    <div class="section-title">库位优化建议</div>

    <el-alert type="success" :closable="false" style="margin-bottom: 16px">
      系统根据出货频率、提货量、安全库存等因素，为每个规格推荐最佳库位。
      A区靠近出货口（高频品种），B区中间区域，C区远端（低频品种）。
    </el-alert>

    <div class="filter-bar">
      <el-button type="primary" @click="optimize" :loading="optLoading">
        <el-icon><Refresh /></el-icon>重新优化
      </el-button>
    </div>

    <el-table :data="list" stripe border v-loading="loading">
      <el-table-column prop="productName" label="商品名称" min-width="180" show-overflow-tooltip />
      <el-table-column prop="spec" label="规格" width="110" />
      <el-table-column prop="suggestedZone" label="建议区域" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="zoneType(row.suggestedZone)" size="small">{{ row.suggestedZone }}区</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="suggestedLocation" label="建议库位" width="110" />
      <el-table-column prop="score" label="推荐评分" width="90" align="center">
        <template #default="{ row }">
          <el-rate v-model="row.starScore" disabled :max="5" size="small" />
        </template>
      </el-table-column>
      <el-table-column prop="dailyOrderCount" label="日均提单" width="90" align="right">
        <template #default="{ row }">{{ row.dailyOrderCount?.toFixed(1) }}</template>
      </el-table-column>
      <el-table-column prop="dailyShipmentQty" label="日均出货(吨)" width="110" align="right">
        <template #default="{ row }">{{ row.dailyShipmentQty?.toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="reason" label="建议理由" min-width="300" show-overflow-tooltip />
    </el-table>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getLocationSuggestions, optimizeLocations } from '@/api/inventory'
import { ElMessage } from 'element-plus'

const list = ref([])
const loading = ref(false)
const optLoading = ref(false)

const zoneType = (z) => ({ A: 'danger', B: 'warning', C: 'info' }[z] || 'info')

const load = async () => {
  loading.value = true
  try {
    const res = await getLocationSuggestions()
    list.value = (res.data || []).map(item => ({
      ...item,
      starScore: Math.min(5, Math.max(1, Math.round((item.score || 0) * 5)))
    }))
  } finally { loading.value = false }
}

const optimize = async () => {
  optLoading.value = true
  try {
    const res = await optimizeLocations()
    ElMessage.success(`库位优化完成，生成${res.data}条建议`)
    load()
  } finally { optLoading.value = false }
}

onMounted(load)
</script>
