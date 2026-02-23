import request from '@/utils/request'

export function getOverview() {
  return request.get('/inventory/overview')
}

export function getInventoryList(params) {
  return request.get('/inventory/list', { params })
}

export function getBacklogList(params) {
  return request.get('/inventory/backlog', { params })
}

export function getSlowMovingList(params) {
  return request.get('/inventory/slow-moving', { params })
}

export function getShortageList(params) {
  return request.get('/inventory/shortage', { params })
}

export function getSafetyStockList(params) {
  return request.get('/safety-stock/list', { params })
}

export function calculateSafetyStock() {
  return request.post('/safety-stock/calculate')
}

export function updateCoefficient(data) {
  return request.post('/safety-stock/coefficient', data)
}

export function getLocationSuggestions() {
  return request.get('/location/suggestions')
}

export function optimizeLocations(warehouseCode) {
  return request.post('/location/optimize', null, { params: { warehouseCode } })
}

export function getAlertList(params) {
  return request.get('/alert/list', { params })
}

export function runCheck() {
  return request.post('/alert/check')
}

export function handleAlert(id) {
  return request.post(`/alert/handle/${id}`)
}
