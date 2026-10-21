/**
 * 权限控制组合式函数模块
 * 提供基于角色的权限判断功能
 */
import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'
import type { RoleCode } from '@/router/routes'

/** 可执行的权限操作类型 */
export type PermissionAction = 'create' | 'update' | 'delete' | 'approve' | 'reply'

/**
 * 权限配置：定义哪些角色可以执行哪些操作。
 * 键的格式为 "资源:操作"，值为允许执行该操作的角色的数组。
 * 本表以后端 AuthUser.permissions() 为唯一事实来源，两端必须保持一致；
 * 后端 AuthUserPermissionsTest 快照测试用于防止再次漂移。
 */
export const permissionConfig: Record<string, RoleCode[]> = {
  // 企业管理权限
  'enterprise:create': ['super', 'park'],   // 创建企业
  'enterprise:update': ['super', 'park'],   // 更新企业
  'enterprise:delete': ['super', 'park'],    // 删除企业
  'enterprise:approve': ['super', 'park'],   // 审批企业

  // 场地管理权限
  'space:create': ['super', 'park'],         // 创建场地
  'space:update': ['super', 'park'],         // 更新场地
  'space:delete': ['super', 'park'],         // 删除场地
  'space:allocate': ['super', 'park'],       // 分配场地（与后端权限键 space:allocate 对齐）

  // 入驻申请权限
  'apply:create': ['super', 'park'],         // 创建申请
  'apply:update': ['super', 'park'],         // 更新/审批申请
  'apply:delete': ['super', 'park'],         // 删除申请

  // 合同管理权限
  'contract:create': ['super', 'park'],      // 创建合同
  'contract:update': ['super', 'park'],      // 更新合同
  'contract:delete': ['super', 'park'],      // 删除合同

  // 车位管理权限
  'parking:create': ['super', 'park', 'property'],  // 创建车位
  'parking:update': ['super', 'park', 'property'],  // 更新车位
  'parking:delete': ['super', 'park'],              // 删除车位
  'parking:assign': ['super', 'park', 'property'],  // 分配车位

  // 报修管理权限
  'repair:create': ['super', 'park', 'property'],  // 创建报修
  'repair:update': ['super', 'park'],              // 更新报修
  'repair:process': ['super', 'park', 'property'], // 处理报修（与 repair:update 满足其一即可调用更新接口）
  'repair:delete': ['super', 'park'],              // 删除报修

  // 公告管理权限
  'notice:create': ['super', 'park'],        // 创建公告
  'notice:update': ['super', 'park'],        // 更新公告
  'notice:delete': ['super', 'park'],        // 删除公告

  // 管理员管理权限
  'admin:create': ['super'],                 // 创建管理员
  'admin:update': ['super'],                 // 更新管理员
  'admin:delete': ['super'],                 // 删除管理员

  // 反馈管理权限
  'feedback:reply': ['super', 'park', 'property'],  // 回复反馈
}

/**
 * 权限组合式函数
 * 提供权限检查的响应式方法
 */
export function usePermission() {
  const authStore = useAuthStore()

  /** 当前用户角色 */
  const currentRole = computed<RoleCode>(() => {
    return (authStore.userInfo?.role as RoleCode) || 'park'
  })

  /** 是否为超级管理员 */
  const isSuperAdmin = computed(() => currentRole.value === 'super')

  /** 是否为园区运营管理员 */
  const isParkAdmin = computed(() => currentRole.value === 'park')

  /** 是否为物业管理员 */
  const isPropertyAdmin = computed(() => currentRole.value === 'property')

  /**
   * 检查是否具有指定权限
   * @param permission - 权限标识（如 'enterprise:create'）
   * @returns 是否具有该权限
   */
  const hasPermission = (permission: string): boolean => {
    const allowedRoles = permissionConfig[permission]
    if (!allowedRoles) return false
    return allowedRoles.includes(currentRole.value)
  }

  return {
    currentRole,        // 当前用户角色
    isSuperAdmin,       // 是否超级管理员
    isParkAdmin,        // 是否园区管理员
    isPropertyAdmin,    // 是否物业管理员
    hasPermission,      // 检查单个权限
  }
}
