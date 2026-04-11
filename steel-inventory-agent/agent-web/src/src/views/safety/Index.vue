<template>
  <div class="page-container">
    <div class="section-title">安全库存管理</div>

    <el-alert type="info" :closable="false" style="margin-bottom: 16px">
      系统根据钢铁行业特性（季节因素、品类波动、采购提前期等）自动计算标准安全库存。
      采购员可通过调整系数来设定实际安全库存 = 标准安全库存 × 系数。
    </el-alert>

    <div class="filter-bar">
      <el-input v-model="keyword" placeholder="搜索商品" clearable style="width: 220px" @keyup.enter="load" />
      <el-select v-model="category" placeholder="品类" clearable style="width: 130px" @change="load">
        <el-option label="螺纹钢" value="螺纹钢" />
        <el-option label="线材" value="线材" />
        <el-option label="热轧卷板" value="热轧卷板" />
        <el-option label="冷轧卷板" value="冷轧卷板" />
        <el-option label="中厚板" value="中厚板" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <el-button type="success" @click="calculate" :loading="calcLoading">
        <el-icon><Refresh /></el-icon>重新计算
      </el-button>
    </div>

    <el-table :data="list" stripe border v-loading="loading">
      <el-table-column prop="productCode" label="编码" width="90" />
      <el-table-column prop="productName" label="商品名称" min-width="180" show-overflow-tooltip />
      <el-table-column prop="category" label="品类" width="80" />
      <el-table-column prop="spec" label="规格" width="110" />
      <el-table-column prop="standardQty" label="标准安全库存" width="120" align="right">
        <template #default="{ row }">{{ row.standardQty?.toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="系数" width="130" align="center">
        <template #default="{ row }">
          <el-input-number
            v-model="row.editCoefficient"
            :min="0.5" :max="3.0" :step="0.1" :precision="1"
            size="small" controls-position="right"
            @change="(val) => onCoefficientChange(row, val)"
          />
        </template>
      </el-table-column>
      <el-table-column prop="actualQty" label="实际安全库存" width="120" align="right">
        <template #default="{ row }">
          <span class="text-primary">{{ row.actualQty?.toFixed(2) }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="reorderPoint" label="再订货点" width="100" align="right">
        <template #default="{ row }">{{ row.reorderPoint?.toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="maxQty" label="最大库存" width="100" align="right">
        <template #default="{ row }">{{ row.maxQty?.toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="algorithmVersion" label="算法版本" width="100" align="center" />
      <el-table-column prop="periodRange" label="有效期" width="190" />
    </el-table>
    <el-empty v-if="!loading && list.length === 0" description="暂无安全库存数据，请先执行计算" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getSafetyStockList, calculateSafetyStock, updateCoefficient } from '@/api/inventory'
import { ElMessage } from 'element-plus'

const list = ref([])
const keyword = ref('')
const category = ref('')
const loading = ref(false)
const calcLoading = ref(false)

const load = async () => {
  loading.value = true
  try {
    const res = await getSafetyStockList({ keyword: keyword.value, category: category.value })
    list.value = (res.data || []).map(item => ({
      ...item,
      editCoefficient: item.coefficient ? Number(item.coefficient) : 1.0
    }))
  } finally { loading.value = false }
}

const calculate = async () => {
  calcLoading.value = true
  try {
    const res = await calculateSafetyStock()
    ElMessage.success(`安全库存计算完成，更新${res.data}个商品`)
    load()
  } finally { calcLoading.value = false }
}

const onCoefficientChange = async (row, val) => {
  try {
    await updateCoefficient({
      productId: row.productId,
      coefficient: val,
      reason: '手动调整'
    })
    ElMessage.success('系数更新成功')
    load()
  } catch (e) { row.editCoefficient = row.coefficient ? Number(row.coefficient) : 1.0 }
}

onMounted(load)
</script>

<style scoped>
.text-primary { color: #409eff; font-weight: 600; }
</style>
