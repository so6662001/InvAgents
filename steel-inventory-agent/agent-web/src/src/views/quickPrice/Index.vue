<template>
  <div class="page-container">
    <div class="section-title">单规格快速查价</div>

    <el-card shadow="hover" style="margin-bottom:16px">
      <div style="display:flex;gap:12px;align-items:center;flex-wrap:wrap">
        <el-input v-model="keyword" placeholder="输入规格关键字，如：20×20 / Φ16 / Q235B" clearable style="flex:1;min-width:200px;font-size:16px" @keyup.enter="search" size="large">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" size="large" @click="search" :loading="loading">查价</el-button>
      </div>
    </el-card>

    <template v-if="results.length">
      <el-alert v-if="bestSupplier" type="success" :closable="false" style="margin-bottom:16px">
        推荐：<b>{{bestSupplier.supplierName}}</b>（现款价最低 {{bestSupplier.basePrice}} 元/吨，库存 {{bestSupplier.availableQty?.toFixed(1)}} 吨）
      </el-alert>

      <el-table :data="results" stripe border size="small">
        <el-table-column prop="supplierName" label="供应商" min-width="140">
          <template #default="{row}">
            <span :class="row===bestSupplier?'best-tag':''">{{row.supplierName}}</span>
            <el-tag v-if="row===bestSupplier" type="success" size="small" style="margin-left:6px">最低</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="category" label="品类" width="80" />
        <el-table-column prop="spec" label="规格" width="110" />
        <el-table-column prop="material" label="材质" width="80" />
        <el-table-column prop="basePrice" label="现款价" width="100" align="right">
          <template #default="{row}"><b :class="row===bestSupplier?'text-green':''" style="font-size:15px">{{row.basePrice}}</b></template>
        </el-table-column>
        <el-table-column prop="acceptancePrice" label="承兑价" width="90" align="right" />
        <el-table-column prop="creditPrice" label="赊销价" width="90" align="right" />
        <el-table-column prop="processingFee" label="加工费" width="80" align="right">
          <template #default="{row}"><span v-if="row.processingFee>0" style="color:#e6a23c">+{{row.processingFee}}</span><span v-else class="text-muted">0</span></template>
        </el-table-column>
        <el-table-column prop="availableQty" label="库存(吨)" width="90" align="right">
          <template #default="{row}">
            <span :class="row.availableQty>0?'text-green':'text-red'">{{row.availableQty?.toFixed(1)||'0'}}</span>
          </template>
        </el-table-column>
        <el-table-column prop="settlement" label="默认结算" width="100" />
      </el-table>
    </template>

    <el-empty v-if="searched && !loading && results.length===0" description="未找到匹配的供应商报价，请检查关键字或录入报价数据" />

    <el-card v-if="!searched" shadow="never" style="margin-top:20px;text-align:center;color:#909399">
      <el-icon size="48" style="margin-bottom:12px;color:#dcdfe6"><Search /></el-icon>
      <div>输入规格关键字开始查价</div>
      <div style="font-size:12px;margin-top:8px">支持模糊搜索：品类、规格、材质均可匹配</div>
    </el-card>
  </div>
</template>
<script setup>
import { ref, computed } from 'vue'
import { quickPrice } from '@/api/procurement'
const keyword = ref('')
const results = ref([])
const loading = ref(false)
const searched = ref(false)

const bestSupplier = computed(() => {
  if (!results.value.length) return null
  const withStock = results.value.filter(r => r.availableQty > 0 && r.basePrice > 0)
  if (!withStock.length) return null
  return withStock.reduce((a, b) => Number(a.basePrice) <= Number(b.basePrice) ? a : b)
})

const search = async () => {
  if (!keyword.value.trim()) return
  loading.value = true
  searched.value = true
  try {
    const r = await quickPrice(keyword.value)
    results.value = r.data || []
  } finally { loading.value = false }
}
</script>
<style scoped>
.best-tag { font-weight: 700; }
.text-green { color: #67c23a; font-weight: 600; }
.text-red { color: #f56c6c; }
.text-muted { color: #c0c4cc; }
</style>
