import request from './request'

export const getCategoryTree = () => request.get('/categories/tree')
export const getPublicCategories = () => request.get('/public/categories')
export const pageCategories = (params) => request.get('/categories/page', { params })

export const pageMaterials = (params) => request.get('/materials/page', { params })
export const listAllMaterials = () => request.get('/materials/all')

export const listActiveWarehouses = () => request.get('/warehouses/all')
export const pageWarehouses = (params) => request.get('/warehouses/page', { params })
export const createWarehouse = (data) => request.post('/warehouses', data)
export const updateWarehouse = (data) => request.put('/warehouses', data)
