import request from '@/utils/request'

export function previewReplenish(data) {
  return request.post('/replenish/preview', data)
}

export function createRequisition(data) {
  return request.post('/requisition/create', data)
}

export function getRequisitionList(params) {
  return request.get('/requisition/list', { params })
}

export function getRequisitionDetail(id) {
  return request.get(`/requisition/${id}`)
}

export function submitRequisition(id) {
  return request.post(`/requisition/${id}/submit`)
}

export function approveRequisition(id) {
  return request.post(`/requisition/${id}/approve`)
}

export function rejectRequisition(id) {
  return request.post(`/requisition/${id}/reject`)
}

export function addMarketPrice(data) {
  return request.post('/market/price', data)
}

export function getMarketTrends(categories) {
  return request.get('/market/trends', { params: { categories } })
}
