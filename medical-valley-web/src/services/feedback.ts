import { listQueryString, type ListQuery } from '@/composables/useServerList'
/**
 * 意见反馈服务模块
 * 提供用户意见反馈的增删改查操作
 */
import { requestData } from '@/api/http'

/**
 * 反馈记录结构
 */
export interface FeedbackItem {
  id: string                               // 反馈ID
  userName: string                          // 提交用户名称
  type: 'facility' | 'service' | 'feature' | 'other'  // 反馈类型：设施 | 服务 | 功能 | 其他
  content: string                           // 反馈内容
  submitTime: string                        // 提交时间
  status: 'pending' | 'processing' | 'replied' | 'closed'  // 处理状态：待处理 | 处理中 | 已回复 | 已关闭
  processTime?: number                      // 处理时长（小时）
  replyContent?: string | null                // 园区回复内容（旧服务可能未返回）
}

/** 反馈分页响应结构 */
interface FeedbackPageResponse {
  total: number                             // 总记录数
  records: FeedbackItem[]                    // 反馈列表
}

/**
 * 获取意见反馈列表
 * @returns 反馈分页数据
 */
export const getFeedbackList = (query: ListQuery = {}) => requestData<FeedbackPageResponse>(`/api/feedbacks${listQueryString(query)}`)

/**
 * 按反馈类型统计的平均处理时长
 */
export interface FeedbackTypeProcessTime {
  type: string                              // 反馈类型
  avgProcessTime: number                    // 平均处理时长（小时）
}

/**
 * 反馈处理时效统计数据
 */
export interface FeedbackProcessTimeStats {
  averageProcessTime: number                // 全部反馈平均处理时长（小时）
  byType: FeedbackTypeProcessTime[]          // 按类型分组的平均处理时长
}

/**
 * 获取反馈处理时效统计
 * @returns 反馈处理时效统计数据
 */
export const getFeedbackProcessTimeStats = () =>
  requestData<FeedbackProcessTimeStats>('/api/feedbacks/stats/process-time')

/**
 * 反馈创建/更新请求载荷
 */
export interface FeedbackPayload {
  userName: string                          // 提交用户名称
  type: FeedbackItem['type']                // 反馈类型
  content: string                           // 反馈内容
  submitTime: string                        // 提交时间
  status: FeedbackItem['status']            // 处理状态
  processTime?: number                      // 处理时长
  replyContent?: string | null               // 园区回复内容
}

/**
 * 创建意见反馈
 * @param payload - 反馈信息
 * @returns 创建的反馈记录
 */
export const createFeedback = (payload: FeedbackPayload) =>
  requestData<FeedbackItem>('/api/feedbacks', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

/**
 * 更新意见反馈
 * @param id - 反馈ID
 * @param payload - 反馈信息
 * @returns 更新后的反馈记录
 */
export const updateFeedback = (id: string, payload: FeedbackPayload) =>
  requestData<FeedbackItem>(`/api/feedbacks/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

/**
 * 删除意见反馈
 * @param id - 反馈ID
 */
export const deleteFeedback = (id: string) =>
  requestData<null>(`/api/feedbacks/${id}`, {
    method: 'DELETE',
  })
