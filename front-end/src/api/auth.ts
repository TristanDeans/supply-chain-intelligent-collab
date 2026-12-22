import lr from '@/api/linkshu/request'

const TOKEN_KEY = 'linkshu_token'
const USER_KEY = 'linkshu_user'

/**
 * 登录（对接链枢后端 /auth/login）
 * 后端返回：{ token, userId, username, realName, roles, permissions }
 */
export async function fetchLogin(params: any) {
  const data: any = await lr.post('/auth/login', {
    username: params?.userName ?? params?.username,
    password: params?.password
  })
  const user = {
    userId: data.userId,
    username: data.username,
    realName: data.realName,
    roles: data.roles || [],
    permissions: data.permissions || []
  }
  localStorage.setItem(TOKEN_KEY, data.token || '')
  localStorage.setItem(USER_KEY, JSON.stringify(user))
  return {
    token: data.token,
    refreshToken: data.token
  }
}

/**
 * 获取当前登录用户信息（对接链枢后端 /auth/me）
 */
export async function fetchGetUserInfo() {
  const me: any = await lr.get('/auth/me')
  const user = {
    userId: me.userId,
    username: me.username,
    realName: me.realName,
    roles: me.roles || [],
    permissions: me.permissions || []
  }
  localStorage.setItem(USER_KEY, JSON.stringify(user))
  return {
    userId: me.userId,
    username: me.username,
    realName: me.realName,
    userName: me.realName || me.username,
    roles: me.roles || [],
    permissions: me.permissions || [],
    buttons: me.permissions || [],
    email: ''
  }
}