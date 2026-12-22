import request from './request'

export const pageInquiries = (params) => request.get('/inquiries/page', { params })
export const getInquiry = (id) => request.get(`/inquiries/${id}`)
export const createInquiry = (data) => request.post('/inquiries', data)
export const resendInquiry = (id, supplierId) =>
  request.post(`/inquiries/${id}/resend`, null, { params: { supplierId } })
export const closeInquiry = (id) => request.post(`/inquiries/${id}/close`)
export const manualQuote = (id, data) => request.post(`/inquiries/${id}/quotes/manual`, data)

export const pageNotifications = (params) => request.get('/notifications/page', { params })
export const previewNotification = (id) => request.get(`/notifications/${id}/preview`)
