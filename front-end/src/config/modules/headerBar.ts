/**
 * 顶部栏功能配置
 *
 * 统一管理顶部栏各个功能模块的启用状态。
 * 通过修改此配置文件可以快速启用或禁用顶部栏的功能按钮。
 *
 * @module config/headerBar
 * @author Art Design Pro Team
 */

import { HeaderBarFeatureConfig } from '@/types'

/**
 * 顶部栏功能配置对象
 */
export const headerBarConfig: HeaderBarFeatureConfig = {
  menuButton: {
    enabled: true,
    description: '控制左侧菜单的展开/收起按钮'
  },
  refreshButton: {
    enabled: true,
    description: '页面刷新按钮'
  },
  fastEnter: {
    enabled: false,
    description: '模板自带快速入口，链枢不使用'
  },
  breadcrumb: {
    enabled: true,
    description: '面包屑导航，显示当前页面路径'
  },
  globalSearch: {
    enabled: false,
    description: '模板全局搜索（Ctrl+K），链枢不使用'
  },
  fullscreen: {
    enabled: false,
    description: '全屏切换按钮，链枢顶部栏不显示'
  },
  notification: {
    enabled: false,
    description: '模板演示通知铃铛，链枢业务通知在「通知记录」中'
  },
  chat: {
    enabled: false,
    description: '模板演示聊天窗口，链枢业务入口为「AI 助手」'
  },
  language: {
    enabled: false,
    description: '多语言切换，链枢仅使用中文界面'
  },
  settings: {
    enabled: false,
    description: '模板主题设置面板，链枢不使用'
  },
  themeToggle: {
    enabled: false,
    description: '模板明暗主题切换，链枢不使用'
  }
}

export default headerBarConfig
