import { AppRouteRecord } from '@/types/router'
import { workbenchRoutes, procureRoutes, supplierRoutes, stockRoutes, receiptRoutes, systemRoutes } from './linkshu'

/**
 * 链枢路由模块
 */
export const routeModules: AppRouteRecord[] = [
  workbenchRoutes,
  procureRoutes,
  receiptRoutes,
  supplierRoutes,
  stockRoutes,
  systemRoutes
]