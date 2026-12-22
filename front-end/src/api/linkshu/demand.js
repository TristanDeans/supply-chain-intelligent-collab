import request from './request'

export const pageDemands = (params) => request.get('/demands/page', { params })
export const getDemand = (id) => request.get(`/demands/${id}`)
export const createDemand = (data) => request.post('/demands', data)
export const updateDemand = (id, data) => request.put(`/demands/${id}`, data)
export const updateDemandItems = (id, items) => request.put(`/demands/${id}/items`, items)
export const parseDemand = (id) => request.post(`/demands/${id}/parse`)
export const cancelDemand = (id) => request.post(`/demands/${id}/cancel`)
export const deleteDemand = (id) => request.delete(`/demands/${id}`)
