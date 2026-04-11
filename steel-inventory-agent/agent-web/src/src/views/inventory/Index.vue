<template>
  <div class="page-container">
    <div class="section-title">库存总览</div>

    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="搜索商品名称/编码" clearable style="width: 240px" @clear="search" @keyup.enter="search">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-select v-model="query.category" placeholder="品类" clearable style="width: 140px" @change="search">
        <el-option label="螺纹钢" value="螺纹钢" />
        <el-option label="线材" value="线材" />
        <el-option label="热轧卷板" value="热轧卷板" />
        <el-option label="冷轧卷板" value="冷轧卷板" />
        <el-option label="中厚板" value="中厚板" />
        <el-option label="型钢" value="型钢" />
        <el-option label="管材" value="管材" />
      </el-select>
      <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px" @change="search">
        <el-option label="正常" value="NORMAL" />
        <el-option label="积压" value="BACKLOG" />
        <el-option label="滞销" value="SLOW_MOVING" />
        <el-option label="缺货" value="SHORTAGE" />
      </el-select>
      <el-button type="primary" @click="search"><el-icon><Search /></el-icon>查询</el-button>
    </div>

    <el-table :data="list" stripe border style="width: 100%" v-loading="loading">
      <el-table-column prop="productCode" label="编码" width="100" />
      <el-table-column prop="productName" label="商品名称" min-width="180" show-overflow-tooltip />
      <el-table-column prop="category" label="品类" width="90" />
      <el-table-column prop="spec" label="规格" width="120" />
      <el-table-column prop="material" label="材质" width="100" />
      <el-table-column prop="totalQty" label="库存量" width="100" align="right">
        <template #default="{ row }">{{ row.totalQty?.toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="safetyQty" label="安全库存" width="100" align="right">
        <template #default="{ row }">{{ row.safetyQty?.toFixed(2) || '-' }}</template>
      </el-table-column>
      <el-table-column prop="maxStockAge" label="最大库龄" width="90" align="center">
        <template #default="{ row }">
          <span :class="row.maxStockAge >= 30 ? 'text-danger' : ''">{{ row.maxStockAge }}天</span>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="stockValue" label="金额" width="120" align="right">
        <template #default="{ row }">{{ row.stockValue?.toFixed(0) }}</template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && list.length === 0" description="暂无数据" />

    <div class="pagination-wrapper">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next"
        @size-change="search"
        @current-change="search"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getInventoryList } from '@/api/inventory'

const query = ref({ page: 1, size: 20, keyword: '', category: '', status: '' })
const list = ref([])
const total = ref(0)
const loading = ref(false)

const statusType = (s) => ({ NORMAL: 'success', BACKLOG: 'warning', SLOW_MOVING: 'danger', SHORTAGE: 'danger' }[s] || 'info')
const statusText = (s) => ({ NORMAL: '正常', BACKLOG: '积压', SLOW_MOVING: '滞销', SHORTAGE: '缺货' }[s] || s)

const search = async () => {
  loading.value = true
  try {
    const res = await getInventoryList(query.value)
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
