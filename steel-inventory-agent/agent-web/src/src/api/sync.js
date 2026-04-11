import request from '@/utils/request'

export const fullSync = (days = 365) => request.post('/sync/full', null, { params: { days } })
export const incrementalSync = (hours = 48) => request.post('/sync/incremental', null, { params: { hours } })
export const syncProducts = () => request.post('/sync/products')
export const syncInventory = () => request.post('/sync/inventory')
export const getSyncLogs = (limit = 50) => request.get('/sync/logs', { params: { limit } })
