<template>
  <div class="page-container">
    <div class="section-title">价格矩阵模板管理</div>

    <el-tabs v-model="tab">
      <!-- 模板列表 -->
      <el-tab-pane label="模板列表" name="list">
        <div class="filter-bar">
          <el-button type="success" @click="openCreateTemplate"><el-icon><Plus /></el-icon>新建模板</el-button>
        </div>
        <el-table :data="templates" stripe border size="small" v-loading="loading">
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="templateName" label="模板名称" min-width="160" />
          <el-table-column prop="category" label="品类" width="100" />
          <el-table-column prop="rowDimension" label="行维度" width="100">
            <template #default="{row}">{{ dimLabel(row.rowDimension) }}</template>
          </el-table-column>
          <el-table-column prop="subDimension" label="子维度" width="100">
            <template #default="{row}">{{ subDimLabel(row.subDimension) }}</template>
          </el-table-column>
          <el-table-column prop="supplierIds" label="供应商ID" min-width="140" show-overflow-tooltip />
          <el-table-column prop="creator" label="创建人" width="80" />
          <el-table-column prop="createTime" label="创建时间" width="160" />
          <el-table-column label="操作" width="200" align="center" fixed="right">
            <template #default="{row}">
              <el-button type="primary" link size="small" @click="editRows(row)">配置规格</el-button>
              <el-button type="success" link size="small" @click="previewMatrix(row.id)">预览矩阵</el-button>
              <el-button type="danger" link size="small" @click="doDeleteTemplate(row.id)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!loading && templates.length===0" description="暂无价格矩阵模板，点击'新建模板'创建" />
      </el-tab-pane>

      <!-- 规格配置（选中模板后显示） -->
      <el-tab-pane :label="currentTemplate ? '规格配置 - ' + currentTemplate.templateName : '规格配置'" name="rows" :disabled="!currentTemplate">
        <template v-if="currentTemplate">
          <el-alert type="info" :closable="false" style="margin-bottom:16px">
            模板：<b>{{ currentTemplate.templateName }}</b> | 品类：{{ currentTemplate.category }} |
            行维度：{{ dimLabel(currentTemplate.rowDimension) }} |
            子维度：{{ subDimLabel(currentTemplate.subDimension) }}
          </el-alert>

          <div class="filter-bar">
            <el-button type="success" @click="openAddRow"><el-icon><Plus /></el-icon>添加规格行</el-button>
            <el-button type="primary" @click="previewMatrix(currentTemplate.id)">预览矩阵</el-button>
          </div>

          <el-table :data="rows" stripe border size="small" v-loading="rowLoading">
            <el-table-column prop="rowOrder" label="排序" width="60" align="center" />
            <el-table-column prop="specPattern" label="规格/规格组" min-width="160">
              <template #default="{row}"><b>{{ row.specPattern }}</b></template>
            </el-table-column>
            <el-table-column prop="subLabel" label="子维度标签" width="140">
              <template #default="{row}">{{ row.subLabel || '--' }}</template>
            </el-table-column>
            <el-table-column prop="subMin" label="最小值" width="90" align="right">
              <template #default="{row}">{{ row.subMin != null ? row.subMin : '--' }}</template>
            </el-table-column>
            <el-table-column prop="subMax" label="最大值" width="90" align="right">
              <template #default="{row}">{{ row.subMax != null ? row.subMax : '--' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120" align="center">
              <template #default="{row}">
                <el-button type="primary" link size="small" @click="openEditRow(row)">编辑</el-button>
                <el-button type="danger" link size="small" @click="doDeleteRow(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!rowLoading && rows.length===0" description="暂无规格行，点击'添加规格行'配置" />
        </template>
      </el-tab-pane>

      <!-- 矩阵预览 -->
      <el-tab-pane label="矩阵预览" name="preview" :disabled="!matrixData.rows || !matrixData.rows.length">
        <template v-if="matrixData.rows && matrixData.rows.length">
          <el-alert type="success" :closable="false" style="margin-bottom:16px">
            {{ matrixData.templateName }} | {{ matrixData.category }} |
            供应商数：{{ matrixData.supplierIds?.length || 0 }}
          </el-alert>
          <el-table :data="matrixData.rows" stripe border size="small">
            <el-table-column prop="specPattern" label="规格" width="130" fixed>
              <template #default="{row}"><b>{{ row.specPattern }}</b></template>
            </el-table-column>
            <el-table-column prop="subLabel" label="子维度" width="130" fixed>
              <template #default="{row}">{{ row.subLabel || '--' }}</template>
            </el-table-column>
            <el-table-column v-for="sid in matrixData.supplierIds" :key="sid"
              :label="matrixData.supplierNames[sid] || ('供应商#'+sid)" width="110" align="right">
              <template #default="{row}">
                <template v-if="row.prices[sid] != null">
                  <span :class="isMinInRow(row, sid) ? 'price-min' : isMaxInRow(row, sid) ? 'price-max' : ''">
                    {{ row.prices[sid] }}
                  </span>
                  <div v-if="row.quantities && row.quantities[sid] > 0" class="qty-hint">
                    {{ row.quantities[sid].toFixed(0) }}吨
                  </div>
                </template>
                <span v-else class="no-price">--</span>
              </template>
            </el-table-column>
          </el-table>
          <div class="legend">
            <span class="price-min">■ 最低价</span>
            <span class="price-max">■ 最高价</span>
            <span class="no-price">-- 无报价/无库存</span>
          </div>
        </template>
        <el-empty v-else description="请先选择模板并点击'预览矩阵'" />
      </el-tab-pane>
    </el-tabs>

    <!-- 新建模板弹窗 -->
    <el-dialog v-model="showTemplateForm" title="新建价格矩阵模板" width="520px">
      <el-form :model="tplForm" label-width="90px">
        <el-form-item label="模板名称">
          <el-input v-model="tplForm.templateName" placeholder="如：焊管价格矩阵" />
        </el-form-item>
        <el-form-item label="品类">
          <el-select v-model="tplForm.category" placeholder="选择品类" style="width:100%">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="行维度">
          <el-radio-group v-model="tplForm.rowDimension">
            <el-radio value="SPEC">规格</el-radio>
            <el-radio value="SPEC_GROUP">规格组</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="子维度">
          <el-radio-group v-model="tplForm.subDimension">
            <el-radio value="WALL_THICKNESS">壁厚区间</el-radio>
            <el-radio value="TOLERANCE">负差区间</el-radio>
            <el-radio value="NONE">无</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="供应商">
          <el-select v-model="selectedSuppliers" multiple placeholder="选择供应商" style="width:100%">
            <el-option v-for="s in suppliers" :key="s.id" :label="s.supplierName" :value="s.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showTemplateForm=false">取消</el-button>
        <el-button type="primary" @click="saveTemplate" :loading="saving">创建</el-button>
      </template>
    </el-dialog>

    <!-- 添加/编辑规格行弹窗 -->
    <el-dialog v-model="showRowForm" :title="editRowId ? '编辑规格行' : '添加规格行'" width="480px">
      <el-form :model="rowForm" label-width="100px">
        <el-form-item label="规格/规格组">
          <el-input v-model="rowForm.specPattern" placeholder="如：20×20 或 Φ16-25" />
        </el-form-item>
        <template v-if="currentTemplate && currentTemplate.subDimension !== 'NONE'">
          <el-form-item label="子维度标签">
            <el-input v-model="rowForm.subLabel" :placeholder="subDimPlaceholder" />
          </el-form-item>
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="最小值">
                <el-input-number v-model="rowForm.subMin" :step="0.1" :precision="3" style="width:100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="最大值">
                <el-input-number v-model="rowForm.subMax" :step="0.1" :precision="3" style="width:100%" />
              </el-form-item>
            </el-col>
          </el-row>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="showRowForm=false">取消</el-button>
        <el-button type="primary" @click="saveRow" :loading="saving">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { getMatrixTemplates, createMatrix, getMatrixData, getSupplierList } from '@/api/procurement'
import request from '@/utils/request'
import { ElMessage, ElMessageBox } from 'element-plus'

const categories = ['螺纹钢','线材','热轧卷板','冷轧卷板','中厚板','型钢','管材','不锈钢','焊管','方管','镀锌管']
const tab = ref('list')
const loading = ref(false)
const rowLoading = ref(false)
const saving = ref(false)
const templates = ref([])
const suppliers = ref([])
const selectedSuppliers = ref([])
const currentTemplate = ref(null)
const rows = ref([])
const matrixData = ref({})
const showTemplateForm = ref(false)
const showRowForm = ref(false)
const editRowId = ref(null)

const defaultTplForm = { templateName:'', category:'管材', rowDimension:'SPEC', subDimension:'WALL_THICKNESS' }
const tplForm = ref({...defaultTplForm})
const defaultRowForm = { specPattern:'', subLabel:'', subMin:null, subMax:null }
const rowForm = ref({...defaultRowForm})

const dimLabel = (d) => ({SPEC:'规格',SPEC_GROUP:'规格组'}[d]||d)
const subDimLabel = (d) => ({WALL_THICKNESS:'壁厚区间',TOLERANCE:'负差区间',NONE:'无'}[d]||d)
const subDimPlaceholder = computed(() => {
  if (!currentTemplate.value) return ''
  return currentTemplate.value.subDimension === 'WALL_THICKNESS' ? '如：壁厚0.5-0.8' : '如：负差-0.05~-0.02'
})

const loadTemplates = async () => {
  loading.value = true
  try {
    const r = await getMatrixTemplates()
    templates.value = r.data || []
  } finally { loading.value = false }
}

const loadSuppliers = async () => {
  const r = await getSupplierList({})
  suppliers.value = r.data || []
}

const openCreateTemplate = () => {
  tplForm.value = {...defaultTplForm}
  selectedSuppliers.value = []
  showTemplateForm.value = true
}

const saveTemplate = async () => {
  if (!tplForm.value.templateName) return ElMessage.warning('请输入模板名称')
  if (!selectedSuppliers.value.length) return ElMessage.warning('请选择至少一个供应商')
  saving.value = true
  try {
    const data = {
      template: {
        ...tplForm.value,
        supplierIds: selectedSuppliers.value.join(',')
      },
      rows: []
    }
    await createMatrix(data)
    ElMessage.success('模板创建成功，请配置规格行')
    showTemplateForm.value = false
    loadTemplates()
  } finally { saving.value = false }
}

const doDeleteTemplate = async (id) => {
  await ElMessageBox.confirm('删除模板将同时删除其下所有规格行，确认？', '提示', { type: 'warning' })
  await request.delete(`/procurement/matrix/template/${id}`)
  ElMessage.success('已删除')
  if (currentTemplate.value && currentTemplate.value.id === id) {
    currentTemplate.value = null
    rows.value = []
  }
  loadTemplates()
}

// ---- 规格行管理 ----
const editRows = async (tpl) => {
  currentTemplate.value = tpl
  tab.value = 'rows'
  await loadRows()
}

const loadRows = async () => {
  if (!currentTemplate.value) return
  rowLoading.value = true
  try {
    const r = await request.get(`/procurement/matrix/${currentTemplate.value.id}/rows`)
    rows.value = r.data || []
  } finally { rowLoading.value = false }
}

const openAddRow = () => {
  editRowId.value = null
  rowForm.value = {...defaultRowForm}
  showRowForm.value = true
}

const openEditRow = (row) => {
  editRowId.value = row.id
  rowForm.value = { specPattern: row.specPattern, subLabel: row.subLabel, subMin: row.subMin, subMax: row.subMax }
  showRowForm.value = true
}

const saveRow = async () => {
  if (!rowForm.value.specPattern) return ElMessage.warning('请输入规格')
  saving.value = true
  try {
    const data = { ...rowForm.value, templateId: currentTemplate.value.id, rowOrder: rows.value.length }
    if (editRowId.value) {
      await request.put(`/procurement/matrix/row/${editRowId.value}`, data)
    } else {
      await request.post('/procurement/matrix/row', data)
    }
    ElMessage.success('保存成功')
    showRowForm.value = false
    loadRows()
  } finally { saving.value = false }
}

const doDeleteRow = async (id) => {
  await ElMessageBox.confirm('确认删除该规格行？', '提示', { type: 'warning' })
  await request.delete(`/procurement/matrix/row/${id}`)
  ElMessage.success('已删除')
  loadRows()
}

// ---- 矩阵预览 ----
const previewMatrix = async (templateId) => {
  const r = await getMatrixData(templateId)
  matrixData.value = r.data || {}
  tab.value = 'preview'
}

const isMinInRow = (row, sid) => {
  const vals = Object.entries(row.prices).filter(([, v]) => v != null).map(([, v]) => Number(v))
  return vals.length > 0 && Number(row.prices[sid]) === Math.min(...vals)
}
const isMaxInRow = (row, sid) => {
  const vals = Object.entries(row.prices).filter(([, v]) => v != null).map(([, v]) => Number(v))
  return vals.length > 1 && Number(row.prices[sid]) === Math.max(...vals)
}

onMounted(() => { loadTemplates(); loadSuppliers() })
</script>

<style lang="scss" scoped>
.price-min { color: #67c23a; font-weight: 700; }
.price-max { color: #f56c6c; }
.no-price { color: #c0c4cc; }
.qty-hint { font-size: 11px; color: #909399; }
.legend {
  margin-top: 12px; font-size: 12px; display: flex; gap: 16px; color: #606266;
  span { display: flex; align-items: center; gap: 4px; }
}
</style>
