import { requestData } from '@/api/http'

export interface AdminItem {
  id: number
  account: string
  name: string
  role: 'super' | 'park' | 'property'
  department: string
  phone: string
  lastLogin: string
  status: 'enabled' | 'disabled'
}

interface AdminPageResponse {
  total: number
  records: AdminItem[]
}

export const getAdminList = () => requestData<AdminPageResponse>('/api/admins')

export interface AdminPayload {
  account: string
  password?: string
  name: string
  role: AdminItem['role']
  department: string
  phone: string
  status: AdminItem['status']
}

export const createAdmin = (payload: AdminPayload) =>
  requestData<AdminItem>('/api/admins', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

export const updateAdmin = (id: number, payload: AdminPayload) =>
  requestData<AdminItem>(`/api/admins/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

export const deleteAdmin = (id: number) =>
  requestData<null>(`/api/admins/${id}`, {
    method: 'DELETE',
  })
