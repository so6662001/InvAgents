<template>
  <div class="page-container">
    <div class="section-title">用户管理</div>
    <div class="filter-bar">
      <el-button type="success" @click="showForm=true"><el-icon><Plus /></el-icon>新增用户</el-button>
    </div>
    <el-table :data="users" stripe border size="small" v-loading="loading">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="username" label="用户名" width="120" />
      <el-table-column prop="realName" label="姓名" width="100" />
      <el-table-column prop="phone" label="手机" width="120" />
      <el-table-column prop="roleCode" label="角色" width="120">
        <template #default="{row}"><el-tag size="small">{{roleMap[row.roleCode]||row.roleCode}}</el-tag></template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="80" align="center">
        <template #default="{row}"><el-switch :model-value="row.status===1" @change="toggleUser(row.id)" /></template>
      </el-table-column>
      <el-table-column prop="lastLoginTime" label="最后登录" width="160" />
    </el-table>
    <el-empty v-if="!loading && users.length===0" description="暂无用户" />
    <el-dialog v-model="showForm" title="新增用户" width="460px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="用户名"><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="form.password" type="password" placeholder="至少6位" /></el-form-item>
        <el-form-item label="姓名"><el-input v-model="form.realName" /></el-form-item>
        <el-form-item label="手机"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleCode" style="width:100%">
            <el-option v-for="r in roles" :key="r.roleCode" :label="r.roleName" :value="r.roleCode" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showForm=false">取消</el-button>
        <el-button type="primary" @click="createUser" :loading="saving">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import request from '@/utils/request'
import { ElMessage } from 'element-plus'
const users = ref([]); const roles = ref([]); const loading = ref(false); const saving = ref(false); const showForm = ref(false)
const form = ref({ username:'', password:'', realName:'', phone:'', roleCode:'PURCHASER' })
const roleMap = { SUPER_ADMIN:'超管', OPERATOR:'运营', TENANT_ADMIN:'企业管理员', PURCHASE_MGR:'采购经理', PURCHASER:'采购员', SALES_MGR:'销售经理', SALESMAN:'销售员', WAREHOUSE_MGR:'仓库主管', FINANCE:'财务' }

const load = async () => { loading.value=true; try { const r = await request.get('/auth/users'); users.value=r.data||[] } finally { loading.value=false } }
const loadRoles = async () => { const r = await request.get('/auth/roles'); roles.value = (r.data||[]).filter(r => r.roleLevel === 'TENANT') }
const createUser = async () => { saving.value=true; try { await request.post('/auth/users', form.value); ElMessage.success('创建成功'); showForm.value=false; load() } finally { saving.value=false } }
const toggleUser = async (id) => { await request.post(`/auth/users/${id}/toggle`); load() }
onMounted(() => { load(); loadRoles() })
</script>
