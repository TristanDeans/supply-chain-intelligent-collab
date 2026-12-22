import request from './request'

export const pageOrders = (params) => request.get('/orders/page', { params })
export const getOrder = (id) => request.get(`/orders/${id}`)
export const listOrderTodos = () => request.get('/orders/todos')
export const createOrder = (data) => request.post('/orders', data)
export const sendOrder = (id) => request.post(`/orders/${id}/send`)
export const approveOrder = (id) => request.post(`/orders/${id}/approve`)
export const closeOrder = (id, reason) => request.post(`/orders/${id}/close`, { reason })
export const sendFallbackOrder = (id) => request.post(`/orders/${id}/fallback`)
