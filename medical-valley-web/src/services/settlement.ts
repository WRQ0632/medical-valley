import { requestData } from '@/api/http'

export interface SettlementLoginResponse {
  token: string
  user: {
    account: string
    enterpriseName: string
    enterpriseUserId: number
  }
  applyId: number | null
}

export interface SettlementApplyItem {
  id: number
  applyNo: string
  enterpriseName: string
  contactName: string
  contactPhone: string
  industry: string
  scale: string
  address: string
  description: string
  status: 'pending' | 'processing' | 'approved' | 'rejected'
  submitTime: string
}

export interface SettlementApplyPayload {
  enterpriseName: string
  contactName: string
  contactPhone: string
  industry?: string
  scale?: string
  address?: string
  description?: string
}

interface ApplyPageResponse {
  total: number
  page: number
  pageSize: number
  totalPages: number
  records: SettlementApplyItem[]
}

export const settlementLogin = (account: string, password: string) =>
  requestData<SettlementLoginResponse>('/api/settlement/auth/login', {
    method: 'POST',
    body: JSON.stringify({ account, password }),
  })

export const settlementRegister = (data: {
  account: string
  password: string
  enterpriseName: string
  contactName: string
  phone: string
}) =>
  requestData<SettlementLoginResponse>('/api/settlement/auth/register', {
    method: 'POST',
    body: JSON.stringify(data),
  })

export const getSettlementApplyList = () =>
  requestData<ApplyPageResponse>('/api/settlement/apply/list', {
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
  })

export const submitSettlementApply = (payload: SettlementApplyPayload) =>
  requestData<SettlementLoginResponse>('/api/settlement/apply/submit', {
    method: 'POST',
    body: JSON.stringify(payload),
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
  })

// ==================== 合同 ====================

export interface SettlementContractItem {
  id: number
  contractNo: string
  enterpriseName: string
  contractType: string
  signingDate: string
  expireDate: string
  status: string
  amount: number
}

export const getSettlementContractList = () =>
  requestData<SettlementContractItem[]>('/api/settlement/contracts/list', {
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
  })

// ==================== 报修 ====================

export interface SettlementRepairItem {
  id: number
  repairNo: string
  type: string
  content: string
  reporter: string
  phone: string
  submitTime: string
  status: string
  handler: string
  progress: number
}

export interface SettlementRepairPayload {
  repairType: string
  content: string
  reporter: string
  phone: string
}

export const getSettlementRepairList = () =>
  requestData<SettlementRepairItem[]>('/api/settlement/repairs/list', {
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
  })

export const submitSettlementRepair = (payload: SettlementRepairPayload) =>
  requestData<SettlementRepairItem>('/api/settlement/repairs/submit', {
    method: 'POST',
    body: JSON.stringify(payload),
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
  })

// ==================== 公告 ====================

export interface SettlementNoticeItem {
  id: number
  title: string
  type: string
  content: string
  status: string
  publishTime: string
  publishDate: string
  publisher: string
  views: number
}

export const getSettlementNoticeList = () =>
  requestData<SettlementNoticeItem[]>('/api/settlement/notices/list', {
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
  })
