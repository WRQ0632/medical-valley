import { ref, computed } from 'vue'
import { defineStore } from 'pinia'
import { loginWithPassword, getStoredAuthSession, logoutSession } from '@/services/auth'
import type { UserInfo } from '@/types/auth'

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(getStoredAuthSession().token)
  const userInfo = ref<UserInfo | null>(null)

  const isLoggedIn = computed(() => !!token.value)

  const login = async (username: string, password: string) => {
    const result = await loginWithPassword({ username, password })

    if (!result.success) {
      return result
    }

    token.value = result.session.token
    userInfo.value = result.session.user

    return { success: true as const }
  }

  const logout = async () => {
    await logoutSession()
    token.value = null
    userInfo.value = null
  }

  const initAuth = () => {
    const savedSession = getStoredAuthSession()

    if (savedSession.token && savedSession.user) {
      token.value = savedSession.token
      userInfo.value = savedSession.user
    }
  }

  return {
    token,
    userInfo,
    isLoggedIn,
    login,
    logout,
    initAuth,
  }
})
