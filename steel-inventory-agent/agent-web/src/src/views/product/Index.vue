<template>
  <div class="page-container">
    <div class="section-title">商品管理</div>
    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="搜索商品名称/编码/规格" clearable style="width: 240px" @keyup.enter="search" />
      <el-select v-model="query.category" placeholder="品类" clearable style="width: 120px" @change="search">
        <el-option v-for="c in cats" :key="c" :label="c" :value="c" />
      </el-select>
      <el-button type="primary" @click="search">查询</el-button>
      <el-button type="success" @click="openForm()"><el-icon><Plus /></el-icon>新增</el-button>
    </div>

    <el-table :data="list" stripe border size="small" v-loading="loading">
      <el-table-column prop="productCode" label="编码" width="100" />
      <el-table-column prop="productName" label="名称" min-width="180" show-overflow-tooltip />
      <el-table-column prop="category" label="品类" width="90" />
      <el-table-column prop="spec" label="规格" width="110" />
      <el-table-column prop="material" label="材质" width="90" />
      <el-table-column prop="producer" label="钢厂" width="90" />
      <el-table-column prop="unit" label="单位" width="50" align="center" />
      <el-table-column prop="weightPerBundle" label="件重(吨)" width="90" align="right" />
      <el-table-column prop="piecesPerBundle" label="件装(支)" width="90" align="right" />
      <el-table-column prop="minOrderBundles" label="最小起订" width="80" align="center" />
      <el-table-column label="操作" width="120" align="center" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="openForm(row)">编辑</el-button>
          <el-button type="danger" link size="small" @click="doDelete(row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div style="margin-top:12px;display:flex;justify-content:flex-end">
      <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[20,50,100]" layout="total, sizes, prev, pager, next" @size-change="search" @current-change="search" />
    </div>

    <el-dialog v-model="showForm" :title="editingId ? '编辑商品' : '新增商品'" width="560px">
      <el-form :model="form" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12"><el-form-item label="商品编码"><el-input v-model="form.productCode" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="品类"><el-select v-model="form.category" style="width:100%"><el-option v-for="c in cats" :key="c" :label="c" :value="c" /></el-select></el-form-item></el-col>
        </el-row>
        <el-form-item label="商品名称"><el-input v-model="form.productName" /></el-form-item>
        <el-row :gutter="16">
          <el-col :span="12"><el-form-item label="规格"><el-input v-model="form.spec" placeholder="如 Φ16×9m" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="材质"><el-input v-model="form.material" placeholder="如 HRB400E" /></el-form-item></el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12"><el-form-item label="钢厂"><el-input v-model="form.producer" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="单位"><el-input v-model="form.unit" placeholder="吨" /></el-form-item></el-col>
        </el-row>
        <el-divider content-position="left">件装信息</el-divider>
        <el-row :gutter="16">
          <el-col :span="8"><el-form-item label="件重(吨)"><el-input-number v-model="form.weightPerBundle" :min="0" :step="0.5" :precision="3" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="件装(支)"><el-input-number v-model="form.piecesPerBundle" :min="1" style="width:100%" /></el-form-item></el-col>
          <el-col :span="8"><el-form-item label="最小起订"><el-input-number v-model="form.minOrderBundles" :min="1" style="width:100%" /></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="showForm = false">取消</el-button>
        <el-button type="primary" @click="submitForm" :loading="submitting">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getProductList, addProduct, updateProduct, deleteProduct } from '@/api/manage'
import { ElMessage, ElMessageBox } from 'element-plus'

const cats = ['螺纹钢','线材','热轧卷板','冷轧卷板','中厚板','型钢','管材','不锈钢']
const query = ref({ page: 1, size: 20, keyword: '', category: '' })
const list = ref([])
const total = ref(0)
const loading = ref(false)
const showForm = ref(false)
const submitting = ref(false)
const editingId = ref(null)
const defaultForm = { productCode:'', productName:'', category:'螺纹钢', spec:'', material:'', producer:'', unit:'吨', weightPerBundle: 2.5, piecesPerBundle: 100, minOrderBundles: 1 }
const form = ref({ ...defaultForm })

const search = async () => {
  loading.value = true
  try {
    const params = { page: query.value.page, size: query.value.size }
    if (query.value.keyword) params.keyword = query.value.keyword
    if (query.value.category) params.category = query.value.category
    const res = await getProductList(params)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally { loading.value = false }
}

const openForm = (row) => {
  if (row) { editingId.value = row.id; form.value = { ...row } }
  else { editingId.value = null; form.value = { ...defaultForm } }
  showForm.value = true
}

const submitForm = async () => {
  submitting.value = true
  try {
    if (editingId.value) await updateProduct(editingId.value, form.value)
    else await addProduct(form.value)
    ElMessage.success('保存成功')
    showForm.value = false
    search()
  } finally { submitting.value = false }
}

const doDelete = async (id) => {
  await ElMessageBox.confirm('确认删除？', '提示', { type: 'warning' })
  await deleteProduct(id)
  ElMessage.success('已删除')
  search()
}

onMounted(search)
</script>
