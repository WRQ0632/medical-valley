/**
 * 路由模块
 * 创建 Vue Router 实例并配置路由守卫
 */
import { createRouter, createWebHistory } from 'vue-router'
import { routes } from './routes'
import type { RoleCode } from './routes'
import { useAuthStore } from '@/stores/auth'
import { useSettlementAuthStore } from '@/stores/settlementAuth'

/**
 * 创建路由实例
 * 使用 HTML5 History 模式
 */
const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
})

/**
 * 路由前置守卫
 * 处理认证检查和页面访问控制
 */
router.beforeEach((to, from, next) => {
  const authStore = useAuthStore()
  const settlementAuth = useSettlementAuthStore()
  settlementAuth.initAuth()

  // 初始化认证状态（从 localStorage 恢复会话）
  // 注意：store 创建时 token 已从 localStorage 恢复但 userInfo 为 null，
  // 刷新页面后 isLoggedIn=true 而 userInfo=null，会导致角色校验误判，故此处也要补恢复
  if (!authStore.isLoggedIn || !authStore.userInfo) {
    authStore.initAuth()
  }

  // 判断目标路由是否需要认证
  // 园区管理端路由（登录页除外）需要园区认证
  const requiresParkAuth = to.path.startsWith('/park') && !to.path.startsWith('/park/login')
  // 企业端路由（登录页和注册页除外）需要企业端认证
  const requiresSettlementAuth = to.path.startsWith('/settlement') &&
    !to.path.startsWith('/settlement/login') &&
    !to.path.startsWith('/settlement/register')

  // 根据路由类型进行相应的认证检查
  if (requiresSettlementAuth && !settlementAuth.isLoggedIn) {
    // 企业端路由未登录，跳转至企业端登录页
    next('/settlement/login')
  } else if (requiresParkAuth && !authStore.isLoggedIn) {
    // 园区管理端路由未登录，跳转至园区管理端登录页
    next('/park/login')
  } else if (requiresParkAuth && to.meta.roles) {
    // 已登录时校验角色权限，无权访问则回到仪表盘
    const role = (authStore.userInfo?.role as RoleCode | undefined) || 'park'
    if (to.meta.roles.includes(role)) {
      next()
    } else {
      next('/park/dashboard')
    }
  } else {
    // 已认证或路由不需要认证，允许通过
    next()
  }
})

export default router
