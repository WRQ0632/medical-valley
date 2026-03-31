import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'
import type { RoleCode } from '@/router/routes'

export type PermissionAction = 'create' | 'update' | 'delete' | 'approve' | 'reply'

// 权限配置：哪些角色可以执行哪些操作
const permissionConfig: Record<string, RoleCode[]> = {
  // 企业管理
  'enterprise:create': ['super', 'park'],
  'enterprise:update': ['super', 'park'],
  'enterprise:delete': ['super'],
  'enterprise:approve': ['super', 'park'],

  // 场地管理
  'space:create': ['super', 'park'],
  'space:update': ['super', 'park'],
  'space:delete': ['super'],
  'space:assign': ['super', 'park'],

  // 入驻申请
  'apply:create': ['super', 'park'],
  'apply:approve': ['super', 'park'],
  'apply:reject': ['super', 'park'],

  // 合同管理
  'contract:create': ['super', 'park'],
  'contract:update': ['super', 'park'],
  'contract:delete': ['super'],

  // 车位管理
  'parking:create': ['super', 'park'],
  'parking:update': ['super', 'park'],
  'parking:delete': ['super'],
  'parking:assign': ['super', 'park'],
  'parking:checkin': ['super', 'property'],

  // 报修管理
  'repair:create': ['super', 'park', 'property'],
  'repair:update': ['super', 'property'],
  'repair:process': ['super', 'property'],
  'repair:delete': ['super'],

  // 公告管理
  'notice:create': ['super', 'park'],
  'notice:update': ['super', 'park'],
  'notice:delete': ['super'],

  // 管理员管理
  'admin:create': ['super'],
  'admin:update': ['super'],
  'admin:delete': ['super'],

  // 反馈管理
  'feedback:reply': ['super', 'park', 'property'],
}

export function usePermission() {
  const authStore = useAuthStore()

  const currentRole = computed<RoleCode>(() => {
    return (authStore.userInfo?.role as RoleCode) || 'park'
  })

  const isSuperAdmin = computed(() => currentRole.value === 'super')
  const isParkAdmin = computed(() => currentRole.value === 'park')
  const isPropertyAdmin = computed(() => currentRole.value === 'property')

  const hasPermission = (permission: string): boolean => {
    const allowedRoles = permissionConfig[permission]
    if (!allowedRoles) return false
    return allowedRoles.includes(currentRole.value)
  }

  const hasAnyPermission = (permissions: string[]): boolean => {
    return permissions.some(p => hasPermission(p))
  }

  return {
    currentRole,
    isSuperAdmin,
    isParkAdmin,
    isPropertyAdmin,
    hasPermission,
    hasAnyPermission,
  }
}
