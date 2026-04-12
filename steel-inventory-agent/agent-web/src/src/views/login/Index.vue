<template>
  <div class="login-page">
    <div class="login-card">
      <h2>钢贸库存智能体</h2>
      <p class="sub">经营风控 · 智能补货 · 采购配货</p>
      <el-form :model="form" @submit.prevent="doLogin">
        <el-form-item><el-input v-model="form.username" placeholder="用户名" size="large" prefix-icon="User" /></el-form-item>
        <el-form-item><el-input v-model="form.password" placeholder="密码" type="password" size="large" prefix-icon="Lock" show-password /></el-form-item>
        <el-button type="primary" size="large" style="width:100%" @click="doLogin" :loading="loading">登 录</el-button>
      </el-form>
      <div class="hint">默认账号: admin / admin123</div>
    </div>
  </div>
</template>
<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import request from '@/utils/request'
import { setToken, setUser } from '@/utils/auth'
import { ElMessage } from 'element-plus'

const router = useRouter()
const form = ref({ username: '', password: '' })
const loading = ref(false)

const doLogin = async () => {
  if (!form.value.username || !form.value.password) return ElMessage.warning('请输入账号和密码')
  loading.value = true
  try {
    const res = await request.post('/auth/login', form.value)
    const data = res.data
    setToken(data.token)
    setUser(data)
    localStorage.setItem('tenantId', data.tenantId || '1')
    ElMessage.success('登录成功')
    router.push('/')
  } catch (e) { /* interceptor handles */ }
  finally { loading.value = false }
}
</script>
<style scoped>
.login-page { display:flex; align-items:center; justify-content:center; height:100vh; background:linear-gradient(135deg,#1d1e2c 0%,#2d3a55 100%); }
.login-card { width:100%; max-width:380px; padding:40px 24px; background:#fff; border-radius:12px; box-shadow:0 8px 30px rgba(0,0,0,0.3); margin:0 16px; box-sizing:border-box; }
.login-card h2 { text-align:center; margin:0 0 4px; color:#303133; }
.login-card .sub { text-align:center; color:#909399; font-size:13px; margin-bottom:24px; }
.hint { text-align:center; color:#c0c4cc; font-size:12px; margin-top:16px; }
</style>
