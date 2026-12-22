import request from './request'

/** 供应商注册（免登录，multipart：payload JSON + files） */
export const publicApply = (payload, files) => {
  const form = new FormData()
  form.append('payload', JSON.stringify(payload))
  ;(files || []).forEach((file) => form.append('files', file))
  return request.post('/public/supplier/apply', form, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

export const publicCategories = () => request.get('/public/categories')

export const viewPublicQuote = (token) => request.get(`/public/quotes/${token}`)
export const submitPublicQuote = (token, data) => request.post(`/public/quotes/${token}`, data)

export const viewPublicOrder = (token) => request.get(`/public/po/${token}`)
export const acceptPublicOrder = (token) => request.post(`/public/po/${token}/accept`)
export const rejectPublicOrder = (token, reason) =>
  request.post(`/public/po/${token}/reject`, { reason })
export const reschedulePublicOrder = (token, expectedDate, reason) =>
  request.post(`/public/po/${token}/reschedule`, { expectedDate, reason })
