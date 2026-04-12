<template>
  <div class="login-page">
    <div class="login-card">
      <h2>钢贸库存智能体</h2>
      <p class="sub">经营风控 · 智能补货 · 采购配货</p>

      <el-tabs v-model="loginTab" stretch>
        <!-- 账号密码登录 -->
        <el-tab-pane label="账号登录" name="account">
          <el-form :model="form" @submit.prevent="doLogin">
            <el-form-item>
              <el-input v-model="form.username" placeholder="用户名" size="large" prefix-icon="User" />
            </el-form-item>
            <el-form-item>
              <el-input v-model="form.password" placeholder="密码" type="password" size="large" prefix-icon="Lock" show-password />
            </el-form-item>
            <el-button type="primary" size="large" style="width:100%" @click="doLogin" :loading="loading">
              登 录
            </el-button>
          </el-form>
          <div class="hint">默认账号: admin / admin123</div>
        </el-tab-pane>

        <!-- 微信扫码登录 -->
        <el-tab-pane label="微信登录" name="wechat">
          <div class="wx-login">
            <template v-if="wxAvailable">
              <div class="wx-qr-area">
                <div v-if="wxLoading" class="wx-loading">
                  <el-icon size="24" class="is-loading"><Loading /></el-icon>
                  <span>正在加载微信登录...</span>
                </div>
                <div v-else>
                  <div class="wx-icon">
                    <svg viewBox="0 0 24 24" width="48" height="48" fill="#07c160">
                      <path d="M8.691 2.188C3.891 2.188 0 5.476 0 9.53c0 2.212 1.17 4.203 3.002 5.55a.59.59 0 0 1 .213.665l-.39 1.48c-.019.07-.048.141-.048.213 0 .163.13.295.29.295a.326.326 0 0 0 .167-.054l1.903-1.114a.864.864 0 0 1 .717-.098c.975.322 2.03.496 3.137.496.207 0 .412-.009.615-.025a5.901 5.901 0 0 1-.245-1.678c0-3.542 3.242-6.418 7.24-6.418.244 0 .485.012.724.034C16.648 4.857 13.072 2.188 8.691 2.188zm-2.3 4.085a1.087 1.087 0 1 1 0 2.174 1.087 1.087 0 0 1 0-2.174zm4.618 0a1.087 1.087 0 1 1 0 2.174 1.087 1.087 0 0 1 0-2.174zM24 14.842c0-3.345-3.205-6.06-7.16-6.06s-7.16 2.715-7.16 6.06 3.205 6.06 7.16 6.06c.87 0 1.703-.134 2.478-.386a.68.68 0 0 1 .565.078l1.5.878a.258.258 0 0 0 .132.043.231.231 0 0 0 .229-.233c0-.057-.023-.113-.038-.168l-.307-1.166a.464.464 0 0 1 .168-.524C23.003 18.478 24 16.77 24 14.842zm-9.5-1.09a.907.907 0 1 1 0-1.814.907.907 0 0 1 0 1.814zm4.68 0a.907.907 0 1 1 0-1.814.907.907 0 0 1 0 1.814z"/>
                    </svg>
                  </div>
                  <el-button type="success" size="large" style="width:100%" @click="doWxLogin">
                    使用微信扫码登录
                  </el-button>
                  <p class="wx-hint">点击后跳转到微信授权页面</p>
                </div>
              </div>
            </template>
            <template v-else>
              <div class="wx-unavailable">
                <el-icon size="48" style="color:#c0c4cc"><WarningFilled /></el-icon>
                <p>微信登录暂未配置</p>
                <p class="wx-hint">请联系管理员配置微信开放平台参数</p>
              </div>
            </template>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import request from '@/utils/request'
import { setToken, setUser } from '@/utils/auth'
import { ElMessage } from 'element-plus'

const router = useRouter()
const route = useRoute()
const loginTab = ref('account')
const form = ref({ username: '', password: '' })
const loading = ref(false)
const wxAvailable = ref(false)
const wxLoading = ref(false)

// 账号密码登录
const doLogin = async () => {
  if (!form.value.username || !form.value.password) return ElMessage.warning('请输入账号和密码')
  loading.value = true
  try {
    const res = await request.post('/auth/login', form.value)
    handleLoginSuccess(res.data)
  } finally { loading.value = false }
}

// 微信扫码登录
const doWxLogin = async () => {
  wxLoading.value = true
  try {
    const shareCode = route.query.share || ''
    const res = await request.get('/wx/auth-url', { params: { shareCode } })
    window.location.href = res.data.authUrl
  } catch (e) {
    wxLoading.value = false
  }
}

// 处理微信回调（从微信跳回时URL带code和state）
const handleWxCallback = async () => {
  const code = route.query.code
  const state = route.query.state
  if (!code) return

  wxLoading.value = true
  loginTab.value = 'wechat'
  try {
    const res = await request.get('/wx/callback', { params: { code, state: state || '' } })
    const data = res.data
    if (data && data.success) {
      handleLoginSuccess({
        token: data.token,
        userId: data.userId,
        username: data.username,
        realName: data.nickname,
        roleCode: data.roleCode,
        tenantId: data.tenantId,
        permissions: ['*']
      })
      if (data.newUser) {
        ElMessage.success('微信注册成功！欢迎使用')
      } else {
        ElMessage.success('微信登录成功')
      }
    }
  } catch (e) {
    ElMessage.error('微信登录失败')
  } finally { wxLoading.value = false }
}

const handleLoginSuccess = (data) => {
  setToken(data.token)
  setUser(data)
  localStorage.setItem('tenantId', data.tenantId || '1')
  ElMessage.success('登录成功')
  router.push('/')
}

// 检查微信登录是否可用
const checkWxAvailable = async () => {
  try {
    const res = await request.get('/wx/available')
    wxAvailable.value = res.data === true
  } catch (e) { wxAvailable.value = false }
}

onMounted(() => {
  checkWxAvailable()
  if (route.query.code) {
    handleWxCallback()
  }
})
</script>

<style scoped>
.login-page { display:flex; align-items:center; justify-content:center; min-height:100vh; background:linear-gradient(135deg,#1d1e2c 0%,#2d3a55 100%); padding:16px; }
.login-card { width:100%; max-width:400px; padding:32px 24px; background:#fff; border-radius:12px; box-shadow:0 8px 30px rgba(0,0,0,0.3); box-sizing:border-box; }
.login-card h2 { text-align:center; margin:0 0 4px; color:#303133; }
.login-card .sub { text-align:center; color:#909399; font-size:13px; margin-bottom:20px; }
.hint { text-align:center; color:#c0c4cc; font-size:12px; margin-top:16px; }

.wx-login { text-align:center; padding:20px 0; }
.wx-qr-area { display:flex; flex-direction:column; align-items:center; gap:16px; }
.wx-icon { margin-bottom:12px; }
.wx-loading { display:flex; flex-direction:column; align-items:center; gap:8px; color:#909399; }
.wx-hint { color:#909399; font-size:12px; margin-top:12px; }
.wx-unavailable { display:flex; flex-direction:column; align-items:center; gap:8px; padding:20px 0; color:#909399; }

@media (max-width: 768px) {
  .login-card { padding: 24px 16px; }
}
</style>
