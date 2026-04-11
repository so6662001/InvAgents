<template>
  <div class="page-container">
    <div class="section-title">市场报价管理</div>

    <el-tabs v-model="activeTab">
      <!-- 手动录入 -->
      <el-tab-pane label="手动录入" name="input">
        <el-card shadow="hover">
          <el-form :model="inputForm" label-width="80px" style="max-width: 500px">
            <el-form-item label="报价日期">
              <el-date-picker v-model="inputForm.priceDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width: 100%" />
            </el-form-item>
            <el-form-item label="品类">
              <el-select v-model="inputForm.category" placeholder="选择品类" style="width: 100%">
                <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
              </el-select>
            </el-form-item>
            <el-form-item label="规格"><el-input v-model="inputForm.spec" placeholder="如 Φ16-25" /></el-form-item>
            <el-form-item label="材质"><el-input v-model="inputForm.material" placeholder="如 HRB400E" /></el-form-item>
            <el-form-item label="地区"><el-input v-model="inputForm.region" placeholder="如 上海" /></el-form-item>
            <el-form-item label="报价(元/吨)">
              <el-input-number v-model="inputForm.price" :min="0" :step="10" style="width: 100%" />
            </el-form-item>
            <el-form-item label="涨跌(元)">
              <el-input-number v-model="inputForm.priceChange" :step="10" style="width: 100%" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="submitSingle" :loading="submitting">提交</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-tab-pane>

      <!-- 批量录入 -->
      <el-tab-pane label="批量录入" name="batch">
        <el-card shadow="hover">
          <el-alert type="info" :closable="false" style="margin-bottom: 16px">
            快捷批量录入：选择日期和地区后，输入各品类报价即可一键提交。
          </el-alert>
          <el-form label-width="80px" style="max-width: 500px">
            <el-form-item label="报价日期">
              <el-date-picker v-model="batchDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
            <el-form-item label="地区"><el-input v-model="batchRegion" placeholder="上海" /></el-form-item>
          </el-form>
          <el-table :data="batchRows" border size="small" style="margin-bottom: 16px">
            <el-table-column prop="category" label="品类" width="120" />
            <el-table-column prop="spec" label="规格" width="120">
              <template #default="{ row }"><el-input v-model="row.spec" size="small" /></template>
            </el-table-column>
            <el-table-column label="报价(元/吨)" width="150">
              <template #default="{ row }"><el-input-number v-model="row.price" :min="0" :step="10" size="small" controls-position="right" /></template>
            </el-table-column>
            <el-table-column label="涨跌(元)" width="130">
              <template #default="{ row }"><el-input-number v-model="row.priceChange" :step="10" size="small" controls-position="right" /></template>
            </el-table-column>
          </el-table>
          <el-button type="primary" @click="submitBatch" :loading="submitting">批量提交</el-button>
        </el-card>
      </el-tab-pane>

      <!-- 历史记录 -->
      <el-tab-pane label="历史记录" name="history">
        <div class="filter-bar">
          <el-select v-model="query.category" placeholder="品类" clearable style="width: 120px" @change="loadHistory">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
          <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始" end-placeholder="结束" style="width: 260px" @change="loadHistory" />
          <el-button type="primary" @click="loadHistory">查询</el-button>
        </div>
        <el-table :data="historyList" stripe border size="small" v-loading="loading">
          <el-table-column prop="priceDate" label="日期" width="110" />
          <el-table-column prop="category" label="品类" width="100" />
          <el-table-column prop="spec" label="规格" width="110" />
          <el-table-column prop="material" label="材质" width="90" />
          <el-table-column prop="region" label="地区" width="80" />
          <el-table-column prop="price" label="报价(元/吨)" width="110" align="right" />
          <el-table-column prop="priceChange" label="涨跌" width="80" align="right">
            <template #default="{ row }">
              <span :style="{ color: row.priceChange > 0 ? '#f56c6c' : row.priceChange < 0 ? '#67c23a' : '#909399' }">
                {{ row.priceChange > 0 ? '+' : '' }}{{ row.priceChange }}
              </span>
            </template>
          </el-table-column>
          <el-table-column prop="dataSource" label="来源" width="80" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.dataSource === 'manual' ? 'info' : 'success'">
                {{ row.dataSource === 'manual' ? '手动' : 'API' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="70" align="center">
            <template #default="{ row }">
              <el-button type="danger" link size="small" @click="doDelete(row.id)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div style="margin-top: 12px; display: flex; justify-content: flex-end">
          <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
            layout="total, prev, pager, next" @current-change="loadHistory" />
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getMarketPriceList, addMarketPrice, addMarketPriceBatch, deleteMarketPrice } from '@/api/manage'
import { ElMessage, ElMessageBox } from 'element-plus'

const categories = ['螺纹钢', '线材', '热轧卷板', '冷轧卷板', '中厚板', '型钢', '管材', '不锈钢']
const activeTab = ref('input')
const submitting = ref(false)
const loading = ref(false)

const today = new Date().toISOString().slice(0, 10)
const inputForm = ref({ priceDate: today, category: '螺纹钢', spec: '', material: '', region: '上海', price: 0, priceChange: 0 })

const batchDate = ref(today)
const batchRegion = ref('上海')
const batchRows = ref(categories.map(c => ({ category: c, spec: '', price: 0, priceChange: 0 })))

const query = ref({ page: 1, size: 20, category: '' })
const dateRange = ref(null)
const historyList = ref([])
const total = ref(0)

const submitSingle = async () => {
  if (!inputForm.value.price) return ElMessage.warning('请输入报价')
  submitting.value = true
  try {
    await addMarketPrice(inputForm.value)
    ElMessage.success('录入成功')
    inputForm.value.price = 0
    inputForm.value.priceChange = 0
  } finally { submitting.value = false }
}

const submitBatch = async () => {
  const items = batchRows.value.filter(r => r.price > 0).map(r => ({
    priceDate: batchDate.value, category: r.category, spec: r.spec,
    region: batchRegion.value, price: r.price, priceChange: r.priceChange
  }))
  if (!items.length) return ElMessage.warning('请至少输入一个品类的报价')
  submitting.value = true
  try {
    const res = await addMarketPriceBatch(items)
    ElMessage.success(`批量录入${res.data}条成功`)
  } finally { submitting.value = false }
}

const loadHistory = async () => {
  loading.value = true
  try {
    const params = { page: query.value.page, size: query.value.size }
    if (query.value.category) params.category = query.value.category
    if (dateRange.value && dateRange.value[0]) { params.startDate = dateRange.value[0]; params.endDate = dateRange.value[1] }
    const res = await getMarketPriceList(params)
    historyList.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally { loading.value = false }
}

const doDelete = async (id) => {
  await ElMessageBox.confirm('确认删除？', '提示', { type: 'warning' })
  await deleteMarketPrice(id)
  ElMessage.success('已删除')
  loadHistory()
}

onMounted(() => { if (activeTab.value === 'history') loadHistory() })
</script>
