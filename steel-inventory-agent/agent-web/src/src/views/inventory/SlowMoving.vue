<template>
  <div class="page-container">
    <div class="section-title">滞销库存管理</div>
    <el-alert type="info" :closable="false" style="margin-bottom: 16px">
      高于安全库存量的商品属于滞销库存，需关注消耗速度。
    </el-alert>

    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="搜索商品" clearable style="width: 220px" @keyup.enter="search" />
      <el-button type="primary" @click="search">查询</el-button>
    </div>

    <el-table :data="list" stripe border v-loading="loading">
      <el-table-column prop="productName" label="商品名称" min-width="180" show-overflow-tooltip />
      <el-table-column prop="spec" label="规格" width="120" />
      <el-table-column prop="totalQty" label="当前库存" width="100" align="right">
        <template #default="{ row }">{{ row.totalQty?.toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="safetyQty" label="安全库存" width="100" align="right">
        <template #default="{ row }">{{ row.safetyQty?.toFixed(2) || '-' }}</template>
      </el-table-column>
      <el-table-column prop="deviationRate" label="超标倍数" width="100" align="center">
        <template #default="{ row }">
          <el-tag type="warning" size="small">{{ row.deviationRate?.toFixed(1) }}x</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="stockValue" label="库存金额" width="120" align="right">
        <template #default="{ row }">¥{{ row.stockValue?.toFixed(0) }}</template>
      </el-table-column>
      <el-table-column label="建议" min-width="200">
        <template #default="{ row }">
          <span v-if="row.deviationRate > 2" class="text-danger">严重滞销，建议降价促销</span>
          <span v-else class="text-warning">库存偏高，建议减少采购</span>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && list.length === 0" description="暂无滞销库存" />

    <div class="pagination-wrapper">
      <el-pagination v-model:current-page="query.page" :total="total" layout="total, prev, pager, next" @current-change="search" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getSlowMovingList } from '@/api/inventory'

const query = ref({ page: 1, size: 20, keyword: '' })
const list = ref([])
const total = ref(0)
const loading = ref(false)

const search = async () => {
  loading.value = true
  try {
    const res = await getSlowMovingList(query.value)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally { loading.value = false }
}

onMounted(search)
</script>

<style scoped>
.text-warning { color: #e6a23c; }
.text-danger { color: #f56c6c; font-weight: 600; }
.pagination-wrapper { margin-top: 16px; display: flex; justify-content: flex-end; }
</style>
