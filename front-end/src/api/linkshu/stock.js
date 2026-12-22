import request from './request'

export const listStock = (params) => request.get('/stock/page', { params })
export const listMovements = (params) => request.get('/stock/movements', { params })
export const adjustStock = (data) => request.post('/stock/adjust', data)
export const rebuildStock = (data) => request.post('/stock/rebuild', data || {})
