<template>
  <div class="page-container">
    <div class="section-title">供应商报价管理</div>
    <div class="filter-bar">
      <el-select v-model="query.supplierId" placeholder="选择供应商" clearable style="width:180px" @change="load">
        <el-option v-for="s in suppliers" :key="s.id" :label="s.supplierName" :value="s.id" />
      </el-select>
      <el-input v-model="query.spec" placeholder="搜索规格" clearable style="width:160px" @keyup.enter="load" />
      <el-button type="primary" @click="load">查询</el-button>
      <el-button type="success" @click="openForm()"><el-icon><Plus /></el-icon>新增报价</el-button>
    </div>
    <el-table :data="list" stripe border size="small" v-loading="loading">
      <el-table-column prop="supplierId" label="供应商" width="120">
        <template #default="{row}">{{supplierMap[row.supplierId]||row.supplierId}}</template>
      </el-table-column>
      <el-table-column prop="category" label="品类" width="80" />
      <el-table-column prop="spec" label="规格" width="110" />
      <el-table-column prop="material" label="材质" width="80" />
      <el-table-column prop="wallThickness" label="壁厚" width="70" align="right" />
      <el-table-column prop="basePrice" label="现款价" width="90" align="right">
        <template #default="{row}"><span style="color:#409eff;font-weight:600">{{row.basePrice}}</span></template>
      </el-table-column>
      <el-table-column prop="acceptancePrice" label="承兑价" width="90" align="right" />
      <el-table-column prop="creditPrice" label="赊销价" width="90" align="right" />
      <el-table-column prop="processingFee" label="加工费" width="80" align="right">
        <template #default="{row}"><span v-if="row.processingFee>0" style="color:#e6a23c">{{row.processingFee}}</span><span v-else>0</span></template>
      </el-table-column>
      <el-table-column prop="priceDate" label="报价日期" width="100" />
      <el-table-column prop="validUntil" label="有效期" width="100" />
      <el-table-column label="操作" width="120" align="center" fixed="right">
        <template #default="{row}">
          <el-button type="primary" link size="small" @click="openForm(row)">编辑</el-button>
          <el-button type="danger" link size="small" @click="doDelete(row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && list.length===0" description="暂无报价数据" />

    <el-dialog v-model="showForm" :title="editId?'编辑报价':'新增报价'" width="560px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="供应商">
          <el-select v-model="form.supplierId" style="width:100%">
            <el-option v-for="s in suppliers" :key="s.id" :label="s.supplierName" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="8"><el-form-item label="品类"><el-input v-model="form.category" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="规格"><el-input v-model="form.spec" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="材质"><el-input v-model="form.material" /></el-form-item></el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="壁厚mm"><el-input-number v-model="form.wallThickness" :min="0" :step="0.1" :precision="2" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="负差"><el-input-number v-model="form.tolerance" :step="0.01" :precision="3" style="width:100%" /></el-form-item></el-col>
        </el-row>
        <el-divider content-position="left">价格信息</el-divider>
        <el-row :gutter="12">
          <el-col :span="8"><el-form-item label="现款价"><el-input-number v-model="form.basePrice" :min="0" :step="10" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="承兑价"><el-input-number v-model="form.acceptancePrice" :min="0" :step="10" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="赊销价"><el-input-number v-model="form.creditPrice" :min="0" :step="10" style="width:100%" /></el-form-item></el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8"><el-form-item label="加工费"><el-input-number v-model="form.processingFee" :min="0" :step="10" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="报价日"><el-date-picker v-model="form.priceDate" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="有效期"><el-date-picker v-model="form.validUntil" type="date" value-format="YYYY-MM-DD" style="width:100%" /></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="showForm=false">取消</el-button>
        <el-button type="primary" @click="saveForm" :loading="saving">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { ref, onMounted, computed } from 'vue'
import { getSupplierPrice, addSupplierPrice, updateSupplierPrice, deleteSupplierPrice, getSupplierList } from '@/api/procurement'
import { ElMessage, ElMessageBox } from 'element-plus'
const query = ref({ supplierId: null, spec: '' })
const list = ref([])
const suppliers = ref([])
const loading = ref(false)
const saving = ref(false)
const showForm = ref(false)
const editId = ref(null)
const defaultForm = { supplierId:null, category:'', spec:'', material:'', wallThickness:0, tolerance:0, basePrice:0, acceptancePrice:0, creditPrice:0, processingFee:0, priceDate:'', validUntil:'' }
const form = ref({...defaultForm})
const supplierMap = computed(() => { const m = {}; suppliers.value.forEach(s => m[s.id] = s.supplierName); return m })

const loadSuppliers = async () => { const r = await getSupplierList({}); suppliers.value = r.data || [] }
const load = async () => { loading.value = true; try { const p = {}; if (query.value.supplierId) p.supplierId = query.value.supplierId; if (query.value.spec) p.spec = query.value.spec; const r = await getSupplierPrice(p); list.value = r.data || [] } finally { loading.value = false } }
const openForm = (row) => { if (row) { editId.value = row.id; form.value = {...row} } else { editId.value = null; form.value = {...defaultForm} }; showForm.value = true }
const saveForm = async () => { saving.value = true; try { if (editId.value) await updateSupplierPrice(editId.value, form.value); else await addSupplierPrice(form.value); ElMessage.success('保存成功'); showForm.value = false; load() } finally { saving.value = false } }
const doDelete = async (id) => { await ElMessageBox.confirm('确认删除？','提示',{type:'warning'}); await deleteSupplierPrice(id); ElMessage.success('已删除'); load() }
onMounted(() => { loadSuppliers(); load() })
</script>
