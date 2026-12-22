/** 状态字典：value -> { text, type }，type 对应 el-tag 的 type */

export const DEMAND_STATUS = {
  DRAFT: { text: '草稿', type: 'info' },
  PARSED: { text: '已解析', type: 'primary' },
  INQUIRING: { text: '询价中', type: 'warning' },
  EVALUATED: { text: '待确认', type: 'warning' },
  ORDERED: { text: '已下单', type: 'success' },
  CANCELLED: { text: '已取消', type: 'info' }
}

export const INQUIRY_STATUS = {
  CREATED: { text: '已创建', type: 'info' },
  SENT: { text: '已发送', type: 'primary' },
  PARTIAL: { text: '部分回价', type: 'warning' },
  READY: { text: '报价齐全', type: 'success' },
  EVALUATED: { text: '已评估', type: 'primary' },
  APPROVED: { text: '已确认', type: 'success' },
  TIMEOUT: { text: '已超时', type: 'danger' },
  CANCELLED: { text: '已取消', type: 'info' }
}

export const RUN_STATUS = {
  RUNNING: { text: '运行中', type: 'primary' },
  WAITING_QUOTES: { text: '等报价', type: 'warning' },
  WAITING_HUMAN: { text: '待人工确认', type: 'warning' },
  COMPLETED: { text: '已完成', type: 'success' },
  FAILED: { text: '失败', type: 'danger' },
  NO_SUPPLIER: { text: '无候选供应商', type: 'danger' },
  NEED_MANUAL: { text: '需人工处理', type: 'danger' },
  REJECTED: { text: '已驳回', type: 'danger' }
}

export const ORDER_STATUS = {
  DRAFT: { text: '草稿', type: 'info' },
  PENDING_APPROVAL: { text: '待二次确认', type: 'warning' },
  APPROVED: { text: '已审批', type: 'primary' },
  SENT: { text: '已发送待确认', type: 'warning' },
  ACCEPTED: { text: '已接受', type: 'success' },
  SHIPPED: { text: '已发货', type: 'primary' },
  PARTIALLY_RECEIVED: { text: '部分到货', type: 'warning' },
  RECEIVED: { text: '已收货', type: 'success' },
  CLOSED: { text: '已关闭', type: 'info' },
  REJECTED: { text: '已拒绝', type: 'danger' },
  EXPIRED: { text: '已超时', type: 'danger' },
  NEED_MANUAL: { text: '需人工处理', type: 'danger' }
}

export const ORDER_SOURCE = {
  SYSTEM: { text: 'AI 下单', type: 'primary' },
  PHONE: { text: '电话单', type: 'warning' },
  MANUAL: { text: '手工单', type: 'info' }
}

export const RECEIPT_STATUS = {
  CREATED: { text: '待检', type: 'warning' },
  INSPECTING: { text: '检验中', type: 'primary' },
  PASSED: { text: '合格', type: 'success' },
  PARTIAL_PASS: { text: '部分合格', type: 'warning' },
  REJECTED: { text: '不合格', type: 'danger' },
  STOCKED: { text: '已入库', type: 'success' }
}

export const SUPPLIER_STATUS = {
  PENDING_REVIEW: { text: '待审核', type: 'warning' },
  ACTIVE: { text: '启用', type: 'success' },
  REJECTED: { text: '已驳回', type: 'danger' },
  INACTIVE: { text: '停用', type: 'info' },
  BLACKLIST: { text: '拉黑', type: 'danger' }
}

export const RATING_TAG = {
  NEW: { text: '新供应商', type: 'primary' },
  NORMAL: { text: '正常', type: 'success' }
}

export const APPLICATION_STATUS = {
  PENDING: { text: '待审核', type: 'warning' },
  APPROVED: { text: '已通过', type: 'success' },
  REJECTED: { text: '已驳回', type: 'danger' }
}

export const SEND_STATUS = {
  PENDING: { text: '待发送', type: 'info' },
  SENT: { text: '已发送', type: 'success' },
  FAILED: { text: '失败', type: 'danger' }
}

export const NOTIFY_STATUS = {
  PENDING: { text: '待发送', type: 'info' },
  SENT: { text: '成功', type: 'success' },
  FAILED: { text: '失败', type: 'danger' },
  SKIPPED: { text: '未启用SMTP', type: 'info' }
}

export const NOTIFY_BIZ_TYPE = {
  INQUIRY_SEND: { text: '询价邀请' },
  PO_SEND: { text: '订单发送' },
  PO_REMIND: { text: '订单提醒' },
  PO_CLOSE: { text: '订单关闭' },
  SUPPLIER_APPLY_RECEIVED: { text: '入驻申请受理' },
  SUPPLIER_APPLY_APPROVED: { text: '入驻审核通过' }
}

export const SCALE = {
  SMALL: '小型',
  MEDIUM: '中型',
  LARGE: '大型'
}

export const STOCK_BUCKET = {
  ON_HAND: '在库',
  IN_TRANSIT: '在途',
  PENDING: '待检'
}

export const QUAL_TYPE = {
  BUSINESS_LICENSE: '营业执照',
  ISO9001: 'ISO9001 质量体系',
  ISO14001: 'ISO14001 环境体系',
  TAX_REGISTRATION: '税务登记',
  OTHER: '其他'
}

export function dictLabel(map, value) {
  if (!value) return '-'
  const hit = map[value]
  return hit ? hit.text : value
}

export function dictType(map, value) {
  const hit = map && map[value]
  return hit ? hit.type : 'info'
}

export function dictOptions(map) {
  return Object.keys(map).map((key) => ({ value: key, label: map[key].text || map[key] }))
}
