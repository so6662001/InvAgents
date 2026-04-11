<template>
  <div class="page-container">
    <div class="section-title">供应商库存管理</div>
    <div class="filter-bar">
      <el-select v-model="query.supplierId" placeholder="选择供应商" clearable style="width:180px" @change="load">
        <el-option v-for="s in suppliers" :key="s.id" :label="s.supplierName" :value="s.id" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
      <el-button type="success" @click="openForm()"><el-icon><Plus /></el-icon>新增</el-button>
    </div>
    <el-table :data="list" stripe border size="small" v-loading="loading">
      <el-table-column prop="supplierId" label="供应商" width="120">
        <template #default="{row}">{{supplierMap[row.supplierId]||row.supplierId}}</template>
      </el-table-column>
      <el-table-column prop="category" label="品类" width="80" />
      <el-table-column prop="spec" label="规格" width="110" />
      <el-table-column prop="material" label="材质" width="80" />
      <el-table-column prop="producer" label="钢厂" width="80" />
      <el-table-column prop="availableQty" label="可售量(吨)" width="100" align="right" />
      <el-table-column prop="availablePieces" label="可售(件)" width="80" align="right" />
      <el-table-column prop="weightPerPiece" label="件重(吨)" width="80" align="right" />
      <el-table-column prop="pieceLength" label="件长(m)" width="80" align="right" />
      <el-table-column prop="pieceVolume" label="体积(m³)" width="80" align="right" />
      <el-table-column label="操作" width="120" align="center" fixed="right">
        <template #default="{row}">
          <el-button type="primary" link size="small" @click="openForm(row)">编辑</el-button>
          <el-button type="danger" link size="small" @click="doDelete(row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && list.length===0" description="暂无供应商库存" />

    <el-dialog v-model="showForm" :title="editId?'编辑库存':'新增库存'" width="560px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="供应商"><el-select v-model="form.supplierId" style="width:100%"><el-option v-for="s in suppliers" :key="s.id" :label="s.supplierName" :value="s.id" /></el-select></el-form-item>
        <el-row :gutter="12">
          <el-col :span="8"><el-form-item label="品类"><el-input v-model="form.category" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="规格"><el-input v-model="form.spec" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="材质"><el-input v-model="form.material" /></el-form-item></el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8"><el-form-item label="钢厂"><el-input v-model="form.producer" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="可售(吨)"><el-input-number v-model="form.availableQty" :min="0" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="可售(件)"><el-input-number v-model="form.availablePieces" :min="0" style="width:100%" /></el-form-item></el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8"><el-form-item label="件重(吨)"><el-input-number v-model="form.weightPerPiece" :min="0" :step="0.5" :precision="3" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="件长(m)"><el-input-number v-model="form.pieceLength" :min="0" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="体积(m³)"><el-input-number v-model="form.pieceVolume" :min="0" :step="0.01" :precision="3" style="width:100%" /></el-form-item></el-col>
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
import { getSupplierInventory, addSupplierInventory, updateSupplierInventory, deleteSupplierInventory, getSupplierList } from '@/api/procurement'
import { ElMessage, ElMessageBox } from 'element-plus'
const query = ref({ supplierId: null })
const list = ref([])
const suppliers = ref([])
const loading = ref(false)
const saving = ref(false)
const showForm = ref(false)
const editId = ref(null)
const defaultForm = { supplierId:null, category:'', spec:'', material:'', producer:'', availableQty:0, availablePieces:0, weightPerPiece:0, pieceLength:0, pieceVolume:0 }
const form = ref({...defaultForm})
const supplierMap = computed(() => { const m = {}; suppliers.value.forEach(s => m[s.id] = s.supplierName); return m })

const loadSuppliers = async () => { const r = await getSupplierList({}); suppliers.value = r.data || [] }
const load = async () => { loading.value = true; try { const p = {}; if (query.value.supplierId) p.supplierId = query.value.supplierId; const r = await getSupplierInventory(p); list.value = r.data || [] } finally { loading.value = false } }
const openForm = (row) => { if (row) { editId.value = row.id; form.value = {...row} } else { editId.value = null; form.value = {...defaultForm} }; showForm.value = true }
const saveForm = async () => { saving.value = true; try { if (editId.value) await updateSupplierInventory(editId.value, form.value); else await addSupplierInventory(form.value); ElMessage.success('保存成功'); showForm.value = false; load() } finally { saving.value = false } }
const doDelete = async (id) => { await ElMessageBox.confirm('确认删除？','提示',{type:'warning'}); await deleteSupplierInventory(id); ElMessage.success('已删除'); load() }
onMounted(() => { loadSuppliers(); load() })
</script>
