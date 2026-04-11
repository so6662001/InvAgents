<template>
  <div class="page-container">
    <div class="section-title">运输路线配置</div>

    <div class="filter-bar">
      <el-input v-model="query.producer" placeholder="搜索钢厂" clearable style="width: 180px" @keyup.enter="load" />
      <el-select v-model="query.transportMode" placeholder="运输方式" clearable style="width: 120px" @change="load">
        <el-option label="火车(车皮)" value="RAIL" /><el-option label="汽运" value="TRUCK" /><el-option label="船运" value="SHIP" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <el-button type="success" @click="openForm()"><el-icon><Plus /></el-icon>新增路线</el-button>
    </div>

    <el-table :data="list" stripe border size="small" v-loading="loading">
      <el-table-column prop="producer" label="钢厂" width="120" />
      <el-table-column prop="category" label="品类" width="100">
        <template #default="{ row }">{{ row.category || '(全部)' }}</template>
      </el-table-column>
      <el-table-column prop="warehouseCode" label="目的仓库" width="100" />
      <el-table-column prop="transportMode" label="运输方式" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="modeType(row.transportMode)" size="small">{{ modeLabel(row.transportMode) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="fullLoadWeight" label="满载(吨)" width="90" align="right" />
      <el-table-column prop="minLoadWeight" label="最小起运(吨)" width="110" align="right" />
      <el-table-column prop="estTransitDays" label="运输天数" width="90" align="center" />
      <el-table-column prop="freightPerTon" label="运费(元/吨)" width="100" align="right" />
      <el-table-column prop="fixedFreight" label="固定运费(元)" width="110" align="right" />
      <el-table-column prop="priority" label="优先级" width="70" align="center" />
      <el-table-column prop="enabled" label="状态" width="70" align="center">
        <template #default="{ row }">
          <el-tag :type="row.enabled === 1 ? 'success' : 'info'" size="small">{{ row.enabled === 1 ? '启用' : '禁用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" align="center" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="openForm(row)">编辑</el-button>
          <el-button type="danger" link size="small" @click="doDelete(row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="showForm" :title="editingId ? '编辑运输路线' : '新增运输路线'" width="520px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="钢厂"><el-input v-model="form.producer" placeholder="如 沙钢" /></el-form-item>
        <el-form-item label="品类">
          <el-select v-model="form.category" placeholder="不选=全品类通用" clearable style="width: 100%">
            <el-option label="螺纹钢" value="螺纹钢" /><el-option label="线材" value="线材" />
            <el-option label="热轧卷板" value="热轧卷板" /><el-option label="中厚板" value="中厚板" />
            <el-option label="型钢" value="型钢" /><el-option label="管材" value="管材" />
          </el-select>
        </el-form-item>
        <el-form-item label="目的仓库"><el-input v-model="form.warehouseCode" placeholder="如 WH01" /></el-form-item>
        <el-form-item label="运输方式">
          <el-radio-group v-model="form.transportMode">
            <el-radio-button value="RAIL">火车(车皮)</el-radio-button>
            <el-radio-button value="TRUCK">汽运</el-radio-button>
            <el-radio-button value="SHIP">船运</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="满载量(吨)"><el-input-number v-model="form.fullLoadWeight" :min="1" :step="10" style="width: 100%" /></el-form-item>
        <el-form-item label="最小起运(吨)"><el-input-number v-model="form.minLoadWeight" :min="0" :step="5" style="width: 100%" /></el-form-item>
        <el-form-item label="运输天数"><el-input-number v-model="form.estTransitDays" :min="1" :max="30" style="width: 100%" /></el-form-item>
        <el-form-item label="运费(元/吨)"><el-input-number v-model="form.freightPerTon" :min="0" :step="10" style="width: 100%" /></el-form-item>
        <el-form-item label="固定运费(元)"><el-input-number v-model="form.fixedFreight" :min="0" :step="100" style="width: 100%" /></el-form-item>
        <el-form-item label="优先级"><el-input-number v-model="form.priority" :min="1" :max="10" style="width: 100%" /></el-form-item>
        <el-form-item label="状态"><el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showForm = false">取消</el-button>
        <el-button type="primary" @click="submitForm" :loading="submitting">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getShippingRouteList, addShippingRoute, updateShippingRoute, deleteShippingRoute } from '@/api/manage'
import { ElMessage, ElMessageBox } from 'element-plus'

const query = ref({ producer: '', transportMode: '' })
const list = ref([])
const loading = ref(false)
const showForm = ref(false)
const submitting = ref(false)
const editingId = ref(null)
const defaultForm = { producer: '', category: '', warehouseCode: '', transportMode: 'TRUCK', fullLoadWeight: 33, minLoadWeight: 10, estTransitDays: 3, freightPerTon: 150, fixedFreight: 0, priority: 1, enabled: 1 }
const form = ref({ ...defaultForm })

const modeLabel = (m) => ({ RAIL: '火车', TRUCK: '汽运', SHIP: '船运' }[m] || m)
const modeType = (m) => ({ RAIL: 'warning', TRUCK: 'info', SHIP: 'primary' }[m] || 'info')

const load = async () => {
  loading.value = true
  try {
    const params = {}
    if (query.value.producer) params.producer = query.value.producer
    if (query.value.transportMode) params.transportMode = query.value.transportMode
    const res = await getShippingRouteList(params)
    list.value = res.data || []
  } finally { loading.value = false }
}

const openForm = (row) => {
  if (row) { editingId.value = row.id; form.value = { ...row } }
  else { editingId.value = null; form.value = { ...defaultForm } }
  showForm.value = true
}

const submitForm = async () => {
  submitting.value = true
  try {
    if (editingId.value) { await updateShippingRoute(editingId.value, form.value) }
    else { await addShippingRoute(form.value) }
    ElMessage.success('保存成功')
    showForm.value = false
    load()
  } finally { submitting.value = false }
}

const doDelete = async (id) => {
  await ElMessageBox.confirm('确认删除？', '提示', { type: 'warning' })
  await deleteShippingRoute(id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
