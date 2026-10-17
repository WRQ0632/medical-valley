import { listQueryString, type ListQuery } from '@/composables/useServerList'
/**
 * 公告通知服务模块
 * 提供系统公告的增删改查操作
 */
import { requestData } from '@/api/http'

/**
 * 公告记录结构
 */
export interface NoticeItem {
  id: number                              // 公告ID
  title: string                            // 公告标题
  type: 'park' | 'activity' | 'system' | 'tips'  // 公告类型：园区 | 活动 | 系统 | 温馨提示
  content: string                          // 公告内容
  status: 'published' | 'draft' | 'offline'  // 状态：已发布 | 草稿 | 已下线
  publishTime: string                      // 发布时间
  publishDate: string                      // 发布日期
  publisher: string                        // 发布人
  views: number                            // 阅读量
}

/** 顶栏公告条目，已读状态由后端按当前管理端用户持久化。 */
export interface NoticeInboxItem extends Pick<NoticeItem, 'id' | 'title' | 'type' | 'content' | 'publishTime'> {
  hasRead: boolean
}

/** 公告分页响应结构 */
interface NoticePageResponse {
  total: number                            // 总记录数
  records: NoticeItem[]                     // 公告列表
}

/**
 * 获取公告列表
 * @param range - 时间范围筛选（可选）
 * @returns 公告分页数据
 */
export const getNoticeList = (query: string | ListQuery = {}) =>
  requestData<NoticePageResponse>(`/api/notices${listQueryString(typeof query === 'string' ? { range: query } : query)}`)

export const getNotificationInbox = () => requestData<NoticeInboxItem[]>('/api/notifications/inbox')

export const markAllNotificationsRead = () => requestData<null>('/api/notifications/read-all', { method: 'POST' })

/**
 * 公告创建/更新请求载荷
 */
export interface NoticePayload {
  title: string                            // 公告标题
  type: NoticeItem['type']                  // 公告类型
  content: string                           // 公告内容
  status: NoticeItem['status']              // 状态
  publishDate: string                       // 发布日期
  publisher: string                        // 发布人
  views?: number                           // 阅读量
}

/**
 * 创建公告
 * @param payload - 公告信息
 * @returns 创建的公告记录
 */
export const createNotice = (payload: NoticePayload) =>
  requestData<NoticeItem>('/api/notices', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

/**
 * 更新公告
 * @param id - 公告ID
 * @param payload - 公告信息
 * @returns 更新后的公告记录
 */
export const updateNotice = (id: number, payload: NoticePayload) =>
  requestData<NoticeItem>(`/api/notices/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

/**
 * 删除公告
 * @param id - 公告ID
 */
export const deleteNotice = (id: number) =>
  requestData<null>(`/api/notices/${id}`, {
    method: 'DELETE',
  })
