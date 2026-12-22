import request from './request'

export const pageEvaluations = (params) => request.get('/evaluations/page', { params })
export const getEvaluationDetail = (runId) => request.get(`/evaluations/${runId}`)
export const startEvaluation = (data) => request.post('/evaluations/run', data)
export const confirmEvaluation = (runId, comment) =>
  request.post(`/evaluations/${runId}/confirm`, { comment })
export const rejectEvaluation = (runId, comment) =>
  request.post(`/evaluations/${runId}/reject`, { comment })
