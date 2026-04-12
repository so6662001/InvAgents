<template>
  <div class="page-container">
    <div class="section-title">用户行为分析</div>
    <el-tabs v-model="tab">
      <el-tab-pane label="页面热度" name="pages">
        <div class="filter-bar">
          <el-select v-model="days" style="width:120px" @change="loadPages">
            <el-option label="近7天" :value="7" /><el-option label="近30天" :value="30" /><el-option label="近90天" :value="90" />
          </el-select>
          <el-button type="primary" @click="loadPages">查询</el-button>
        </div>
        <el-table :data="pageData" stripe border size="small" v-loading="pLoading">
          <el-table-column type="index" label="#" width="40" />
          <el-table-column prop="pageName" label="页面" min-width="140" />
          <el-table-column prop="pv" label="PV" width="70" align="right" sortable />
          <el-table-column prop="uv" label="UV" width="70" align="right" sortable />
          <el-table-column label="平均停留" width="90" align="right">
            <template #default="{row}">{{Math.round(row.avgDuration)}}秒</template>
          </el-table-column>
          <el-table-column label="跳出率" width="80" align="right">
            <template #default="{row}"><span :style="{color:row.bounceRate>20?'#f56c6c':'#67c23a'}">{{row.bounceRate?.toFixed(0)}}%</span></template>
          </el-table-column>
          <el-table-column label="PC" width="60" align="right"><template #default="{row}">{{row.pcCount}}</template></el-table-column>
          <el-table-column label="H5" width="60" align="right"><template #default="{row}">{{row.h5Count}}</template></el-table-column>
        </el-table>
        <el-empty v-if="!pLoading && pageData.length===0" description="暂无访问数据" />
      </el-tab-pane>
      <el-tab-pane label="功能使用" name="features">
        <div class="filter-bar">
          <el-select v-model="fDays" style="width:120px" @change="loadFeatures">
            <el-option label="近7天" :value="7" /><el-option label="近30天" :value="30" />
          </el-select>
          <el-button type="primary" @click="loadFeatures">查询</el-button>
        </div>
        <el-table :data="featureData" stripe border size="small" v-loading="fLoading">
          <el-table-column type="index" label="#" width="40" />
          <el-table-column prop="eventName" label="功能" min-width="160" />
          <el-table-column prop="triggerCount" label="使用次数" width="100" align="right" sortable />
          <el-table-column prop="userCount" label="使用人数" width="100" align="right" />
          <el-table-column prop="pagePath" label="所在页面" width="140" />
        </el-table>
        <el-empty v-if="!fLoading && featureData.length===0" description="暂无功能使用数据" />
      </el-tab-pane>
      <el-tab-pane label="用户活跃" name="activity">
        <div class="filter-bar">
          <el-select v-model="aDays" style="width:120px" @change="loadActivity">
            <el-option label="近7天" :value="7" /><el-option label="近30天" :value="30" />
          </el-select>
          <el-button type="primary" @click="loadActivity">查询</el-button>
        </div>
        <el-row :gutter="16" v-if="activityData" style="margin-bottom:16px">
          <el-col :xs="8" :sm="8"><div class="stat-card"><div class="stat-value">{{activityData.totalUsers}}</div><div class="stat-label">活跃用户总数</div></div></el-col>
          <el-col :xs="8" :sm="8"><div class="stat-card"><div class="stat-value">{{Math.round(activityData.avgDau)}}</div><div class="stat-label">平均DAU</div></div></el-col>
          <el-col :xs="8" :sm="8"><div class="stat-card"><div class="stat-value">{{activityData.totalPv}}</div><div class="stat-label">总页面浏览</div></div></el-col>
        </el-row>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import request from '@/utils/request'
const tab = ref('pages')
const days = ref(7); const fDays = ref(30); const aDays = ref(30)
const pageData = ref([]); const featureData = ref([]); const activityData = ref(null)
const pLoading = ref(false); const fLoading = ref(false)

const loadPages = async () => { pLoading.value=true; try { const r = await request.get('/analytics/report/page-heatmap', {params:{days:days.value}}); pageData.value=r.data||[] } finally { pLoading.value=false } }
const loadFeatures = async () => { fLoading.value=true; try { const r = await request.get('/analytics/report/feature-ranking', {params:{days:fDays.value}}); featureData.value=r.data||[] } finally { fLoading.value=false } }
const loadActivity = async () => { const r = await request.get('/analytics/report/user-activity', {params:{days:aDays.value}}); activityData.value=r.data||{} }

onMounted(() => { loadPages(); loadFeatures(); loadActivity() })
</script>
<style scoped>
.stat-card{background:#fff;border-radius:8px;padding:16px;text-align:center}
.stat-value{font-size:28px;font-weight:700;color:#409eff}
.stat-label{font-size:12px;color:#909399;margin-top:4px}
</style>
