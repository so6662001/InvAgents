<template>
  <div class="page-container">
    <div class="section-title">返利政策管理</div>
    <div class="filter-bar">
      <el-select v-model="query.supplierId" placeholder="选择供应商" clearable style="width:180px" @change="load">
        <el-option v-for="s in suppliers" :key="s.id" :label="s.supplierName" :value="s.id" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <el-button type="success" @click="showForm=true"><el-icon><Plus /></el-icon>新增返利</el-button>
    </div>
    <el-table :data="list" stripe border size="small" v-loading="loading">
      <el-table-column prop="supplierId" label="供应商" width="120">
        <template #default="{row}">{{supplierMap[row.supplierId]||row.supplierId}}</template>
      </el-table-column>
      <el-table-column prop="category" label="品类" width="90"><template #default="{row}">{{row.category||'全品类'}}</template></el-table-column>
      <el-table-column prop="minQty" label="起始吨位" width="100" align="right" />
      <el-table-column prop="maxQty" label="截止吨位" width="100" align="right" />
      <el-table-column prop="rebatePerTon" label="返利(元/吨)" width="110" align="right">
        <template #default="{row}"><span style="color:#67c23a;font-weight:700">{{row.rebatePerTon}}</span></template>
      </el-table-column>
      <el-table-column prop="rebateType" label="类型" width="90" align="center">
        <template #default="{row}"><el-tag size="small">{{typeLabel(row.rebateType)}}</el-tag></template>
      </el-table-column>
      <el-table-column prop="validStart" label="有效起" width="100" />
      <el-table-column prop="validEnd" label="有效止" width="100" />
    </el-table>
    <el-empty v-if="!loading && list.length===0" description="暂无返利政策" />
    <el-dialog v-model="showForm" title="新增返利政策" width="480px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="供应商"><el-select v-model="form.supplierId" style="width:100%"><el-option v-for="s in suppliers" :key="s.id" :label="s.supplierName" :value="s.id" /></el-select></el-form-item>
        <el-form-item label="品类"><el-input v-model="form.category" placeholder="不填=全品类" /></el-form-item>
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="起始吨位"><el-input-number v-model="form.minQty" :min="0" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="截止吨位"><el-input-number v-model="form.maxQty" :min="0" style="width:100%" /></el-form-item></el-col>
        </el-row>
        <el-form-item label="返利(元/吨)"><el-input-number v-model="form.rebatePerTon" :min="0" :step="5" style="width:100%" /></el-form-item>
        <el-form-item label="类型"><el-select v-model="form.rebateType" style="width:100%"><el-option label="单次" value="PER_ORDER"/><el-option label="月度" value="MONTHLY"/><el-option label="季度" value="QUARTERLY"/></el-select></el-form-item>
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="有效起始"><el-date-picker v-model="form.validStart" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="有效截止"><el-date-picker v-model="form.validEnd" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer><el-button @click="showForm=false">取消</el-button><el-button type="primary" @click="save" :loading="saving">保存</el-button></template>
    </el-dialog>
  </div>
</template>
<script setup>
import { ref, onMounted, computed } from 'vue'
import { getRebateList, addRebate, getSupplierList } from '@/api/procurement'
import { ElMessage } from 'element-plus'
const query = ref({ supplierId: null })
const list = ref([]); const suppliers = ref([]); const loading = ref(false); const saving = ref(false); const showForm = ref(false)
const form = ref({ supplierId:null, category:'', minQty:0, maxQty:999999, rebatePerTon:0, rebateType:'MONTHLY', validStart:'', validEnd:'' })
const supplierMap = computed(() => { const m = {}; suppliers.value.forEach(s => m[s.id] = s.supplierName); return m })
const typeLabel = (t) => ({PER_ORDER:'单次',MONTHLY:'月度',QUARTERLY:'季度'}[t]||t)
const loadSuppliers = async () => { const r = await getSupplierList({}); suppliers.value = r.data||[] }
const load = async () => { loading.value=true; try { const p = {}; if(query.value.supplierId) p.supplierId=query.value.supplierId; const r = await getRebateList(p); list.value=r.data||[] } finally { loading.value=false } }
const save = async () => { saving.value=true; try { await addRebate(form.value); ElMessage.success('保存成功'); showForm.value=false; load() } finally { saving.value=false } }
onMounted(() => { loadSuppliers(); load() })
</script>
