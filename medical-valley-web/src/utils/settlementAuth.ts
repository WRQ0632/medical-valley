/** 企业端会话及个人信息的本地存储边界。园区端使用独立的存储键。 */
export const SETTLEMENT_AUTH_STORAGE_KEYS = {
  token: 'settlement-token',
  userName: 'settlement-user-name',
  userCompany: 'settlement-user-company',
  user: 'settlement-user',
} as const

export interface SettlementAuthUser {
  passwordChangeRequired?: boolean
  account: string
  enterpriseName: string
  enterpriseUserId?: number
}

export interface SettlementAuthSession {
  token: string | null
  user: SettlementAuthUser | null
}

const parseUser = (value: string | null): SettlementAuthUser | null => {
  if (!value) return null
  try {
    const parsed: unknown = JSON.parse(value)
    if (!parsed || typeof parsed !== 'object') return null
    const user = parsed as Partial<SettlementAuthUser>
    if (typeof user.account !== 'string' || typeof user.enterpriseName !== 'string') return null
    return {
      account: user.account,
      enterpriseName: user.enterpriseName,
      ...(typeof user.enterpriseUserId === 'number' ? { enterpriseUserId: user.enterpriseUserId } : {}),
    }
  } catch {
    return null
  }
}

/** 恢复企业端会话；兼容早期只保存账号、企业名而未保存完整用户对象的记录。 */
export const getStoredSettlementAuth = (): SettlementAuthSession => {
  const token = localStorage.getItem(SETTLEMENT_AUTH_STORAGE_KEYS.token)
  if (!token) return { token: null, user: null }

  const storedUser = parseUser(localStorage.getItem(SETTLEMENT_AUTH_STORAGE_KEYS.user))
  if (storedUser) return { token, user: storedUser }

  const account = localStorage.getItem(SETTLEMENT_AUTH_STORAGE_KEYS.userName)
  const enterpriseName = localStorage.getItem(SETTLEMENT_AUTH_STORAGE_KEYS.userCompany)
  return {
    token,
    user: account || enterpriseName
      ? { account: account ?? '', enterpriseName: enterpriseName ?? '' }
      : null,
  }
}

/** 登录和注册成功后统一写入企业端会话及展示信息。 */
export const persistSettlementAuth = (session: SettlementAuthSession) => {
  if (!session.token || !session.user) {
    clearSettlementAuthStorage()
    return
  }
  localStorage.setItem(SETTLEMENT_AUTH_STORAGE_KEYS.token, session.token)
  localStorage.setItem(SETTLEMENT_AUTH_STORAGE_KEYS.userName, session.user.account)
  localStorage.setItem(SETTLEMENT_AUTH_STORAGE_KEYS.userCompany, session.user.enterpriseName)
  localStorage.setItem(SETTLEMENT_AUTH_STORAGE_KEYS.user, JSON.stringify(session.user))
}

/** 清理企业端所有持久会话字段，不触碰园区端认证数据。 */
export const clearSettlementAuthStorage = () => {
  Object.values(SETTLEMENT_AUTH_STORAGE_KEYS).forEach(key => localStorage.removeItem(key))
}

/**
 * 处理企业端请求的 401。
 * 仅当失败请求使用的仍是当前 token 时才清会话，防止迟到响应注销新会话。
 */
export const handleSettlementUnauthorized = (token: string | null) => {
  if (!token || localStorage.getItem(SETTLEMENT_AUTH_STORAGE_KEYS.token) !== token) return

  clearSettlementAuthStorage()
  if (typeof window === 'undefined') return

  const { pathname } = window.location
  const isSettlementPage = pathname.startsWith('/settlement')
  const isPublicAuthPage = pathname === '/settlement/login' || pathname === '/settlement/register'
  if (isSettlementPage && !isPublicAuthPage) window.location.replace('/settlement/login')
}

export const getSettlementToken = () => localStorage.getItem(SETTLEMENT_AUTH_STORAGE_KEYS.token)
