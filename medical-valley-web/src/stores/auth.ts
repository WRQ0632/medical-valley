/**
 * 认证状态管理模块
 * 使用 Pinia 管理用户的认证状态和登录操作
 */
import { ref, computed } from 'vue'
import { defineStore } from 'pinia'
import { loginWithPassword, getStoredAuthSession, logoutSession } from '@/services/auth'
import type { UserInfo } from '@/types/auth'

/**
 * 认证状态管理Store
 * 负责处理用户登录、登出和认证状态初始化
 */
export const useAuthStore = defineStore('auth', () => {
  /** 认证令牌 */
  const token = ref<string | null>(getStoredAuthSession().token)

  /** 用户信息 */
  const userInfo = ref<UserInfo | null>(null)

  /** 是否已登录（计算属性） */
  const isLoggedIn = computed(() => !!token.value)

  /**
   * 用户登录
   * @param username - 用户名
   * @param password - 密码
   * @returns 登录结果
   */
  const login = async (username: string, password: string) => {
    const result = await loginWithPassword({ username, password })

    if (!result.success) {
      return result
    }

    token.value = result.session.token
    userInfo.value = result.session.user

    return { success: true as const }
  }

  /**
   * 用户登出
   * 调用后端登出接口并清除本地状态
   */
  const logout = async () => {
    await logoutSession()
    token.value = null
    userInfo.value = null
  }

  /**
   * 初始化认证状态
   * 从 localStorage 恢复已保存的会话信息
   */
  const initAuth = () => {
    const savedSession = getStoredAuthSession()

    if (savedSession.token && savedSession.user) {
      token.value = savedSession.token
      userInfo.value = savedSession.user
    }
  }

  return {
    token,            // 认证令牌
    userInfo,         // 用户信息
    isLoggedIn,       // 是否已登录
    login,            // 登录方法
    logout,           // 登出方法
    initAuth,         // 初始化方法
  }
})
