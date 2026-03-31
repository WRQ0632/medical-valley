import { createRouter, createWebHistory } from 'vue-router'
import { routes } from './routes'
import { useAuthStore } from '@/stores/auth'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
})

// 路由守卫
router.beforeEach((to, from, next) => {
  const authStore = useAuthStore()

  // 初始化认证状态
  if (!authStore.isLoggedIn) {
    authStore.initAuth()
  }

  // 需要登录的路由
  const requiresParkAuth = to.path.startsWith('/park') && !to.path.startsWith('/park/login')
  const requiresSettlementAuth = to.path.startsWith('/settlement') &&
    !to.path.startsWith('/settlement/login') &&
    !to.path.startsWith('/settlement/register')

  if (requiresSettlementAuth && !localStorage.getItem('settlement-token')) {
    next('/settlement/login')
  } else if (requiresParkAuth && !authStore.isLoggedIn) {
    next('/park/login')
  } else {
    next()
  }
})

export default router
