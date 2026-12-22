import { AppRouteRecord } from '@/types/router'

/**
 * 链枢业务路由（前端模式）
 * - 每个一级分组 path 均为 /app（Layout 容器），子路由使用相对路径
 * - meta.perms：权限码，由 MenuProcessor 按后端返回的 permissions 过滤
 * - meta.isHide：不在侧栏菜单显示（详情页）
 * - meta.activePath：详情页高亮的父级菜单
 */

const PERM_DEMAND = 'demand:read'
const PERM_SUPPLIER_READ = 'supplier:read'
const PERM_SUPPLIER_AUDIT = 'supplier:audit'
const PERM_EVALUATION = 'evaluation:run'
const PERM_RECEIPT = 'receipt:confirm'
const PERM_STOCK = 'stock:view'
const PERM_AUDIT = 'audit:view'

export const workbenchRoutes: AppRouteRecord = {
  name: 'Workbench',
  path: '/app',
  component: '/index/index',
  redirect: '/app/dashboard',
  meta: { title: '工作台', icon: 'ri:dashboard-line' },
  children: [
    {
      path: 'dashboard',
      name: 'Dashboard',
      component: '/linkshu/Dashboard',
      meta: { title: '看板', icon: 'ri:pie-chart-2-line', fixedTab: true }
    },
    {
      path: 'todos',
      name: 'TodoList',
      component: '/linkshu/todo/TodoList',
      meta: { title: '我的待办', icon: 'ri:list-check-2', perms: PERM_DEMAND } as any
    },
    {
      path: 'profile',
      name: 'UserProfile',
      component: '/linkshu/Profile',
      meta: { title: '个人中心', icon: 'ri:user-3-line', isHide: true } as any
    }
  ]
}

export const procureRoutes: AppRouteRecord = {
  name: 'Procure',
  path: '/app',
  component: '/index/index',
  meta: { title: '采购协同', icon: 'ri:shopping-cart-2-line' },
  children: [
    {
      path: 'demands',
      name: 'DemandList',
      component: '/linkshu/demand/DemandList',
      meta: { title: '采购需求', icon: 'ri:file-list-3-line', perms: PERM_DEMAND } as any
    },
    {
      path: 'demands/:id',
      name: 'DemandDetail',
      component: '/linkshu/demand/DemandDetail',
      meta: {
        title: '需求详情',
        isHide: true,
        isHideTab: true,
        activePath: '/app/demands',
        perms: PERM_DEMAND
      } as any
    },
    {
      path: 'agent-chat',
      name: 'AgentChat',
      component: '/linkshu/agent/AgentChat',
      meta: { title: 'AI 助手', icon: 'ri:chat-smile-2-line' } as any
    },
    {
      path: 'agent',
      name: 'AgentList',
      component: '/linkshu/agent/AgentList',
      meta: { title: 'AI 采购流程', icon: 'ri:flow-chart', perms: PERM_EVALUATION } as any
    },
    {
      path: 'agent/:runId',
      name: 'AgentFlow',
      component: '/linkshu/agent/AgentFlow',
      meta: {
        title: 'AI 采购工作台',
        isHide: true,
        isHideTab: true,
        activePath: '/app/agent',
        perms: PERM_EVALUATION
      } as any
    },
    {
      path: 'inquiries',
      name: 'InquiryList',
      component: '/linkshu/inquiry/InquiryList',
      meta: { title: '询价管理', icon: 'ri:megaphone-line', perms: PERM_DEMAND } as any
    },
    {
      path: 'inquiries/:id',
      name: 'InquiryDetail',
      component: '/linkshu/inquiry/InquiryDetail',
      meta: {
        title: '询价详情',
        isHide: true,
        isHideTab: true,
        activePath: '/app/inquiries',
        perms: PERM_DEMAND
      } as any
    },
    {
      path: 'evaluations/:runId',
      name: 'EvaluationDetail',
      component: '/linkshu/evaluation/EvaluationDetail',
      meta: {
        title: 'AI 评估',
        isHide: true,
        isHideTab: true,
        activePath: '/app/demands',
        perms: PERM_EVALUATION
      } as any
    },
    {
      path: 'orders',
      name: 'OrderList',
      component: '/linkshu/order/OrderList',
      meta: { title: '采购订单', icon: 'ri:file-paper-2-line', perms: PERM_DEMAND } as any
    },
    {
      path: 'orders/:id',
      name: 'OrderDetail',
      component: '/linkshu/order/OrderDetail',
      meta: {
        title: '订单详情',
        isHide: true,
        isHideTab: true,
        activePath: '/app/orders',
        perms: PERM_DEMAND
      } as any
    }
  ]
}

export const supplierRoutes: AppRouteRecord = {
  name: 'Supplier',
  path: '/app',
  component: '/index/index',
  meta: { title: '供应商', icon: 'ri:building-2-line' },
  children: [
    {
      path: 'suppliers',
      name: 'SupplierList',
      component: '/linkshu/supplier/SupplierList',
      meta: { title: '供应商列表', icon: 'ri:team-line', perms: PERM_SUPPLIER_READ } as any
    },
    {
      path: 'suppliers/:id',
      name: 'SupplierDetail',
      component: '/linkshu/supplier/SupplierDetail',
      meta: {
        title: '供应商详情',
        isHide: true,
        isHideTab: true,
        activePath: '/app/suppliers',
        perms: PERM_SUPPLIER_READ
      } as any
    },
    {
      path: 'supplier-applications',
      name: 'SupplierAudit',
      component: '/linkshu/supplier/SupplierAudit',
      meta: { title: '供应商审核', icon: 'ri:shield-check-line', perms: PERM_SUPPLIER_AUDIT } as any
    }
  ]
}

export const stockRoutes: AppRouteRecord = {
  name: 'Stock',
  path: '/app',
  component: '/index/index',
  meta: { title: '库存', icon: 'ri:stack-line', perms: PERM_STOCK } as any,
  children: [
    {
      path: 'stock',
      name: 'StockList',
      component: '/linkshu/stock/StockList',
      meta: { title: '库存三口径', icon: 'ri:database-2-line', perms: PERM_STOCK } as any
    },
    {
      path: 'warehouses',
      name: 'WarehouseList',
      component: '/linkshu/stock/WarehouseList',
      meta: { title: '仓库管理', icon: 'ri:home-8-line', perms: PERM_STOCK } as any
    }
  ]
}

export const receiptRoutes: AppRouteRecord = {
  name: 'Receipt',
  path: '/app',
  component: '/index/index',
  meta: { title: '到货验收', icon: 'ri:truck-line', perms: PERM_RECEIPT } as any,
  children: [
    {
      path: 'receipts',
      name: 'ReceiptList',
      component: '/linkshu/receipt/ReceiptList',
      meta: { title: '验收单', icon: 'ri:inbox-archive-line', perms: PERM_RECEIPT } as any
    },
    {
      path: 'receipts/:id',
      name: 'ReceiptDetail',
      component: '/linkshu/receipt/ReceiptDetail',
      meta: {
        title: '到货详情',
        isHide: true,
        isHideTab: true,
        activePath: '/app/receipts',
        perms: PERM_RECEIPT
      } as any
    }
  ]
}

export const systemRoutes: AppRouteRecord = {
  name: 'SystemCenter',
  path: '/app',
  component: '/index/index',
  meta: { title: '系统', icon: 'ri:settings-3-line' },
  children: [
    {
      path: 'notifications',
      name: 'NotificationList',
      component: '/linkshu/notification/NotificationList',
      meta: { title: '通知记录', icon: 'ri:notification-3-line' }
    },
    {
      path: 'audit-logs',
      name: 'AuditLogList',
      component: '/linkshu/audit/AuditLogList',
      meta: { title: '审计日志', icon: 'ri:file-shield-2-line', perms: PERM_AUDIT } as any
    },
    {
      path: 'users',
      name: 'UserList',
      component: '/linkshu/user/UserList',
      meta: { title: '用户管理', icon: 'ri:user-settings-line' }
    }
  ]
}