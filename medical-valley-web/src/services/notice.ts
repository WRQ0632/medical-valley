import { requestData } from '@/api/http'

export interface NoticeItem {
  id: number
  title: string
  type: 'park' | 'activity' | 'system' | 'tips'
  content: string
  status: 'published' | 'draft' | 'offline'
  publishTime: string
  publishDate: string
  publisher: string
  views: number
}

interface NoticePageResponse {
  total: number
  records: NoticeItem[]
}

export const getNoticeList = (range?: string) => {
  const params = range ? `?range=${range}` : ''
  return requestData<NoticePageResponse>(`/api/notices${params}`)
}

export interface NoticePayload {
  title: string
  type: NoticeItem['type']
  content: string
  status: NoticeItem['status']
  publishDate: string
  publisher: string
  views?: number
}

export const createNotice = (payload: NoticePayload) =>
  requestData<NoticeItem>('/api/notices', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

export const updateNotice = (id: number, payload: NoticePayload) =>
  requestData<NoticeItem>(`/api/notices/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

export const deleteNotice = (id: number) =>
  requestData<null>(`/api/notices/${id}`, {
    method: 'DELETE',
  })
