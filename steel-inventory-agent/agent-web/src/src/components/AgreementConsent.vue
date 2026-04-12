<template>
  <div>
    <!-- 企业管理员签署弹窗 -->
    <el-dialog v-model="showAdminDialog" :close-on-click-modal="false" :close-on-press-escape="false"
      :show-close="false" title="企业服务协议签署" width="560px">
      <el-alert type="warning" :closable="false" style="margin-bottom:16px">
        作为企业管理员，您将代表企业签署以下协议。确认后全企业员工自动继承。
      </el-alert>
      <div v-for="p in enterprisePending" :key="p.agreement.agreementCode" class="agreement-item">
        <div class="ag-header">
          <el-tag :type="p.agreement.mandatory ? 'danger' : 'info'" size="small">{{ p.agreement.mandatory ? '必须' : '可选' }}</el-tag>
          <b>{{ p.agreement.agreementName }}</b>
          <span class="version-change">{{ p.agreement.version }}</span>
        </div>
        <div v-if="p.agreement.summaryOfChanges" class="ag-summary">更新：{{ p.agreement.summaryOfChanges }}</div>
        <el-checkbox v-model="checkedCodes[p.agreement.agreementCode]">
          {{ p.agreement.mandatory ? '我已阅读并同意' : '同意授权（可选）' }}
        </el-checkbox>
      </div>
      <el-divider />
      <el-input v-model="password" type="password" show-password placeholder="请输入密码确认身份" />
      <div style="display:flex;justify-content:flex-end;gap:12px;margin-top:16px">
        <el-button @click="doLogout">不同意，退出</el-button>
        <el-button type="primary" @click="submitEnterprise" :loading="submitting">确认签署</el-button>
      </div>
    </el-dialog>

    <!-- 员工确认弹窗 -->
    <el-dialog v-model="showEmployeeDialog" :close-on-click-modal="false" :close-on-press-escape="false"
      :show-close="false" title="使用须知" width="480px">
      <p>您的企业管理员已代表企业签署了相关服务协议和隐私政策。</p>
      <p>使用本系统即表示您同意遵守以下规范：</p>
      <ul style="color:#606266;line-height:2">
        <li>妥善保管您的账号和密码</li>
        <li>不将系统数据用于非授权用途</li>
        <li>不向未授权人员透露系统中的经营数据</li>
        <li>离职后不得保留任何系统数据</li>
      </ul>
      <el-checkbox v-model="employeeChecked">我已知悉并同意</el-checkbox>
      <div style="display:flex;justify-content:flex-end;gap:12px;margin-top:16px">
        <el-button @click="doLogout">退出</el-button>
        <el-button type="primary" @click="submitEmployee" :loading="submitting" :disabled="!employeeChecked">开始使用</el-button>
      </div>
    </el-dialog>

    <!-- 企业未确认提示 -->
    <el-dialog v-model="showBlockDialog" :close-on-click-modal="false" :show-close="false" title="提示" width="400px">
      <el-result icon="warning" title="协议待确认" sub-title="企业管理员尚未确认最新协议，请联系管理员操作。" />
      <div style="text-align:center"><el-button @click="doLogout">退出</el-button></div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import request from '@/utils/request'
import { getUser, removeToken } from '@/utils/auth'
import { ElMessage } from 'element-plus'

const router = useRouter()
const pendingList = ref([])
const checkedCodes = ref({})
const password = ref('')
const submitting = ref(false)
const employeeChecked = ref(false)

const showAdminDialog = ref(false)
const showEmployeeDialog = ref(false)
const showBlockDialog = ref(false)

const user = computed(() => getUser())
const isAdmin = computed(() => {
  const u = user.value
  return u && (u.roleCode === 'TENANT_ADMIN' || u.roleCode === 'SUPER_ADMIN')
})

const enterprisePending = computed(() => pendingList.value.filter(p => p.type === 'ENTERPRISE_MANDATORY'))
const employeePending = computed(() => pendingList.value.filter(p => p.type === 'EMPLOYEE_CONFIRM'))
const enterpriseNotConfirmed = computed(() => pendingList.value.some(p => p.type === 'ENTERPRISE_NOT_CONFIRMED'))

const loadPending = async () => {
  try {
    const res = await request.get('/agreement/pending')
    pendingList.value = res.data || []
    if (isAdmin.value && enterprisePending.value.length > 0) {
      showAdminDialog.value = true
    } else if (!isAdmin.value && enterpriseNotConfirmed.value) {
      showBlockDialog.value = true
    } else if (employeePending.value.length > 0) {
      showEmployeeDialog.value = true
    }
  } catch (e) { /* not logged in */ }
}

const submitEnterprise = async () => {
  if (!password.value) return ElMessage.warning('请输入密码')
  const codes = Object.entries(checkedCodes.value).filter(([, v]) => v).map(([k]) => k)
  if (codes.length === 0) return ElMessage.warning('请至少勾选必须签署的协议')
  submitting.value = true
  try {
    await request.post('/agreement/consent', { agreementCodes: codes, password: password.value })
    ElMessage.success('协议签署成功')
    showAdminDialog.value = false
  } finally { submitting.value = false }
}

const submitEmployee = async () => {
  submitting.value = true
  try {
    await request.post('/agreement/employee-confirm')
    ElMessage.success('确认成功')
    showEmployeeDialog.value = false
  } finally { submitting.value = false }
}

const doLogout = () => { removeToken(); router.push('/login') }

onMounted(() => { if (getUser()) setTimeout(loadPending, 500) })
</script>

<style scoped>
.agreement-item { padding:12px; background:#f5f7fa; border-radius:8px; margin-bottom:12px; }
.ag-header { display:flex; align-items:center; gap:8px; margin-bottom:6px; }
.version-change { color:#909399; font-size:12px; }
.ag-summary { color:#606266; font-size:13px; margin-bottom:6px; }
</style>
