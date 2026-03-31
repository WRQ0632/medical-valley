import { requestData } from '@/api/http'

export interface ApplyItem {
  id: number
  applyNo: string
  name: string
  contact: string
  phone: string
  applyDate: string
  status: 'pending' | 'processing' | 'approved' | 'rejected'
  reason?: string
}

interface ApplyPageResponse {
  total: number
  records: ApplyItem[]
}

export const getApplyList = () => requestData<ApplyPageResponse>('/api/applies')

export interface ApplyPayload {
  name: string
  contact: string
  phone: string
  applyDate: string
  status: ApplyItem['status']
  reason?: string
}

export const createApply = (payload: ApplyPayload) =>
  requestData<ApplyItem>('/api/applies', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

export const updateApply = (id: number, payload: ApplyPayload) =>
  requestData<ApplyItem>(`/api/applies/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

export const deleteApply = (id: number) =>
  requestData<null>(`/api/applies/${id}`, {
    method: 'DELETE',
  })
