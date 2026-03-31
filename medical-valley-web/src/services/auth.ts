import { requestData } from '@/api/http'
import type { AuthSession, LoginPayload, UserInfo } from '@/types/auth'

const STORAGE_KEYS = {
  token: 'park-token',
  userName: 'park-user-name',
  userRole: 'park-user-role',
} as const

const persistAuthSession = (session: AuthSession) => {
  if (!session.token || !session.user) {
    clearAuthSession()
    return
  }

  localStorage.setItem(STORAGE_KEYS.token, session.token)
  localStorage.setItem(STORAGE_KEYS.userName, session.user.name)
  localStorage.setItem(STORAGE_KEYS.userRole, session.user.role)
}

export const getStoredAuthSession = (): AuthSession => {
  const token = localStorage.getItem(STORAGE_KEYS.token)
  const name = localStorage.getItem(STORAGE_KEYS.userName)
  const role = localStorage.getItem(STORAGE_KEYS.userRole)

  return {
    token,
    user: token && name && role ? { name, role } : null,
  }
}

export const clearAuthSession = () => {
  localStorage.removeItem(STORAGE_KEYS.token)
  localStorage.removeItem(STORAGE_KEYS.userName)
  localStorage.removeItem(STORAGE_KEYS.userRole)
}

export const logoutSession = async () => {
  try {
    await requestData<null>('/api/auth/logout', {
      method: 'POST',
    })
  } finally {
    clearAuthSession()
  }
}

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
