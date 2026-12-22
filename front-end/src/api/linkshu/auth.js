import request from './request'

export const login = (data) => request.post('/auth/login', data)
export const logout = () => request.post('/auth/logout')
export const getMe = () => request.get('/auth/me')

export const pageUsers = (params) => request.get('/users/page', { params })
export const getUser = (id) => request.get(`/users/${id}`)
export const createUser = (data) => request.post('/users', data)
export const updateUser = (id, data) => request.put(`/users/${id}`, data)
export const changeUserStatus = (id, status) =>
  request.put(`/users/${id}/status`, null, { params: { status } })
export const resetUserPassword = (id, password) =>
  request.put(`/users/${id}/password`, null, { params: { password } })
export const getUserRoles = (id) => request.get(`/users/${id}/roles`)

export const listRoles = () => request.get('/roles')
export const pageRoles = (params) => request.get('/roles/page', { params })
export const getRolePermissions = (id) => request.get(`/roles/${id}/permissions`)
export const updateRolePermissions = (id, data) => request.put(`/roles/${id}/permissions`, data)

export const pageAuditLogs = (params) => request.get('/audit-logs/page', { params })
