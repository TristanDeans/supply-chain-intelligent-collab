/** 金额千分位 */
export function money(value, digits = 2) {
  if (value === null || value === undefined || value === '') return '-'
  const number = Number(value)
  if (Number.isNaN(number)) return String(value)
  return number.toLocaleString('zh-CN', {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits
  })
}

/** 数量：去掉多余小数 0 */
export function qty(value) {
  if (value === null || value === undefined || value === '') return '-'
  const number = Number(value)
  if (Number.isNaN(number)) return String(value)
  return String(Number(number.toFixed(3)))
}

/** 时间格式化：2026-12-19 09:30 */
export function datetime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 16)
}

export function date(value) {
  if (!value) return '-'
  return String(value).slice(0, 10)
}

/** 保存字符串 ID 精度：接口返回的雪花 ID 一律按字符串处理 */
export function idText(value) {
  return value === null || value === undefined ? '-' : String(value)
}

/** 倒计时：返回 "x小时x分x秒" 或 "已超时" */
export function countdown(deadline) {
  if (!deadline) return ''
  const target = new Date(String(deadline).replace(' ', 'T')).getTime()
  if (Number.isNaN(target)) return ''
  const diff = target - Date.now()
  if (diff <= 0) return '已超时'
  const totalSeconds = Math.floor(diff / 1000)
  const hours = Math.floor(totalSeconds / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  if (hours > 0) return `${hours}小时${minutes}分`
  return `${minutes}分${seconds}秒`
}

/** 安全解析 JSON 字符串 */
export function parseJson(text, fallback) {
  if (!text) return fallback
  try {
    return JSON.parse(text)
  } catch (e) {
    return fallback
  }
}
