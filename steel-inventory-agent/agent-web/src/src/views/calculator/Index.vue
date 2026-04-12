<template>
  <div class="calc-page">
    <div class="calc-container">
      <el-tabs v-model="tab">
        <el-tab-pane label="算一算能省多少" name="calc">
          <template v-if="!result">
            <h2 style="text-align:center;margin-bottom:8px">算一算，您用这套系统一年能省多少钱？</h2>
            <p style="text-align:center;color:#909399;margin-bottom:24px">只需填4个数字，30秒出结果</p>
            <el-form :model="form" label-width="120px" style="max-width:440px;margin:0 auto">
              <el-form-item label="日常库存量(吨)">
                <el-input-number v-model="form.stockQty" :min="100" :step="500" style="width:100%" />
              </el-form-item>
              <el-form-item label="月均采购量(吨)">
                <el-input-number v-model="form.monthlyPurchase" :min="50" :step="200" style="width:100%" />
              </el-form-item>
              <el-form-item label="供应商数量(家)">
                <el-input-number v-model="form.supplierCount" :min="1" :max="50" style="width:100%" />
              </el-form-item>
              <el-form-item label="月均发车次数">
                <el-input-number v-model="form.monthlyTrips" :min="1" :max="100" style="width:100%" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" size="large" style="width:100%" @click="doCalc" :loading="loading">立即算账</el-button>
              </el-form-item>
            </el-form>
          </template>
          <template v-else>
            <div class="result-card">
              <div class="total-save">年度预估节省总额</div>
              <div class="total-amount">¥ {{ fmtAmt(result.totalSave) }}</div>
            </div>
            <div class="save-detail">
              <div class="save-row"><span>📉 避免跌价损失</span><b>¥{{ fmtAmt(result.savePriceDrop) }}</b></div>
              <div class="save-row"><span>💰 采购比价节省</span><b>¥{{ fmtAmt(result.saveComparison) }}</b></div>
              <div class="save-row"><span>🚚 运费节省</span><b>¥{{ fmtAmt(result.saveFreight) }}</b></div>
              <div class="save-row"><span>⏱ 效率提升</span><b>¥{{ fmtAmt(result.saveEfficiency) }}</b></div>
            </div>
            <div class="plan-card">
              <div>推荐版本：<b>{{ planLabel(result.recommendedPlan) }}</b> | 年费：¥{{ fmtAmt(result.planCost) }}</div>
              <div class="roi-bar">
                <span>ROI = 1 : {{ result.roi }}</span>
                <span>花1块钱省{{ result.roi }}块</span>
                <span>预计 <b>{{ result.paybackDays }}</b> 天回本</span>
              </div>
            </div>
            <div style="display:flex;gap:12px;justify-content:center;margin-top:20px">
              <el-button @click="result=null">重新计算</el-button>
              <el-button type="primary" @click="$router.push('/login')">立即试用</el-button>
            </div>
          </template>
        </el-tab-pane>
        <el-tab-pane label="实施与交付方案" name="plan">
          <div class="impl-plan">
            <h3>标准实施方案（10个工作日）</h3>
            <el-timeline>
              <el-timeline-item timestamp="Day 1-2" type="primary">环境搭建：服务器部署 + 数据库初始化</el-timeline-item>
              <el-timeline-item timestamp="Day 3-4" type="primary">ERP对接：连接您的ERP数据库，数据同步验证</el-timeline-item>
              <el-timeline-item timestamp="Day 5-6" type="warning">数据导入：商品主数据 + 历史单据（需您提供Excel）</el-timeline-item>
              <el-timeline-item timestamp="Day 7-8" type="warning">参数配置：安全库存初始化 + 运输路线 + 供应商信息</el-timeline-item>
              <el-timeline-item timestamp="Day 9" type="success">培训：老板30分钟 + 采购员1小时</el-timeline-item>
              <el-timeline-item timestamp="Day 10" type="success">上线验收：试运行 + 问题调优 + 正式交付</el-timeline-item>
            </el-timeline>
            <el-divider />
            <h4>交付物清单</h4>
            <div class="checklist">
              <div>✅ 系统账号（含全部已开通功能）</div>
              <div>✅ 管理员操作手册</div>
              <div>✅ 培训视频录像</div>
              <div>✅ 专属客户成功经理对接</div>
            </div>
            <h4>售后服务</h4>
            <div class="checklist">
              <div>📞 工作日2小时响应</div>
              <div>🔄 每月产品更新</div>
              <div>📊 每月价值报告</div>
              <div>🎓 每季度免费培训1次</div>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>
<script setup>
import { ref } from 'vue'
import request from '@/utils/request'
const tab = ref('calc')
const form = ref({ stockQty: 3000, monthlyPurchase: 2000, supplierCount: 8, monthlyTrips: 15 })
const result = ref(null)
const loading = ref(false)

const doCalc = async () => {
  loading.value = true
  try {
    const res = await request.post('/growth/calculator', form.value)
    result.value = res.data
  } finally { loading.value = false }
}
const fmtAmt = (v) => v ? Number(v).toLocaleString('zh-CN') : '0'
const planLabel = (p) => ({BASIC:'基础版',PRO:'专业版',ENTERPRISE:'企业版'}[p]||p)
</script>
<style scoped>
.calc-page { min-height: 80vh; padding: 0 12px; }
.calc-container { max-width: 560px; margin: 0 auto; width: 100%; }
.result-card { text-align:center; padding:24px; background:linear-gradient(135deg,#409eff,#67c23a); border-radius:12px; color:#fff; margin-bottom:20px; }
.total-save { font-size:14px; opacity:0.9; }
.total-amount { font-size:36px; font-weight:800; margin-top:8px; }
.save-detail { margin-bottom:20px; }
.save-row { display:flex; justify-content:space-between; padding:10px 0; border-bottom:1px solid #f2f2f2; }
.save-row b { color:#409eff; }
.plan-card { background:#f5f7fa; border-radius:8px; padding:16px; text-align:center; }
.roi-bar { display:flex; justify-content:center; gap:16px; margin-top:8px; font-size:13px; color:#67c23a; font-weight:600; }
.impl-plan { max-width:500px; margin:0 auto; }
.checklist div { padding:4px 0; }
</style>
