<template>
  <div class="page-container">
    <div class="section-title">仓库库位管理</div>
    <div class="filter-bar">
      <el-input v-model="query.warehouseCode" placeholder="仓库编码" clearable style="width: 140px" @keyup.enter="load" />
      <el-select v-model="query.zone" placeholder="区域" clearable style="width: 100px" @change="load">
        <el-option label="A区" value="A" /><el-option label="B区" value="B" /><el-option label="C区" value="C" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <el-button type="success" @click="openForm()"><el-icon><Plus /></el-icon>新增库位</el-button>
    </div>

    <el-table :data="list" stripe border size="small" v-loading="loading">
      <el-table-column prop="warehouseCode" label="仓库" width="100" />
      <el-table-column prop="locationCode" label="库位编码" width="110" />
      <el-table-column prop="zone" label="区域" width="70" align="center">
        <template #default="{ row }">
          <el-tag :type="row.zone === 'A' ? 'danger' : row.zone === 'B' ? 'warning' : 'info'" size="small">{{ row.zone }}区</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="rowNum" label="排" width="50" align="center" />
      <el-table-column prop="colNum" label="列" width="50" align="center" />
      <el-table-column prop="layerNum" label="层" width="50" align="center" />
      <el-table-column prop="maxCapacity" label="最大承载(吨)" width="110" align="right" />
      <el-table-column prop="usedCapacity" label="已用(吨)" width="90" align="right" />
      <el-table-column label="使用率" width="90" align="center">
        <template #default="{ row }">
          <el-progress :percentage="row.maxCapacity > 0 ? Math.round((row.usedCapacity || 0) / row.maxCapacity * 100) : 0" :stroke-width="8" :text-inside="false" style="width: 60px" />
        </template>
      </el-table-column>
      <el-table-column prop="distanceToExit" label="距出口(米)" width="90" align="right" />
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

    <el-dialog v-model="showForm" :title="editingId ? '编辑库位' : '新增库位'" width="480px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="仓库编码"><el-input v-model="form.warehouseCode" placeholder="如 WH01" /></el-form-item>
        <el-form-item label="库位编码"><el-input v-model="form.locationCode" placeholder="如 A-01-02-01" /></el-form-item>
        <el-form-item label="区域">
          <el-radio-group v-model="form.zone">
            <el-radio-button value="A">A区(高频)</el-radio-button>
            <el-radio-button value="B">B区(中频)</el-radio-button>
            <el-radio-button value="C">C区(低频)</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="8"><el-form-item label="排"><el-input-number v-model="form.rowNum" :min="1" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="列"><el-input-number v-model="form.colNum" :min="1" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="层"><el-input-number v-model="form.layerNum" :min="1" style="width:100%" /></el-form-item></el-col>
        </el-row>
        <el-form-item label="最大承载(吨)"><el-input-number v-model="form.maxCapacity" :min="1" :step="10" style="width:100%" /></el-form-item>
        <el-form-item label="距出口(米)"><el-input-number v-model="form.distanceToExit" :min="0" :step="5" style="width:100%" /></el-form-item>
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
import { getLocationList, addLocation, updateLocation, deleteLocation } from '@/api/manage'
import { ElMessage, ElMessageBox } from 'element-plus'

const query = ref({ warehouseCode: '', zone: '' })
const list = ref([])
const loading = ref(false)
const showForm = ref(false)
const submitting = ref(false)
const editingId = ref(null)
const defaultForm = { warehouseCode:'', locationCode:'', zone:'A', rowNum:1, colNum:1, layerNum:1, maxCapacity:100, usedCapacity:0, distanceToExit:10, enabled:1 }
const form = ref({ ...defaultForm })

const load = async () => {
  loading.value = true
  try {
    const params = {}
    if (query.value.warehouseCode) params.warehouseCode = query.value.warehouseCode
    if (query.value.zone) params.zone = query.value.zone
    const res = await getLocationList(params)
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
    if (editingId.value) await updateLocation(editingId.value, form.value)
    else await addLocation(form.value)
    ElMessage.success('保存成功')
    showForm.value = false
    load()
  } finally { submitting.value = false }
}

const doDelete = async (id) => {
  await ElMessageBox.confirm('确认删除？', '提示', { type: 'warning' })
  await deleteLocation(id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
