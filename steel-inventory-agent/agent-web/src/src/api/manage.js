import request from '@/utils/request'

// 市场报价
export const getMarketPriceList = (params) => request.get('/market/price/list', { params })
export const addMarketPrice = (data) => request.post('/market/price', data)
export const addMarketPriceBatch = (data) => request.post('/market/price/batch', data)
export const deleteMarketPrice = (id) => request.delete(`/market/price/${id}`)

// 运输路线
export const getShippingRouteList = (params) => request.get('/shipping-route/list', { params })
export const addShippingRoute = (data) => request.post('/shipping-route', data)
export const updateShippingRoute = (id, data) => request.put(`/shipping-route/${id}`, data)
export const deleteShippingRoute = (id) => request.delete(`/shipping-route/${id}`)

// 商品
export const getProductList = (params) => request.get('/product/list', { params })
export const getProductDetail = (id) => request.get(`/product/${id}`)
export const addProduct = (data) => request.post('/product', data)
export const updateProduct = (id, data) => request.put(`/product/${id}`, data)
export const deleteProduct = (id) => request.delete(`/product/${id}`)

// 仓库库位
export const getLocationList = (params) => request.get('/warehouse/location/list', { params })
export const addLocation = (data) => request.post('/warehouse/location', data)
export const updateLocation = (id, data) => request.put(`/warehouse/location/${id}`, data)
export const deleteLocation = (id) => request.delete(`/warehouse/location/${id}`)

// 企业/租户
export const getTenantList = () => request.get('/tenant/list')
export const getTenantDetail = (id) => request.get(`/tenant/${id}`)
export const addTenant = (data) => request.post('/tenant', data)
export const updateTenant = (id, data) => request.put(`/tenant/${id}`, data)
export const toggleTenant = (id) => request.post(`/tenant/${id}/toggle`)
