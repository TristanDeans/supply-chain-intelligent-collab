import request from './request'

export const pageReceipts = (params) => request.get('/receipts/page', { params })
export const getReceipt = (id) => request.get(`/receipts/${id}`)
export const createReceipt = (data) => request.post('/receipts', data)
export const confirmReceipt = (id) => request.post(`/receipts/${id}/confirm`)
