<template>
  <div class="page-container">
    <div class="section-title">车辆配置管理</div>
    <div class="filter-bar">
      <el-button type="success" @click="showForm=true"><el-icon><Plus /></el-icon>新增车型</el-button>
    </div>
    <el-table :data="list" stripe border size="small" v-loading="loading">
      <el-table-column prop="vehicleName" label="车型名称" width="140" />
      <el-table-column prop="vehicleType" label="编码" width="100" />
      <el-table-column prop="maxWeight" label="最大载重(吨)" width="120" align="right">
        <template #default="{row}"><b>{{row.maxWeight}}</b></template>
      </el-table-column>
      <el-table-column prop="maxLength" label="车长(米)" width="90" align="right" />
      <el-table-column prop="maxWidth" label="车宽(米)" width="90" align="right" />
      <el-table-column prop="maxHeight" label="车高(米)" width="90" align="right" />
      <el-table-column prop="maxVolume" label="容积(m³)" width="90" align="right" />
      <el-table-column prop="maxSuppliers" label="最大供应商数" width="120" align="center">
        <template #default="{row}"><el-tag type="warning" size="small">{{row.maxSuppliers}}家</el-tag></template>
      </el-table-column>
      <el-table-column prop="freightBase" label="基础运费(元)" width="110" align="right" />
      <el-table-column prop="freightPerKm" label="每公里(元)" width="100" align="right" />
      <el-table-column label="操作" width="80" align="center">
        <template #default="{row}"><el-button type="primary" link size="small" @click="openEdit(row)">编辑</el-button></template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && list.length===0" description="暂无车型配置" />
    <el-dialog v-model="showForm" :title="editId?'编辑车型':'新增车型'" width="480px">
      <el-form :model="form" label-width="110px">
        <el-form-item label="车型名称"><el-input v-model="form.vehicleName" placeholder="如：13米平板" /></el-form-item>
        <el-form-item label="车型编码"><el-input v-model="form.vehicleType" placeholder="如：FLAT_13M" /></el-form-item>
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="最大载重(吨)"><el-input-number v-model="form.maxWeight" :min="1" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="最大供应商数"><el-input-number v-model="form.maxSuppliers" :min="1" :max="10" style="width:100%" /></el-form-item></el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8"><el-form-item label="车长(米)"><el-input-number v-model="form.maxLength" :min="0" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="车宽(米)"><el-input-number v-model="form.maxWidth" :min="0" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="车高(米)"><el-input-number v-model="form.maxHeight" :min="0" style="width:100%" /></el-form-item></el-col>
        </el-row>
        <el-form-item label="容积(m³)"><el-input-number v-model="form.maxVolume" :min="0" style="width:100%" /></el-form-item>
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="基础运费(元)"><el-input-number v-model="form.freightBase" :min="0" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="每公里(元)"><el-input-number v-model="form.freightPerKm" :min="0" :step="0.5" style="width:100%" /></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer><el-button @click="showForm=false">取消</el-button><el-button type="primary" @click="save" :loading="saving">保存</el-button></template>
    </el-dialog>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { getVehicleList, addVehicle } from '@/api/procurement'
import { ElMessage } from 'element-plus'
const list = ref([]); const loading = ref(false); const saving = ref(false); const showForm = ref(false); const editId = ref(null)
const defaultForm = { vehicleName:'', vehicleType:'', maxWeight:33, maxLength:13, maxWidth:2.4, maxHeight:1.5, maxVolume:50, maxSuppliers:3, freightBase:0, freightPerKm:0 }
const form = ref({...defaultForm})
const load = async () => { loading.value=true; try { const r = await getVehicleList(); list.value=r.data||[] } finally { loading.value=false } }
const openEdit = (row) => { editId.value=row.id; form.value={...row}; showForm.value=true }
const save = async () => { saving.value=true; try { await addVehicle(form.value); ElMessage.success('保存成功'); showForm.value=false; load() } finally { saving.value=false } }
onMounted(load)
</script>
