import { requestData } from '@/api/http'

export interface RepairItem {
  id: number
  repairNo: string
  type: 'water' | 'ac' | 'fire' | 'access'
  content: string
  reporter: string
  phone: string
  submitTime: string
  status: 'pending' | 'processing' | 'completed' | 'timeout'
  handler?: string
  progress?: number
}

interface RepairPageResponse {
  total: number
  records: RepairItem[]
}

export const getRepairList = () => requestData<RepairPageResponse>('/api/repairs')

export interface RepairPayload {
  type: RepairItem['type']
  content: string
  reporter: string
  phone: string
  submitTime: string
  status: RepairItem['status']
  handler?: string
  progress?: number
}

export const createRepair = (payload: RepairPayload) =>
  requestData<RepairItem>('/api/repairs', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

export const updateRepair = (id: number, payload: RepairPayload) =>
  requestData<RepairItem>(`/api/repairs/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

export const deleteRepair = (id: number) =>
  requestData<null>(`/api/repairs/${id}`, {
    method: 'DELETE',
  })
