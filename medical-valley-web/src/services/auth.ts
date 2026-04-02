/**
 * 认证服务模块
 * 提供登录、登出、会话管理等认证相关功能
 */
import { requestData } from '@/api/http'
import type { AuthSession, LoginPayload, UserInfo } from '@/types/auth'

/** localStorage 存储键名配置 */
const STORAGE_KEYS = {
  token: 'park-token',      // 认证令牌存储键
  userName: 'park-user-name', // 用户名存储键
  userRole: 'park-user-role', // 用户角色存储键
} as const

/**
 * 将认证会话信息持久化到 localStorage
 * @param session - 认证会话对象，包含 token 和用户信息
 */
const persistAuthSession = (session: AuthSession) => {
  if (!session.token || !session.user) {
    clearAuthSession()
    return
  }

  localStorage.setItem(STORAGE_KEYS.token, session.token)
  localStorage.setItem(STORAGE_KEYS.userName, session.user.name)
  localStorage.setItem(STORAGE_KEYS.userRole, session.user.role)
}

/**
 * 从 localStorage 获取已存储的认证会话
 * @returns 认证会话对象
 */
export const getStoredAuthSession = (): AuthSession => {
  const token = localStorage.getItem(STORAGE_KEYS.token)
  const name = localStorage.getItem(STORAGE_KEYS.userName)
  const role = localStorage.getItem(STORAGE_KEYS.userRole)

  return {
    token,
    user: token && name && role ? { name, role } : null,
  }
}

/**
 * 清除 localStorage 中的认证会话信息
 */
export const clearAuthSession = () => {
  localStorage.removeItem(STORAGE_KEYS.token)
  localStorage.removeItem(STORAGE_KEYS.userName)
  localStorage.removeItem(STORAGE_KEYS.userRole)
}

/**
 * 登出操作
 * 调用后端登出接口并清除本地会话
 */
export const logoutSession = async () => {
  try {
    await requestData<null>('/api/auth/logout', {
      method: 'POST',
    })
  } finally {
    clearAuthSession()
  }
}

/**
 * 使用密码登录
 * @param payload - 登录凭证，包含用户名和密码
 * @returns 登录结果，包含成功/失败状态和会话信息或错误消息
 */
export const loginWithPassword = async (payload: LoginPayload) => {
  try {
    const session = await requestData<{ token: string; user: UserInfo }>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
    })

    persistAuthSession(session)

    return {
      success: true as const,
      session,
    }
  } catch (error) {
    return {
      success: false as const,
      message: error instanceof Error ? error.message : '登录失败',
    }
  }
}
