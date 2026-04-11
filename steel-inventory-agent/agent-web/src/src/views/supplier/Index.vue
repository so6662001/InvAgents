<template>
  <div class="page-container">
    <div class="section-title">供应商管理</div>
    <el-tabs v-model="tab">
      <el-tab-pane label="供应商档案" name="supplier">
        <div class="filter-bar">
          <el-input v-model="query.keyword" placeholder="搜索供应商" clearable style="width:200px" @keyup.enter="loadSuppliers" />
          <el-button type="primary" @click="loadSuppliers">查询</el-button>
          <el-button type="success" @click="openSupplierForm()"><el-icon><Plus /></el-icon>新增</el-button>
        </div>
        <el-table :data="suppliers" stripe border size="small" v-loading="loading">
          <el-table-column prop="supplierCode" label="编码" width="90" />
          <el-table-column prop="supplierName" label="名称" min-width="160" />
          <el-table-column prop="region" label="区域" width="90" />
          <el-table-column prop="supplierType" label="类型" width="80" align="center">
            <template #default="{row}"><el-tag size="small">{{row.supplierType==='MILL'?'钢厂':'贸易商'}}</el-tag></template>
          </el-table-column>
          <el-table-column prop="defaultSettlement" label="默认结算" width="100" />
          <el-table-column prop="creditBalance" label="余款" width="100" align="right" />
          <el-table-column prop="contactPerson" label="联系人" width="80" />
          <el-table-column prop="phone" label="电话" width="120" />
          <el-table-column label="操作" width="120" align="center" fixed="right">
            <template #default="{row}">
              <el-button type="primary" link size="small" @click="openSupplierForm(row)">编辑</el-button>
              <el-button type="danger" link size="small" @click="doDeleteSupplier(row.id)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!loading && suppliers.length===0" description="暂无供应商" />
      </el-tab-pane>
      <el-tab-pane label="结算方式" name="settlement">
        <el-button type="success" size="small" @click="showSettlementForm=true" style="margin-bottom:12px"><el-icon><Plus /></el-icon>新增</el-button>
        <el-table :data="settlements" stripe border size="small">
          <el-table-column prop="settlementType" label="编码" width="140" />
          <el-table-column prop="settlementName" label="名称" width="160" />
          <el-table-column prop="costRate" label="年化成本率(%)" width="130" align="right" />
          <el-table-column prop="termDays" label="账期(天)" width="100" align="center" />
          <el-table-column prop="enabled" label="状态" width="70" align="center">
            <template #default="{row}"><el-tag :type="row.enabled?'success':'info'" size="small">{{row.enabled?'启用':'禁用'}}</el-tag></template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="车辆配置" name="vehicle">
        <el-button type="success" size="small" @click="showVehicleForm=true" style="margin-bottom:12px"><el-icon><Plus /></el-icon>新增</el-button>
        <el-table :data="vehicles" stripe border size="small">
          <el-table-column prop="vehicleName" label="车型" width="140" />
          <el-table-column prop="maxWeight" label="最大载重(吨)" width="120" align="right" />
          <el-table-column prop="maxLength" label="车长(米)" width="90" align="right" />
          <el-table-column prop="maxVolume" label="容积(m³)" width="90" align="right" />
          <el-table-column prop="maxSuppliers" label="最大供应商数" width="120" align="center" />
        </el-table>
      </el-tab-pane>
    </el-tabs>
    <!-- 供应商表单弹窗 -->
    <el-dialog v-model="showSupplierForm" :title="editId?'编辑供应商':'新增供应商'" width="520px">
      <el-form :model="sForm" label-width="90px">
        <el-form-item label="编码"><el-input v-model="sForm.supplierCode" /></el-form-item>
        <el-form-item label="名称"><el-input v-model="sForm.supplierName" /></el-form-item>
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="区域"><el-input v-model="sForm.region" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="类型"><el-select v-model="sForm.supplierType" style="width:100%"><el-option label="钢厂" value="MILL"/><el-option label="贸易商" value="TRADER"/></el-select></el-form-item></el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="联系人"><el-input v-model="sForm.contactPerson" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="电话"><el-input v-model="sForm.phone" /></el-form-item></el-col>
        </el-row>
        <el-form-item label="默认结算"><el-input v-model="sForm.defaultSettlement" placeholder="如CASH/ACCEPTANCE_6M" /></el-form-item>
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="授信额度"><el-input-number v-model="sForm.creditLimit" :min="0" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="当前余款"><el-input-number v-model="sForm.creditBalance" style="width:100%" /></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="showSupplierForm=false">取消</el-button>
        <el-button type="primary" @click="saveSupplier" :loading="saving">保存</el-button>
      </template>
    </el-dialog>
    <!-- 结算方式弹窗 -->
    <el-dialog v-model="showSettlementForm" title="新增结算方式" width="400px">
      <el-form :model="stForm" label-width="100px">
        <el-form-item label="编码"><el-input v-model="stForm.settlementType" placeholder="如ACCEPTANCE_6M" /></el-form-item>
        <el-form-item label="名称"><el-input v-model="stForm.settlementName" placeholder="如6个月银行承兑" /></el-form-item>
        <el-form-item label="年化成本(%)"><el-input-number v-model="stForm.costRate" :min="0" :step="0.5" :precision="2" style="width:100%" /></el-form-item>
        <el-form-item label="账期(天)"><el-input-number v-model="stForm.termDays" :min="0" style="width:100%" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showSettlementForm=false">取消</el-button>
        <el-button type="primary" @click="saveSettlement" :loading="saving">保存</el-button>
      </template>
    </el-dialog>
    <!-- 车辆弹窗 -->
    <el-dialog v-model="showVehicleForm" title="新增车型" width="400px">
      <el-form :model="vForm" label-width="110px">
        <el-form-item label="车型名称"><el-input v-model="vForm.vehicleName" placeholder="如13米平板" /></el-form-item>
        <el-form-item label="车型编码"><el-input v-model="vForm.vehicleType" /></el-form-item>
        <el-form-item label="最大载重(吨)"><el-input-number v-model="vForm.maxWeight" :min="1" style="width:100%" /></el-form-item>
        <el-form-item label="车长(米)"><el-input-number v-model="vForm.maxLength" :min="1" style="width:100%" /></el-form-item>
        <el-form-item label="容积(m³)"><el-input-number v-model="vForm.maxVolume" :min="0" style="width:100%" /></el-form-item>
        <el-form-item label="最大供应商数"><el-input-number v-model="vForm.maxSuppliers" :min="1" :max="10" style="width:100%" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showVehicleForm=false">取消</el-button>
        <el-button type="primary" @click="saveVehicle" :loading="saving">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { getSupplierList, addSupplier, updateSupplier, deleteSupplier, getSettlementList, addSettlement, getVehicleList, addVehicle } from '@/api/procurement'
import { ElMessage, ElMessageBox } from 'element-plus'
const tab = ref('supplier')
const query = ref({ keyword: '' })
const suppliers = ref([])
const settlements = ref([])
const vehicles = ref([])
const loading = ref(false)
const saving = ref(false)
const showSupplierForm = ref(false)
const showSettlementForm = ref(false)
const showVehicleForm = ref(false)
const editId = ref(null)
const sForm = ref({ supplierCode:'', supplierName:'', region:'', supplierType:'TRADER', contactPerson:'', phone:'', defaultSettlement:'CASH', creditLimit:0, creditBalance:0 })
const stForm = ref({ settlementType:'', settlementName:'', costRate:0, termDays:0 })
const vForm = ref({ vehicleType:'', vehicleName:'', maxWeight:33, maxLength:13, maxVolume:50, maxSuppliers:3 })

const loadSuppliers = async () => { loading.value=true; try { const r = await getSupplierList(query.value); suppliers.value = r.data||[] } finally { loading.value=false } }
const loadSettlements = async () => { const r = await getSettlementList(); settlements.value = r.data||[] }
const loadVehicles = async () => { const r = await getVehicleList(); vehicles.value = r.data||[] }

const openSupplierForm = (row) => { if(row){editId.value=row.id;sForm.value={...row}}else{editId.value=null;sForm.value={supplierCode:'',supplierName:'',region:'',supplierType:'TRADER',contactPerson:'',phone:'',defaultSettlement:'CASH',creditLimit:0,creditBalance:0}} showSupplierForm.value=true }
const saveSupplier = async () => { saving.value=true; try { if(editId.value) await updateSupplier(editId.value,sForm.value); else await addSupplier(sForm.value); ElMessage.success('保存成功'); showSupplierForm.value=false; loadSuppliers() } finally { saving.value=false } }
const doDeleteSupplier = async (id) => { await ElMessageBox.confirm('确认删除？','提示',{type:'warning'}); await deleteSupplier(id); ElMessage.success('已删除'); loadSuppliers() }
const saveSettlement = async () => { saving.value=true; try { await addSettlement(stForm.value); ElMessage.success('保存成功'); showSettlementForm.value=false; loadSettlements() } finally { saving.value=false } }
const saveVehicle = async () => { saving.value=true; try { await addVehicle(vForm.value); ElMessage.success('保存成功'); showVehicleForm.value=false; loadVehicles() } finally { saving.value=false } }

onMounted(() => { loadSuppliers(); loadSettlements(); loadVehicles() })
</script>
