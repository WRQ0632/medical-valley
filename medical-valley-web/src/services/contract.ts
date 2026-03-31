import { requestData } from '@/api/http'

export interface ContractItem {
  id: number
  contractNo: string
  enterpriseId?: number
  enterpriseName: string
  contractType: 'lease' | 'service' | 'management' | 'other'
  signingDate: string
  expireDate: string
  status: 'active' | 'expiring' | 'expired'
  amount: number
}

interface ContractPageResponse {
  total: number
  records: ContractItem[]
}

interface ContractQuery {
  keyword?: string
  status?: string
  type?: string
}

export const getContractList = (query?: ContractQuery) => {
  const params = new URLSearchParams()
  if (query?.keyword) params.append('keyword', query.keyword)
  if (query?.status) params.append('status', query.status)
  if (query?.type) params.append('type', query.type)
  const qs = params.toString()
  return requestData<ContractPageResponse>(`/api/contracts${qs ? `?${qs}` : ''}`)
}

export interface ContractPayload {
  contractNo: string
  enterpriseId: number
  contractType: ContractItem['contractType']
  signingDate: string
  expireDate: string
  status: ContractItem['status']
  amount: number
}

export const createContract = (payload: ContractPayload) =>
  requestData<ContractItem>('/api/contracts', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

export const updateContract = (id: number, payload: ContractPayload) =>
  requestData<ContractItem>(`/api/contracts/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

export const deleteContract = (id: number) =>
  requestData<null>(`/api/contracts/${id}`, {
    method: 'DELETE',
  })
