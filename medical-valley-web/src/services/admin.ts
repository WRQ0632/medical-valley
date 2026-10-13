import { listQueryString, type ListQuery } from '@/composables/useServerList'
/**
 * 管理员服务模块
 * 提供管理员账户的增删改查操作
 */
import { requestData } from '@/api/http'

/**
 * 管理员账户信息结构
 */
export interface AdminItem {
  id: number                       // 管理员ID
  account: string                  // 登录账号
  name: string                     // 姓名
  role: 'super' | 'park' | 'property'  // 角色：超级管理员 | 园区运营 | 物业
  department: string               // 部门
  phone: string                    // 联系电话
  lastLogin: string                 // 最后登录时间
  status: 'enabled' | 'disabled'   // 账号状态：启用 | 禁用
}

/** 管理员分页响应结构 */
interface AdminPageResponse {
  total: number                    // 总记录数
  records: AdminItem[]              // 管理员列表
}

/**
 * 管理员创建/更新请求载荷
 */
export interface AdminPayload {
  account: string                  // 登录账号
  password?: string                // 密码（创建时必填，更新时可选）
  name: string                     // 姓名
  role: AdminItem['role']          // 角色
  department: string               // 部门
  phone: string                    // 联系电话
  status: AdminItem['status']       // 账号状态
}

/**
 * 获取管理员列表
 * @returns 管理员分页数据
 */
export const getAdminList = (query: ListQuery = {}) => requestData<AdminPageResponse>(`/api/admins${listQueryString(query)}`)

/**
 * 按角色统计的管理员数量
 */
export interface AdminRoleCount {
  role: string                     // 角色编码
  count: number                    // 管理员数量
}

/**
 * 按部门统计的管理员数量
 */
export interface AdminDepartmentCount {
  department: string               // 部门
  count: number                    // 管理员数量
}

/**
 * 管理员分布统计数据（角色分布、部门人员分布，全量聚合供图表使用）
 */
export interface AdminDistribution {
  roles: AdminRoleCount[]           // 各角色管理员数量
  departments: AdminDepartmentCount[]  // 各部门管理员数量
}

/**
 * 获取管理员分布统计
 * @returns 管理员角色/部门分布数据
 */
export const getAdminDistribution = () =>
  requestData<AdminDistribution>('/api/admins/stats/distribution')

/**
 * 创建管理员账户
 * @param payload - 管理员信息
 * @returns 创建的管理员信息
 */
export const createAdmin = (payload: AdminPayload) =>
  requestData<AdminItem>('/api/admins', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

/**
 * 更新管理员账户信息
 * @param id - 管理员ID
 * @param payload - 管理员信息
 * @returns 更新后的管理员信息
 */
export const updateAdmin = (id: number, payload: AdminPayload) =>
  requestData<AdminItem>(`/api/admins/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

/**
 * 删除管理员账户
 * @param id - 管理员ID
 */
export const deleteAdmin = (id: number) =>
  requestData<null>(`/api/admins/${id}`, {
    method: 'DELETE',
  })
