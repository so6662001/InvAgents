<template>
  <div class="page-container">
    <div class="section-title">企业管理</div>
    <div class="filter-bar">
      <el-button type="success" @click="openForm()"><el-icon><Plus /></el-icon>新增企业</el-button>
    </div>

    <el-table :data="list" stripe border size="small" v-loading="loading">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="companyName" label="企业名称" min-width="200" />
      <el-table-column prop="contactPerson" label="联系人" width="100" />
      <el-table-column prop="phone" label="电话" width="130" />
      <el-table-column prop="erpType" label="ERP类型" width="100" align="center">
        <template #default="{ row }">
          <el-tag size="small">{{ row.erpType || '未配置' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-switch :model-value="row.status === 1" @change="doToggle(row.id)" />
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="160" />
      <el-table-column label="操作" width="90" align="center" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="openForm(row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="showForm" :title="editingId ? '编辑企业' : '新增企业'" width="500px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="企业名称"><el-input v-model="form.companyName" /></el-form-item>
        <el-form-item label="联系人"><el-input v-model="form.contactPerson" /></el-form-item>
        <el-form-item label="电话"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="ERP类型">
          <el-select v-model="form.erpType" placeholder="选择ERP类型" style="width: 100%">
            <el-option label="通用REST API" value="generic_rest" />
            <el-option label="数据库直连" value="database" />
            <el-option label="用友" value="yonyou" />
            <el-option label="金蝶" value="kingdee" />
            <el-option label="SAP" value="sap" />
          </el-select>
        </el-form-item>
        <el-form-item label="ERP配置">
          <el-input v-model="form.erpConfig" type="textarea" :rows="3" placeholder="JSON格式的ERP连接配置" />
        </el-form-item>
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
import { getTenantList, addTenant, updateTenant, toggleTenant } from '@/api/manage'
import { ElMessage } from 'element-plus'

const list = ref([])
const loading = ref(false)
const showForm = ref(false)
const submitting = ref(false)
const editingId = ref(null)
const defaultForm = { companyName: '', contactPerson: '', phone: '', erpType: '', erpConfig: '' }
const form = ref({ ...defaultForm })

const load = async () => {
  loading.value = true
  try {
    const res = await getTenantList()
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
    if (editingId.value) await updateTenant(editingId.value, form.value)
    else await addTenant(form.value)
    ElMessage.success('保存成功')
    showForm.value = false
    load()
  } finally { submitting.value = false }
}

const doToggle = async (id) => {
  await toggleTenant(id)
  load()
}

onMounted(load)
</script>
