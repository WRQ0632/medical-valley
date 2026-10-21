import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { settlementLogin, settlementLogout, settlementRegister } from '@/services/settlement'
import type { SettlementLoginResponse } from '@/services/settlement'
import {
  clearSettlementAuthStorage,
  getStoredSettlementAuth,
  persistSettlementAuth,
  SETTLEMENT_AUTH_STORAGE_KEYS,
  type SettlementAuthUser,
} from '@/utils/settlementAuth'

/** 企业端登录态 store，集中管理账号、企业信息及登录/退出生命周期。 */
export const useSettlementAuthStore = defineStore('settlementAuth', () => {
  const initialSession = getStoredSettlementAuth()
  const token = ref<string | null>(initialSession.token)
  const user = ref<SettlementAuthUser | null>(initialSession.user)
  const isLoggedIn = computed(() => !!token.value)

  const acceptSession = (session: SettlementLoginResponse) => {
    persistSettlementAuth(session)
    token.value = session.token
    user.value = session.user
  }

  const login = async (account: string, password: string) => {
    const session = await settlementLogin(account, password)
    acceptSession(session)
    return session
  }

  const register = async (data: Parameters<typeof settlementRegister>[0]) => {
    const session = await settlementRegister(data)
    acceptSession(session)
    return session
  }

  const logout = async () => {
    try {
      await settlementLogout()
    } finally {
      clearSettlementAuthStorage()
      token.value = null
      user.value = null
    }
  }

  /** 同步本地会话，识别 HTTP 401 清理或其它标签页造成的存储变化。 */
  const initAuth = () => {
    const session = getStoredSettlementAuth()
    token.value = session.token
    user.value = session.user
  }

  /** 跨标签切换账号时重载受保护页面，丢弃旧账号缓存的业务状态。 */
  const handleStorageChange = (event: StorageEvent) => {
    if (event.storageArea && event.storageArea !== localStorage) return
    const authKeys = Object.values(SETTLEMENT_AUTH_STORAGE_KEYS) as string[]
    if (event.key !== null && !authKeys.includes(event.key)) return

    const previousToken = token.value
    initAuth()
    if ((event.key !== null && event.key !== SETTLEMENT_AUTH_STORAGE_KEYS.token)
      || previousToken === token.value) return
    if (typeof window === 'undefined') return

    const { pathname } = window.location
    const isSettlementPage = pathname.startsWith('/settlement')
    const isPublicAuthPage = pathname === '/settlement/login' || pathname === '/settlement/register'
    if (!isSettlementPage || isPublicAuthPage) return

    if (token.value) window.location.reload()
    else window.location.replace('/settlement/login')
  }

  if (typeof window !== 'undefined') window.addEventListener('storage', handleStorageChange)

  return { token, user, isLoggedIn, login, register, logout, initAuth }
})
