import request from '@/utils/request'

// 供应商
export const getSupplierList = (params) => request.get('/supplier/list', { params })
export const addSupplier = (data) => request.post('/supplier', data)
export const updateSupplier = (id, data) => request.put(`/supplier/${id}`, data)
export const deleteSupplier = (id) => request.delete(`/supplier/${id}`)

// 供应商库存
export const getSupplierInventory = (params) => request.get('/supplier/inventory', { params })
export const addSupplierInventory = (data) => request.post('/supplier/inventory', data)
export const updateSupplierInventory = (id, data) => request.put(`/supplier/inventory/${id}`, data)
export const deleteSupplierInventory = (id) => request.delete(`/supplier/inventory/${id}`)

// 供应商报价
export const getSupplierPrice = (params) => request.get('/supplier/price', { params })
export const addSupplierPrice = (data) => request.post('/supplier/price', data)
export const updateSupplierPrice = (id, data) => request.put(`/supplier/price/${id}`, data)
export const deleteSupplierPrice = (id) => request.delete(`/supplier/price/${id}`)

// 结算/返利/车辆
export const getSettlementList = () => request.get('/supplier/settlement')
export const addSettlement = (data) => request.post('/supplier/settlement', data)
export const getRebateList = (params) => request.get('/supplier/rebate', { params })
export const addRebate = (data) => request.post('/supplier/rebate', data)
export const getVehicleList = () => request.get('/supplier/vehicle')
export const addVehicle = (data) => request.post('/supplier/vehicle', data)

// 采购配货
export const generatePlan = (reqId) => request.post(`/procurement/plan/${reqId}`)
export const getMatrixTemplates = () => request.get('/procurement/matrix/templates')
export const createMatrix = (data) => request.post('/procurement/matrix/template', data)
export const getMatrixData = (templateId) => request.get(`/procurement/matrix/${templateId}`)
export const quickPrice = (keyword) => request.get('/procurement/quick-price', { params: { keyword } })
