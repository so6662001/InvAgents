import request from '@/utils/request'

export const getLoadingPlans = (params) => request.get('/loading/plans', { params })
export const getLoadingDetail = (id) => request.get(`/loading/plans/${id}/items`)
export const confirmPlan = (id) => request.post(`/loading/plans/${id}/confirm`)
export const submitFeedback = (id, data) => request.post(`/loading/plans/${id}/feedback`, data)
export const getLoadingHistory = (params) => request.get('/loading/history', { params })
export const getRecommend = (params) => request.get('/loading/history/recommend', { params })
