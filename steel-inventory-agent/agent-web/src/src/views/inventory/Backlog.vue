<template>
  <div class="page-container">
    <div class="section-title">积压库存管理</div>
    <el-alert type="warning" :closable="false" style="margin-bottom: 16px">
      库龄超过30天的库存为积压库存，建议优先销售或适当降价处理。
    </el-alert>

    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="搜索商品" clearable style="width: 220px" @keyup.enter="search" />
      <el-select v-model="query.category" placeholder="品类" clearable style="width: 130px" @change="search">
        <el-option label="螺纹钢" value="螺纹钢" />
        <el-option label="线材" value="线材" />
        <el-option label="热轧卷板" value="热轧卷板" />
        <el-option label="中厚板" value="中厚板" />
      </el-select>
      <el-button type="primary" @click="search">查询</el-button>
    </div>

    <el-table :data="list" stripe border v-loading="loading">
      <el-table-column prop="productName" label="商品名称" min-width="180" show-overflow-tooltip />
      <el-table-column prop="spec" label="规格" width="120" />
      <el-table-column prop="material" label="材质" width="100" />
      <el-table-column prop="totalQty" label="积压数量" width="100" align="right">
        <template #default="{ row }">
          <span class="text-warning">{{ row.totalQty?.toFixed(2) }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="maxStockAge" label="最大库龄" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="row.maxStockAge >= 60 ? 'danger' : 'warning'" size="small">
            {{ row.maxStockAge }}天
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="stockValue" label="积压金额" width="120" align="right">
        <template #default="{ row }">¥{{ row.stockValue?.toFixed(0) }}</template>
      </el-table-column>
      <el-table-column label="建议" width="200">
        <template #default="{ row }">
          <span v-if="row.maxStockAge >= 60" class="text-danger">建议降价5-10%清仓</span>
          <span v-else class="text-warning">建议优先销售</span>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && list.length === 0" description="暂无积压库存" />

    <div class="pagination-wrapper">
      <el-pagination v-model:current-page="query.page" :total="total" layout="total, prev, pager, next" @current-change="search" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getBacklogList } from '@/api/inventory'

const query = ref({ page: 1, size: 20, keyword: '', category: '' })
const list = ref([])
const total = ref(0)
const loading = ref(false)

const search = async () => {
  loading.value = true
  try {
    const res = await getBacklogList(query.value)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally { loading.value = false }
}

onMounted(search)
</script>

<style scoped>
.text-warning { color: #e6a23c; font-weight: 600; }
.text-danger { color: #f56c6c; font-weight: 600; }
.pagination-wrapper { margin-top: 16px; display: flex; justify-content: flex-end; }
</style>
