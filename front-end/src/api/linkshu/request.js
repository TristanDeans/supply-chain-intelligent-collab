import axios from 'axios'
import { ElMessage } from 'element-plus'

/**
 * 统一请求实例：后端返回 AjaxResult{success,code,message,resultObj}，成功时直接返回 resultObj。
 */
const service = axios.create({
  baseURL: '/api',
  timeout: 120000
})

service.interceptors.request.use((config) => {
  const token = localStorage.getItem('linkshu_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

let redirecting = false

service.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body.success === 'boolean') {
      if (body.success) {
        return body.resultObj
      }
      ElMessage.error(body.message || '操作失败')
      return Promise.reject(new Error(body.message || '操作失败'))
    }
    return body
  },
  (error) => {
    const status = error.response && error.response.status
    const message = error.response && error.response.data && error.response.data.message
    if (status === 401) {
      localStorage.removeItem('linkshu_token')
      localStorage.removeItem('linkshu_user')
      // 同步清理模板持久化的登录态（sys-v*.user），避免旧 isLogin 缓存干扰登录页路由守卫
      Object.keys(localStorage)
        .filter((k) => /^sys-v.+-user$/.test(k))
        .forEach((k) => localStorage.removeItem(k))
      if (!redirecting && !location.pathname.startsWith('/login')) {
        redirecting = true
        ElMessage.error('登录已失效，请重新登录')
        const back = location.pathname + location.search
        const suffix = back && back !== '/500' ? `?redirect=${encodeURIComponent(back)}` : ''
        window.setTimeout(() => {
          window.location.replace(`/login${suffix}`)
        }, 300)
      }
    } else if (status === 403) {
      ElMessage.error('没有权限执行该操作')
    } else {
      ElMessage.error(message || '网络请求失败')
    }
    return Promise.reject(error)
  }
)

export default service
