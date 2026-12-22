import request from './request'

export const pageSuppliers = (params) => request.get('/suppliers/page', { params })
export const listAllSuppliers = () => request.get('/suppliers/all')
export const getSupplier = (id) => request.get(`/suppliers/${id}`)
export const changeSupplierStatus = (id, status) =>
  request.put(`/suppliers/${id}/status`, null, { params: { status } })
export const recalculateRating = (id) => request.post(`/suppliers/${id}/rating`)
export const listSupplierRatings = (id) => request.get(`/suppliers/${id}/ratings`)
export const syncSupplierVector = (id) => request.post(`/suppliers/${id}/vector-sync`)

export const pageSupplierApplications = (params) =>
  request.get('/supplier-applications/page', { params })
export const getSupplierApplication = (id) => request.get(`/supplier-applications/${id}`)
export const approveSupplierApplication = (id, comment) =>
  request.post(`/supplier-applications/${id}/approve`, null, { params: { comment } })
export const rejectSupplierApplication = (id, comment) =>
  request.post(`/supplier-applications/${id}/reject`, null, { params: { comment } })
