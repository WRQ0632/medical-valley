import { requestData } from '@/api/http'

export interface EnterpriseItem {
  id: number
  name: string
  industry: string
  scale: string
  scaleValue: number
  contact: string
  phone: string
  status: 'active' | 'pending' | 'expired'
  entryDate: string
}

interface EnterprisePageResponse {
  total: number
  page: number
  pageSize: number
  totalPages: number
  records: EnterpriseItem[]
}

export interface EnterprisePayload {
  name: string
  industry: string
  scale: string
  scaleValue: number
  contact: string
  phone: string
  status: EnterpriseItem['status']
  entryDate: string
}

export interface EnterpriseListParams {
  keyword?: string
  status?: string
  page?: number
  pageSize?: number
}

export const getEnterpriseList = async (params: EnterpriseListParams = {}) => {
  const searchParams = new URLSearchParams()

  if (params.keyword) {
    searchParams.set('keyword', params.keyword)
  }

  if (params.status && params.status !== 'all') {
    searchParams.set('status', params.status)
  }

  if (params.page) {
    searchParams.set('page', String(params.page))
  }

  if (params.pageSize) {
    searchParams.set('pageSize', String(params.pageSize))
  }

  const query = searchParams.toString()
  return requestData<EnterprisePageResponse>(`/api/enterprises${query ? `?${query}` : ''}`)
}

export const createEnterprise = (payload: EnterprisePayload) =>
  requestData<EnterpriseItem>('/api/enterprises', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

export const updateEnterprise = (id: number, payload: EnterprisePayload) =>
  requestData<EnterpriseItem>(`/api/enterprises/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

export const deleteEnterprise = (id: number) =>
  requestData<null>(`/api/enterprises/${id}`, {
    method: 'DELETE',
  })
