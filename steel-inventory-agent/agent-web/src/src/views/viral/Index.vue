<template>
  <div class="page-container">
    <div class="section-title">裂变增长中心</div>
    <el-tabs v-model="tab">
      <!-- 拼团 -->
      <el-tab-pane label="行业拼团" name="group">
        <el-card shadow="hover" style="margin-bottom:16px">
          <template #header><span>发起拼团</span></template>
          <el-form :inline="true">
            <el-form-item label="版本">
              <el-select v-model="groupPlan" style="width:140px">
                <el-option label="基础版" value="BASIC"/><el-option label="专业版" value="PRO"/><el-option label="企业版" value="ENTERPRISE"/>
              </el-select>
            </el-form-item>
            <el-form-item><el-button type="primary" @click="doCreateGroup" :loading="gLoading">发起拼团</el-button></el-form-item>
          </el-form>
        </el-card>
        <div class="section-title" style="font-size:14px">当前可参与的拼团</div>
        <div v-for="g in openGroups" :key="g.id" class="group-card">
          <div class="group-header">
            <el-tag>{{ planLabel(g.planType) }}</el-tag>
            <span>原价 ¥{{ g.originalPrice }} → 拼团价 <b style="color:#f56c6c">¥{{ g.groupPrice }}</b></span>
          </div>
          <div class="group-progress">已参团 {{ g.currentMembers }}/{{ g.maxMembers }} 人</div>
          <el-progress :percentage="g.currentMembers / g.maxMembers * 100" :stroke-width="10" />
          <div class="group-expire">⏰ 截止 {{ g.expireTime }}</div>
          <el-button type="success" size="small" @click="doJoinGroup(g.groupCode)" style="margin-top:8px">加入拼团</el-button>
        </div>
        <el-empty v-if="openGroups.length===0" description="暂无进行中的拼团" />
      </el-tab-pane>

      <!-- 砍价 -->
      <el-tab-pane label="砍一刀" name="bargain">
        <el-card shadow="hover" style="margin-bottom:16px">
          <template #header><span>发起砍价</span></template>
          <p style="color:#606266;margin-bottom:12px">邀请好友帮您砍月费，最多砍10刀，最低砍到5折！</p>
          <el-button type="primary" @click="doCreateBargain" :loading="bLoading">发起砍月费</el-button>
        </el-card>
        <div v-if="myBargain" class="bargain-card">
          <div class="bargain-price">
            <span>原价 ¥{{ myBargain.originalPrice }}</span>
            <span class="bargain-arrow">→</span>
            <span class="bargain-current">¥{{ myBargain.currentPrice }}</span>
          </div>
          <el-progress :percentage="cutPercent" :stroke-width="12" :color="'#67c23a'" />
          <div class="bargain-info">已砍 {{ myBargain.cutCount }}/{{ myBargain.maxCuts }} 刀 | 底价 ¥{{ myBargain.floorPrice }}</div>
          <div class="bargain-share">
            <el-button type="success" @click="copyBargainLink">复制砍价链接分享给好友</el-button>
          </div>
        </div>
      </el-tab-pane>

      <!-- 推荐官 -->
      <el-tab-pane label="推荐官" name="referral">
        <el-card shadow="hover">
          <div class="referral-card">
            <div class="referral-level">🏅 我的推荐官等级</div>
            <div class="referral-stats">
              <div><b>{{ shareRecords.length }}</b><span>已邀请</span></div>
              <div><b>{{ totalPoints }}</b><span>积分</span></div>
            </div>
            <el-button type="primary" @click="doCreateShare">生成邀请链接</el-button>
            <div v-if="latestShareUrl" class="share-url">
              邀请链接: <code>{{ latestShareUrl }}</code>
              <el-button link size="small" @click="copyUrl(latestShareUrl)">复制</el-button>
            </div>
          </div>
        </el-card>
        <div class="section-title" style="font-size:14px;margin-top:16px">邀请记录</div>
        <el-table :data="shareRecords" stripe border size="small">
          <el-table-column prop="shareCode" label="邀请码" width="130" />
          <el-table-column prop="inviteeStatus" label="状态" width="90" align="center">
            <template #default="{row}"><el-tag :type="statusType(row.inviteeStatus)" size="small">{{ statusLabel(row.inviteeStatus) }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="sharerPoints" label="获得积分" width="90" align="right" />
          <el-table-column prop="createTime" label="邀请时间" width="160" />
        </el-table>
      </el-tab-pane>

      <!-- 功能解锁 -->
      <el-tab-pane label="功能解锁" name="unlock">
        <el-alert type="info" :closable="false" style="margin-bottom:16px">完成传播任务，免费解锁高级功能！</el-alert>
        <div v-for="u in unlockList" :key="u.featureCode" class="unlock-item">
          <div class="unlock-header">
            <span :class="u.unlocked ? 'unlocked' : 'locked'">{{ u.unlocked ? '✅' : '🔒' }} {{ u.featureName }}</span>
            <el-tag v-if="u.unlocked" type="success" size="small">已解锁</el-tag>
          </div>
          <div class="unlock-task">任务：{{ u.taskDesc }}</div>
          <el-progress v-if="!u.unlocked" :percentage="u.taskTarget > 0 ? u.taskProgress / u.taskTarget * 100 : 0" :stroke-width="8" style="margin-top:6px" />
        </div>
        <el-empty v-if="unlockList.length===0" description="加载中..." />
      </el-tab-pane>

      <!-- 师徒 -->
      <el-tab-pane label="师徒制" name="mentor">
        <el-card shadow="hover">
          <template #header><span>我的徒弟</span></template>
          <el-table :data="mentees" stripe border size="small">
            <el-table-column prop="menteeUserId" label="徒弟ID" width="90" />
            <el-table-column prop="menteeStatus" label="状态" width="80" align="center">
              <template #default="{row}"><el-tag size="small">{{ row.menteeStatus }}</el-tag></template>
            </el-table-column>
            <el-table-column prop="mentorTotalEarnings" label="累计收益(元)" width="110" align="right" />
            <el-table-column prop="createTime" label="绑定时间" width="160" />
          </el-table>
          <el-empty v-if="mentees.length===0" description="暂无徒弟，分享邀请链接自动绑定师徒关系" />
        </el-card>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import request from '@/utils/request'
import { ElMessage } from 'element-plus'

const tab = ref('group')
const groupPlan = ref('PRO')
const openGroups = ref([])
const gLoading = ref(false)
const bLoading = ref(false)
const myBargain = ref(null)
const shareRecords = ref([])
const latestShareUrl = ref('')
const unlockList = ref([])
const mentees = ref([])

const planLabel = (p) => ({BASIC:'基础版',PRO:'专业版',ENTERPRISE:'企业版'}[p]||p)
const statusType = (s) => ({CREATED:'info',CLICKED:'info',REGISTERED:'warning',TRIAL:'warning',PAID:'success'}[s]||'info')
const statusLabel = (s) => ({CREATED:'待点击',CLICKED:'已点击',REGISTERED:'已注册',TRIAL:'试用中',PAID:'已付费'}[s]||s)
const totalPoints = computed(() => shareRecords.value.reduce((s, r) => s + (r.sharerPoints||0), 0))
const cutPercent = computed(() => {
  if (!myBargain.value) return 0
  const orig = Number(myBargain.value.originalPrice)
  const floor = Number(myBargain.value.floorPrice)
  const curr = Number(myBargain.value.currentPrice)
  return orig > floor ? Math.round((orig - curr) / (orig - floor) * 100) : 100
})

const loadGroups = async () => { const r = await request.get('/viral/group/open'); openGroups.value = r.data || [] }
const doCreateGroup = async () => { gLoading.value=true; try { await request.post('/viral/group/create', null, {params:{planType:groupPlan.value}}); ElMessage.success('拼团已发起'); loadGroups() } finally { gLoading.value=false } }
const doJoinGroup = async (code) => { await request.post(`/viral/group/${code}/join`); ElMessage.success('已加入拼团'); loadGroups() }

const doCreateBargain = async () => { bLoading.value=true; try { const r = await request.post('/viral/bargain/create'); myBargain.value = r.data; ElMessage.success('砍价已发起') } finally { bLoading.value=false } }
const copyBargainLink = () => { if (myBargain.value) { navigator.clipboard?.writeText(window.location.origin + '/viral/bargain/' + myBargain.value.bargainCode); ElMessage.success('链接已复制') } }

const loadShares = async () => { const r = await request.get('/growth/share/mine'); shareRecords.value = r.data || [] }
const doCreateShare = async () => { const r = await request.post('/growth/share/create', null, {params:{templateCode:'T4',shareType:'INVITE'}}); latestShareUrl.value = window.location.origin + (r.data?.shareUrl || ''); ElMessage.success('邀请链接已生成') }
const copyUrl = (url) => { navigator.clipboard?.writeText(url); ElMessage.success('已复制') }

const loadUnlocks = async () => { const r = await request.get('/viral/unlock/progress'); unlockList.value = r.data || [] }
const loadMentees = async () => { const r = await request.get('/viral/mentor/mentees'); mentees.value = r.data || [] }

onMounted(() => { loadGroups(); loadShares(); loadUnlocks(); loadMentees() })
</script>

<style scoped>
.group-card { padding:16px; border:1px solid #ebeef5; border-radius:8px; margin-bottom:12px; }
.group-header { display:flex; align-items:center; gap:12px; margin-bottom:8px; }
.group-progress { font-size:13px; color:#606266; margin-bottom:6px; }
.group-expire { font-size:12px; color:#909399; margin-top:6px; }
.bargain-card { padding:20px; background:#f5f7fa; border-radius:12px; text-align:center; }
.bargain-price { font-size:16px; margin-bottom:12px; }
.bargain-arrow { margin:0 12px; color:#909399; }
.bargain-current { font-size:28px; font-weight:800; color:#f56c6c; }
.bargain-info { margin-top:8px; font-size:13px; color:#909399; }
.bargain-share { margin-top:16px; }
.referral-card { text-align:center; }
.referral-level { font-size:18px; font-weight:600; margin-bottom:12px; }
.referral-stats { display:flex; justify-content:center; gap:40px; margin-bottom:16px; flex-wrap:wrap; }
.referral-stats div { text-align:center; }
.referral-stats b { display:block; font-size:24px; color:#409eff; }
.referral-stats span { font-size:12px; color:#909399; }
.share-url { margin-top:12px; font-size:12px; color:#606266; }
.share-url code { background:#f5f7fa; padding:2px 6px; border-radius:4px; }
.unlock-item { padding:12px; border-bottom:1px solid #f2f2f2; }
.unlock-header { display:flex; justify-content:space-between; align-items:center; margin-bottom:4px; }
.unlocked { color:#67c23a; font-weight:600; }
.locked { color:#909399; }
.unlock-task { font-size:12px; color:#909399; }
</style>
