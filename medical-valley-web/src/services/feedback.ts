import { requestData } from '@/api/http'

export interface FeedbackItem {
  id: string
  userName: string
  type: 'facility' | 'service' | 'feature' | 'other'
  content: string
  submitTime: string
  status: 'pending' | 'processing' | 'replied' | 'closed'
  processTime?: number
}

interface FeedbackPageResponse {
  total: number
  records: FeedbackItem[]
}

export const getFeedbackList = () => requestData<FeedbackPageResponse>('/api/feedbacks')

export interface FeedbackPayload {
  userName: string
  type: FeedbackItem['type']
  content: string
  submitTime: string
  status: FeedbackItem['status']
  processTime?: number
}

export const createFeedback = (payload: FeedbackPayload) =>
  requestData<FeedbackItem>('/api/feedbacks', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

export const updateFeedback = (id: string, payload: FeedbackPayload) =>
  requestData<FeedbackItem>(`/api/feedbacks/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

export const deleteFeedback = (id: string) =>
  requestData<null>(`/api/feedbacks/${id}`, {
    method: 'DELETE',
  })
