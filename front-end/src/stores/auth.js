import { defineStore } from 'pinia'
import { login as loginApi, logout as logoutApi, getMe } from '@/api/linkshu/auth'

const TOKEN_KEY = 'linkshu_token'
const USER_KEY = 'linkshu_user'

function readUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  } catch (e) {
    return null
  }
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: readUser()
  }),
  getters: {
    permissions: (state) => (state.user && state.user.permissions) || [],
    roles: (state) => (state.user && state.user.roles) || [],
    displayName: (state) => (state.user && (state.user.realName || state.user.username)) || ''
  },
  actions: {
    hasPerm(code) {
      return this.permissions.includes(code)
    },
    hasRole(code) {
      return this.roles.includes(code)
    },
    hasAnyPerm(codes) {
      return (codes || []).some((code) => this.permissions.includes(code))
    },
    saveSession(data) {
      this.token = data.token || this.token
      this.user = {
        userId: data.userId,
        username: data.username,
        realName: data.realName,
        roles: data.roles || [],
        permissions: data.permissions || []
      }
      localStorage.setItem(TOKEN_KEY, this.token)
      localStorage.setItem(USER_KEY, JSON.stringify(this.user))
    },
    async login(form) {
      const data = await loginApi(form)
      this.saveSession(data)
      return data
    },
    async loadMe() {
      const me = await getMe()
      this.user = me
      localStorage.setItem(USER_KEY, JSON.stringify(me))
      return me
    },
    async logout() {
      try {
        await logoutApi()
      } catch (e) {
        // 登出接口失败不影响本地清理
      }
      this.clear()
    },
    clear() {
      this.token = ''
      this.user = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    }
  }
})
