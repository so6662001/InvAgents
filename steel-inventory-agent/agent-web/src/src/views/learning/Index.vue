<template>
  <div class="page-container">
    <div class="section-title">装车自学习数据</div>
    <el-tabs v-model="tab">
      <el-tab-pane label="历史评分" name="history">
        <div class="filter-bar">
          <el-input v-model="region" placeholder="按区域筛选" clearable style="width:160px" />
          <el-button type="primary" @click="loadHistory">查询</el-button>
        </div>
        <el-table :data="historyList" stripe border size="small" v-loading="hLoading">
          <el-table-column prop="region" label="区域" width="90" />
          <el-table-column prop="supplierCombo" label="供应商组合" min-width="200" show-overflow-tooltip />
          <el-table-column prop="supplierCount" label="供应商数" width="90" align="center" />
          <el-table-column prop="vehicleType" label="车型" width="90" />
          <el-table-column prop="weightUtilization" label="载重利用率(%)" width="120" align="right">
            <template #default="{row}"><span :style="{color:row.weightUtilization>=85?'#67c23a':row.weightUtilization>=70?'#e6a23c':'#f56c6c'}">{{row.weightUtilization}}</span></template>
          </el-table-column>
          <el-table-column prop="overallScore" label="综合评分" width="90" align="center">
            <template #default="{row}"><b :style="{color:row.overallScore>=80?'#67c23a':row.overallScore>=60?'#e6a23c':'#f56c6c'}">{{row.overallScore}}</b></template>
          </el-table-column>
          <el-table-column prop="occurrenceCount" label="使用次数" width="90" align="center" />
          <el-table-column prop="lastUsed" label="最近使用" width="100" />
          <el-table-column prop="feedback" label="反馈" width="70" align="center">
            <template #default="{row}"><el-tag v-if="row.feedback" :type="{GOOD:'success',NORMAL:'info',BAD:'danger'}[row.feedback]" size="small">{{({GOOD:'好',NORMAL:'一般',BAD:'差'})[row.feedback]}}</el-tag></template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!hLoading && historyList.length===0" description="暂无学习数据，完成装车并评分后自动积累" />
      </el-tab-pane>
      <el-tab-pane label="推荐组合" name="recommend">
        <div class="filter-bar">
          <el-input v-model="recRegion" placeholder="按区域筛选" clearable style="width:160px" />
          <el-button type="primary" @click="loadRecommend">查询</el-button>
        </div>
        <el-alert type="info" :closable="false" style="margin-bottom:12px">
          推荐分 = 历史综合评分 × 数据可信度 + 载重利用率加分。使用次数越多、评分越高的组合越推荐。
        </el-alert>
        <el-table :data="recommendList" stripe border size="small" v-loading="rLoading">
          <el-table-column label="推荐分" width="90" align="center">
            <template #default="{row}"><b style="color:#409eff;font-size:16px">{{row.recommendScore}}</b></template>
          </el-table-column>
          <el-table-column label="供应商组合" min-width="200">
            <template #default="{row}">{{row.history.supplierCombo}}</template>
          </el-table-column>
          <el-table-column label="区域" width="90">
            <template #default="{row}">{{row.history.region}}</template>
          </el-table-column>
          <el-table-column label="使用次数" width="90" align="center">
            <template #default="{row}">{{row.history.occurrenceCount}}</template>
          </el-table-column>
          <el-table-column label="历史评分" width="90" align="center">
            <template #default="{row}">{{row.history.overallScore}}</template>
          </el-table-column>
          <el-table-column label="载重利用率" width="110" align="right">
            <template #default="{row}">{{row.history.weightUtilization}}%</template>
          </el-table-column>
          <el-table-column label="反馈" width="70" align="center">
            <template #default="{row}"><el-tag v-if="row.history.feedback" :type="{GOOD:'success',NORMAL:'info',BAD:'danger'}[row.history.feedback]" size="small">{{({GOOD:'好',NORMAL:'一般',BAD:'差'})[row.history.feedback]}}</el-tag></template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!rLoading && recommendList.length===0" description="暂无推荐数据，需至少2次相同组合的使用记录" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { getLoadingHistory, getRecommend } from '@/api/loading'
const tab = ref('history')
const region = ref(''); const recRegion = ref('')
const historyList = ref([]); const recommendList = ref([])
const hLoading = ref(false); const rLoading = ref(false)
const loadHistory = async () => { hLoading.value=true; try { const p={}; if(region.value) p.region=region.value; const r=await getLoadingHistory(p); historyList.value=r.data||[] } finally { hLoading.value=false } }
const loadRecommend = async () => { rLoading.value=true; try { const p={}; if(recRegion.value) p.region=recRegion.value; const r=await getRecommend(p); recommendList.value=r.data||[] } finally { rLoading.value=false } }
onMounted(() => { loadHistory(); loadRecommend() })
</script>
