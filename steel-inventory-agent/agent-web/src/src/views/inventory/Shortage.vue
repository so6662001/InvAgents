<template>
  <div class="page-container">
    <div class="section-title">缺货商品管理</div>
    <el-alert type="error" :closable="false" style="margin-bottom: 16px">
      低于安全库存量的商品需紧急补货，避免影响客户交付。
    </el-alert>

    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="搜索商品" clearable style="width: 220px" @keyup.enter="search" />
      <el-button type="primary" @click="search">查询</el-button>
    </div>

    <el-table :data="list" stripe border v-loading="loading">
      <el-table-column prop="productName" label="商品名称" min-width="180" show-overflow-tooltip />
      <el-table-column prop="spec" label="规格" width="120" />
      <el-table-column prop="material" label="材质" width="100" />
      <el-table-column prop="totalQty" label="当前库存" width="100" align="right">
        <template #default="{ row }">
          <span class="text-danger">{{ row.totalQty?.toFixed(2) }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="safetyQty" label="安全库存" width="100" align="right">
        <template #default="{ row }">{{ row.safetyQty?.toFixed(2) || '-' }}</template>
      </el-table-column>
      <el-table-column label="缺口量" width="100" align="right">
        <template #default="{ row }">
          <span class="text-danger">
            {{ row.safetyQty ? (row.safetyQty - (row.totalQty || 0)).toFixed(2) : '-' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="紧急程度" width="100" align="center">
        <template #default="{ row }">
          <el-tag v-if="!row.totalQty || row.totalQty <= 0" type="danger" size="small">零库存</el-tag>
          <el-tag v-else-if="row.deviationRate < 0.5" type="danger" size="small">严重</el-tag>
          <el-tag v-else type="warning" size="small">一般</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="建议" min-width="200">
        <template #default>
          <span class="text-danger">建议立即采购补货</span>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && list.length === 0" description="暂无缺货商品" />

    <div class="pagination-wrapper">
      <el-pagination v-model:current-page="query.page" :total="total" layout="total, prev, pager, next" @current-change="search" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getShortageList } from '@/api/inventory'

const query = ref({ page: 1, size: 20, keyword: '' })
const list = ref([])
const total = ref(0)
const loading = ref(false)

const search = async () => {
  loading.value = true
  try {
    const res = await getShortageList(query.value)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally { loading.value = false }
}

onMounted(search)
</script>

<style scoped>
.text-danger { color: #f56c6c; font-weight: 600; }
.pagination-wrapper { margin-top: 16px; display: flex; justify-content: flex-end; }
</style>
