import { AppRouteRecordRaw } from '@/utils/router'

/**
 * 静态路由配置（不需要权限就能访问的路由）
 *
 * 属性说明：
 * isHideTab: true 表示不在标签页中显示
 */
export const staticRoutes: AppRouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/auth/login/index.vue'),
    meta: { title: '登录', isHideTab: true }
  },
  // 供应商公开页：注册申请、报价、订单确认（邮件链接直达，无需登录）
  {
    path: '/apply',
    name: 'PublicApply',
    component: () => import('@/views/linkshu/public/Apply.vue'),
    meta: { title: '供应商注册', isHideTab: true }
  },
  {
    path: '/quote/:token',
    name: 'PublicQuote',
    component: () => import('@/views/linkshu/public/Quote.vue'),
    meta: { title: '供应商报价', isHideTab: true }
  },
  {
    path: '/po/:token',
    name: 'PublicOrder',
    component: () => import('@/views/linkshu/public/PoConfirm.vue'),
    meta: { title: '采购订单确认', isHideTab: true }
  },
  {
    path: '/403',
    name: 'Exception403',
    component: () => import('@/views/exception/403/index.vue'),
    meta: { title: '403', isHideTab: true }
  },
  {
    path: '/500',
    name: 'Exception500',
    component: () => import('@/views/exception/500/index.vue'),
    meta: { title: '500', isHideTab: true }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'Exception404',
    component: () => import('@/views/exception/404/index.vue'),
    meta: { title: '404', isHideTab: true }
  }
]