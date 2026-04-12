<template>
  <div class="page-container">
    <div class="section-title">消息中心</div>
    <el-tabs v-model="tab">
      <el-tab-pane name="inbox">
        <template #label><span>站内信 <el-badge :value="unreadCount" :max="99" v-if="unreadCount>0" /></span></template>
        <div class="filter-bar">
          <el-button type="primary" link @click="readAll">全部已读</el-button>
        </div>
        <div v-for="m in messages" :key="m.id" class="msg-item" :class="{unread:m.status==='SENT'}" @click="readOne(m)">
          <div class="msg-header">
            <el-tag :type="msgTypeTag(m.msgType)" size="small">{{ msgTypeLabel(m.msgType) }}</el-tag>
            <span class="msg-time">{{ m.sendTime }}</span>
          </div>
          <div class="msg-title">{{ m.title }}</div>
          <div class="msg-content">{{ m.content }}</div>
        </div>
        <el-empty v-if="messages.length===0" description="暂无消息" />
      </el-tab-pane>
      <el-tab-pane label="消息设置" name="settings">
        <el-card shadow="hover" style="max-width:500px">
          <el-form :model="pref" label-width="120px" v-if="pref">
            <el-divider content-position="left">接收开关</el-divider>
            <el-form-item label="每日库存速报"><el-switch v-model="pref.dailyReport" :active-value="1" :inactive-value="0" /></el-form-item>
            <el-form-item label="贬值预警"><el-switch v-model="pref.depreciationAlert" :active-value="1" :inactive-value="0" /></el-form-item>
            <el-form-item label="价格异动"><el-switch v-model="pref.priceAlert" :active-value="1" :inactive-value="0" /></el-form-item>
            <el-form-item label="周度使用报告"><el-switch v-model="pref.weeklyReport" :active-value="1" :inactive-value="0" /></el-form-item>
            <el-divider content-position="left">推送偏好</el-divider>
            <el-form-item label="首选通道">
              <el-select v-model="pref.preferredChannel" style="width:100%">
                <el-option label="站内信" value="INAPP"/><el-option label="企业微信" value="WEWORK"/><el-option label="微信" value="WECHAT"/>
              </el-select>
            </el-form-item>
            <el-form-item label="推送时段">
              <el-input-number v-model="pref.pushStartHour" :min="0" :max="23" style="width:80px" /> 点 ~
              <el-input-number v-model="pref.pushEndHour" :min="0" :max="23" style="width:80px" /> 点
            </el-form-item>
            <el-form-item label="周末免打扰"><el-switch v-model="pref.noWeekend" :active-value="1" :inactive-value="0" /></el-form-item>
            <el-form-item><el-button type="primary" @click="savePref" :loading="saving">保存设置</el-button></el-form-item>
          </el-form>
        </el-card>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import request from '@/utils/request'
import { ElMessage } from 'element-plus'
const tab = ref('inbox')
const messages = ref([]); const unreadCount = ref(0); const pref = ref(null); const saving = ref(false)

const loadInbox = async () => { const r = await request.get('/growth/messages', {params:{limit:30}}); messages.value = r.data||[] }
const loadUnread = async () => { const r = await request.get('/growth/messages/unread'); unreadCount.value = r.data||0 }
const loadPref = async () => { const r = await request.get('/growth/messages/preference'); pref.value = r.data }
const readOne = async (m) => { if(m.status==='SENT'){ await request.post(`/growth/messages/${m.id}/read`); m.status='READ'; unreadCount.value=Math.max(0,unreadCount.value-1) } }
const readAll = async () => { await request.post('/growth/messages/read-all'); ElMessage.success('全部已读'); loadInbox(); unreadCount.value=0 }
const savePref = async () => { saving.value=true; try { await request.post('/growth/messages/preference', pref.value); ElMessage.success('保存成功') } finally { saving.value=false } }

const msgTypeLabel = (t) => ({DAILY_REPORT:'日报',DEPRECIATION_ALERT:'贬值预警',PRICE_ALERT:'价格异动',WEEKLY_REPORT:'周报',UPGRADE_GUIDE:'升级建议',SYSTEM:'系统'}[t]||t)
const msgTypeTag = (t) => ({DEPRECIATION_ALERT:'danger',PRICE_ALERT:'warning',UPGRADE_GUIDE:'primary'}[t]||'info')

onMounted(() => { loadInbox(); loadUnread(); loadPref() })
</script>
<style scoped>
.msg-item { padding:12px; border-bottom:1px solid #f2f2f2; cursor:pointer; transition:background 0.2s; }
.msg-item:hover { background:#f5f7fa; }
.msg-item.unread { border-left:3px solid #409eff; background:#f0f7ff; }
.msg-header { display:flex; align-items:center; gap:8px; margin-bottom:4px; }
.msg-time { margin-left:auto; color:#c0c4cc; font-size:12px; }
.msg-title { font-weight:600; margin-bottom:4px; }
.msg-content { color:#606266; font-size:13px; }
</style>
