<template>
  <div class="page-container">
    <div class="section-title">装车计划管理</div>
    <div class="filter-bar">
      <el-select v-model="query.status" placeholder="状态" clearable style="width:120px" @change="load">
        <el-option label="草稿" value="DRAFT"/><el-option label="已确认" value="CONFIRMED"/><el-option label="已完成" value="COMPLETED"/>
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
    </div>
    <el-table :data="list" stripe border size="small" v-loading="loading">
      <el-table-column prop="planNo" label="计划编号" width="140" />
      <el-table-column prop="region" label="区域" width="90" />
      <el-table-column prop="vehicleType" label="车型" width="90" />
      <el-table-column prop="supplierCount" label="供应商数" width="90" align="center" />
      <el-table-column prop="totalWeight" label="总重(吨)" width="90" align="right"><template #default="{row}">{{row.totalWeight?.toFixed(1)}}</template></el-table-column>
      <el-table-column prop="freight" label="运费" width="90" align="right" />
      <el-table-column prop="status" label="状态" width="80" align="center">
        <template #default="{row}"><el-tag :type="{DRAFT:'info',CONFIRMED:'warning',COMPLETED:'success'}[row.status]" size="small">{{statusLabel(row.status)}}</el-tag></template>
      </el-table-column>
      <el-table-column prop="efficiencyScore" label="效率评分" width="90" align="center">
        <template #default="{row}"><span v-if="row.efficiencyScore" :style="{color:row.efficiencyScore>=80?'#67c23a':'#e6a23c'}">{{row.efficiencyScore}}</span><span v-else>-</span></template>
      </el-table-column>
      <el-table-column prop="feedback" label="反馈" width="70" align="center">
        <template #default="{row}"><el-tag v-if="row.feedback" :type="{GOOD:'success',NORMAL:'info',BAD:'danger'}[row.feedback]" size="small">{{fbLabel(row.feedback)}}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="200" align="center" fixed="right">
        <template #default="{row}">
          <el-button type="primary" link size="small" @click="viewDetail(row.id)">明细</el-button>
          <el-button v-if="row.status==='DRAFT'" type="success" link size="small" @click="doConfirm(row.id)">确认</el-button>
          <el-button v-if="row.status==='CONFIRMED'" type="warning" link size="small" @click="openFeedback(row)">完成+评分</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && list.length===0" description="暂无装车计划" />

    <el-dialog v-model="showDetail" title="装车计划明细" width="700px">
      <el-descriptions :column="3" border size="small" v-if="detail.plan">
        <el-descriptions-item label="编号">{{detail.plan.planNo}}</el-descriptions-item>
        <el-descriptions-item label="区域">{{detail.plan.region}}</el-descriptions-item>
        <el-descriptions-item label="车型">{{detail.plan.vehicleType}}</el-descriptions-item>
        <el-descriptions-item label="总重">{{detail.plan.totalWeight}} 吨</el-descriptions-item>
        <el-descriptions-item label="供应商数">{{detail.plan.supplierCount}}</el-descriptions-item>
        <el-descriptions-item label="运费">{{detail.plan.freight}}</el-descriptions-item>
      </el-descriptions>
      <el-table :data="detail.items||[]" stripe border size="small" style="margin-top:12px">
        <el-table-column prop="supplierId" label="供应商ID" width="90" />
        <el-table-column prop="productId" label="商品ID" width="80" />
        <el-table-column prop="pieces" label="件数" width="60" align="center" />
        <el-table-column prop="weight" label="重量(吨)" width="90" align="right" />
        <el-table-column prop="comprehensivePrice" label="综合单价" width="100" align="right" />
        <el-table-column prop="processingFee" label="加工费" width="80" align="right" />
        <el-table-column prop="rebate" label="返利" width="70" align="right" />
        <el-table-column prop="freightShare" label="运费分摊" width="90" align="right" />
        <el-table-column prop="totalCost" label="总成本" width="100" align="right" />
      </el-table>
    </el-dialog>

    <el-dialog v-model="showFeedback" title="完成装车并评分" width="400px">
      <el-form label-width="80px">
        <el-form-item label="反馈">
          <el-radio-group v-model="fbForm.feedback">
            <el-radio-button value="GOOD">好</el-radio-button>
            <el-radio-button value="NORMAL">一般</el-radio-button>
            <el-radio-button value="BAD">差</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="效率评分">
          <el-slider v-model="fbForm.efficiencyScore" :min="0" :max="100" :step="5" show-input />
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="showFeedback=false">取消</el-button><el-button type="primary" @click="doFeedback" :loading="fbLoading">提交</el-button></template>
    </el-dialog>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { getLoadingPlans, getLoadingDetail, confirmPlan, submitFeedback } from '@/api/loading'
import { ElMessage, ElMessageBox } from 'element-plus'
const query = ref({ status: '' })
const list = ref([]); const loading = ref(false); const showDetail = ref(false); const detail = ref({})
const showFeedback = ref(false); const fbLoading = ref(false); const fbPlanId = ref(null)
const fbForm = ref({ feedback:'GOOD', efficiencyScore:80 })
const statusLabel = (s) => ({DRAFT:'草稿',CONFIRMED:'已确认',COMPLETED:'已完成'}[s]||s)
const fbLabel = (f) => ({GOOD:'好',NORMAL:'一般',BAD:'差'}[f]||f)
const load = async () => { loading.value=true; try { const p={}; if(query.value.status) p.status=query.value.status; const r=await getLoadingPlans(p); list.value=r.data||[] } finally { loading.value=false } }
const viewDetail = async (id) => { const r = await getLoadingDetail(id); detail.value = r.data||{}; showDetail.value=true }
const doConfirm = async (id) => { await ElMessageBox.confirm('确认该装车计划？','确认',{type:'warning'}); await confirmPlan(id); ElMessage.success('已确认'); load() }
const openFeedback = (row) => { fbPlanId.value=row.id; fbForm.value={feedback:'GOOD',efficiencyScore:80}; showFeedback.value=true }
const doFeedback = async () => { fbLoading.value=true; try { await submitFeedback(fbPlanId.value, fbForm.value); ElMessage.success('反馈已提交，学习数据已更新'); showFeedback.value=false; load() } finally { fbLoading.value=false } }
onMounted(load)
</script>
