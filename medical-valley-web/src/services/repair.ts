import { listQueryString, type ListQuery } from '@/composables/useServerList'
/**
 * 报修服务模块
 * 提供设施报修单的增删改查操作
 */
import { requestData } from '@/api/http'

/**
 * 报修记录结构
 */
export interface RepairItem {
  revision: number                        // 工单修订号
  id: number                              // 报修ID
  repairNo: string                         // 报修编号
  type: 'water' | 'ac' | 'fire' | 'access' | 'other'  // 报修类型：水暖 | 空调 | 消防 | 门禁 | 其他
  content: string                          // 报修内容
  reporter: string                         // 报修人
  phone: string                            // 联系电话
  submitTime: string                       // 用户申报时间，区别于服务端receivedAt
  status: 'pending' | 'processing' | 'completed' | 'timeout'  // 状态：待处理 | 处理中 | 已完成 | 超时
  handler?: string                         // 处理人
  progress?: number                        // 处理进度（百分比）
}

/** 报修分页响应结构 */
interface RepairPageResponse {
  total: number                            // 总记录数
  records: RepairItem[]                     // 报修列表
}

/**
 * 获取报修列表
 * @returns 报修分页数据
 */
export const getRepairList = (query: ListQuery = {}) => requestData<RepairPageResponse>(`/api/repairs${listQueryString(query)}`)

/**
 * 报修工单统计数据
 */
export interface RepairStats {
  timing?: RepairTimingStats
  pendingCount: number                     // 待处理工单数量
  processingCount: number                   // 处理中工单数量
  completedCount: number                    // 已完成工单数量
  timeoutCount: number                      // 超时工单数量
  avgProgress: number                       // 处理中工单平均进度（百分比）
  completionRate: number                    // 工单完成率（百分比）
}

/**
 * 获取报修工单统计
 * @returns 全量状态数量、进度/完成率与实际耗时及有效样本数，不受列表筛选影响
 */
export const getRepairStats = () => requestData<RepairStats>('/api/repairs/stats')

/**
 * 报修创建/更新请求载荷
 */
export interface RepairPayload {
  requestId?: string                        // 新建时必填，失败重试保留
  expectedRevision: number                  // 更新必须与当前工单修订号一致
  type: RepairItem['type']                  // 报修类型
  content: string                           // 报修内容
  reporter: string                          // 报修人
  phone: string                             // 联系电话
  submitTime: string                        // 提交时间
  status: RepairItem['status']               // 状态
  handler?: string                         // 处理人
  progress?: number                        // 处理进度
}

/**
 * 创建报修单
 * @param payload - 报修信息
 * @returns 创建的报修记录
 */
export const createRepair = (payload: RepairPayload) =>
  requestData<RepairItem>('/api/repairs', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

/**
 * 更新报修单
 * @param id - 报修ID
 * @param payload - 报修信息
 * @returns 更新后的报修记录
 */
export const updateRepair = (id: number, payload: RepairPayload) =>
  requestData<RepairItem>(`/api/repairs/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

/**
 * 删除报修单
 * @param id - 报修ID
 */
export const deleteRepair = (id: number) =>
  requestData<null>(`/api/repairs/${id}`, {
    method: 'DELETE',
  })

/** 真实时效仅包含有服务端时间的合法样本。 */
export interface RepairTimingStats {
  responseSampleCount: number
  avgResponseMinutes?: number | null
  completionSampleCount: number
  avgCompletionMinutes?: number | null
}
export interface RepairTiming {
  id: number
  receivedAt?: string | null
  firstProcessedAt?: string | null
  completedAt?: string | null
}
export interface RepairEvent {
  id: number
  action: string
  fromStatus?: string | null
  status: string
  fromHandler?: string | null
  handler?: string | null
  fromProgress?: number | null
  progress: number
  actor?: string | null
  occurredAt: string
  revision: number
}
export interface RepairHistory {
  repair: RepairItem
  timing: RepairTiming
  events: RepairEvent[]
}
export const getRepairHistory = (id: number, scope: 'park' | 'settlement') =>
  requestData<RepairHistory>(`/api/${scope === 'settlement' ? 'settlement/' : ''}repairs/${id}/history`, {
    tokenKey: `${scope}-token`,
  })
