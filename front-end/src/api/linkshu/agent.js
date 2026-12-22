import request from './request'

/** 新建需求后一键启动 AI 采购流程，返回 { runId, demandId, runStatus } */
export const startAgent = (demandId, data) => request.post(`/agent/demands/${demandId}/start`, data || {})

/** Agent 流程完整视图 */
export const getAgentFlow = (runId) => request.get(`/agent/runs/${runId}`)

/** 告诉 AI 人工决策：{ text, hint?: 'CONFIRM' | 'SELECT' | 'REJECT' } */
export const decideAgent = (runId, data) => request.post(`/agent/runs/${runId}/decision`, data)

/** 等待报价阶段：用已收到的报价立即比价 */
export const finishInquiryEarly = (runId) => request.post(`/agent/runs/${runId}/finish-inquiry`)

/** AI 助手通用问答：{ message, history } → { action, reply, toolsUsed, mode } */
export const chatAgent = (data) => request.post('/agent/chat', data)

/**
 * AI 助手流式问答（SSE over fetch POST）。
 * handlers: { onMeta, onTool, onDelta, onDone, onError }
 */
export async function streamAgentChat(data, handlers = {}) {
  const token = localStorage.getItem('linkshu_token')
  const headers = { 'Content-Type': 'application/json', Accept: 'text/event-stream' }
  if (token) headers.Authorization = `Bearer ${token}`
  const response = await fetch('/api/agent/chat/stream', {
    method: 'POST',
    headers,
    body: JSON.stringify(data)
  })
  if (!response.ok) {
    let message = `AI 助手请求失败（HTTP ${response.status}）`
    try {
      const text = await response.text()
      if (text) {
        const body = JSON.parse(text)
        message = body.message || message
      }
    } catch (e) {
      /* keep default message */
    }
    throw new Error(message)
  }
  const contentType = response.headers.get('content-type') || ''
  if (!response.body || !contentType.includes('text/event-stream')) {
    const text = await response.text()
    let body = null
    try {
      body = JSON.parse(text)
    } catch (e) {
      /* ignore */
    }
    if (body && body.success && body.resultObj) {
      handlers.onDone?.(body.resultObj)
      return body.resultObj
    }
    throw new Error(body?.message || 'AI 助手返回了无法识别的响应')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  let donePayload = null
  let errorMessage = null

  const dispatch = (block) => {
    let eventName = 'message'
    const dataLines = []
    for (const rawLine of block.split('\n')) {
      const line = rawLine.endsWith('\r') ? rawLine.slice(0, -1) : rawLine
      if (line.startsWith('event:')) eventName = line.slice(6).trim()
      else if (line.startsWith('data:')) dataLines.push(line.slice(5).trimStart())
    }
    if (!dataLines.length) return
    let payload
    try {
      payload = JSON.parse(dataLines.join('\n'))
    } catch (e) {
      return
    }
    if (eventName === 'meta') handlers.onMeta?.(payload)
    else if (eventName === 'tool') handlers.onTool?.(payload)
    else if (eventName === 'delta') handlers.onDelta?.(payload.text || '')
    else if (eventName === 'done') {
      donePayload = payload
      handlers.onDone?.(payload)
    } else if (eventName === 'error') {
      errorMessage = payload.message || 'AI 助手处理失败'
      handlers.onError?.(errorMessage)
    }
  }

  while (true) {
    const { value, done } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n')
    let boundary = buffer.indexOf('\n\n')
    while (boundary >= 0) {
      dispatch(buffer.slice(0, boundary))
      buffer = buffer.slice(boundary + 2)
      boundary = buffer.indexOf('\n\n')
    }
  }
  buffer += decoder.decode().replace(/\r\n/g, '\n')
  if (buffer.trim()) dispatch(buffer)
  if (errorMessage) throw new Error(errorMessage)
  return donePayload
}