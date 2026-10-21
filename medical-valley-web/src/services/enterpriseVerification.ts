import { requestData } from '@/api/http'
export interface EnterpriseAccount {
  id: number; account: string; enterpriseName: string; enterpriseId?: number; boundEnterpriseName?: string
  enterpriseVerified: boolean; status: string; applyId?: number; applyStatus?: string; applyOwnerId?: number; revision: number
}
export interface VerificationTarget { id: number; name: string; status: string }
export interface VerificationAudit {
  id: number; userId: number; account: string; actorId: number; actorName: string; source: string; applyId?: number
  action: string; beforeEnterpriseId?: number; afterEnterpriseId?: number; beforeVerified: boolean; afterVerified: boolean
  evidence: string; createdAt: string
}
interface Page<T> { records: T[]; total: number }
const base = '/api/enterprise-accounts'
export const listEnterpriseAccounts = (keyword: string, verified: string, page: number) => {
  const query = new URLSearchParams({ keyword, page: String(page), pageSize: '20' })
  if (verified) query.set('verified', verified)
  return requestData<Page<EnterpriseAccount>>(`${base}?${query}`)
}
export const searchVerificationTargets = (keyword: string) => requestData<VerificationTarget[]>(`${base}/targets?keyword=${encodeURIComponent(keyword)}`)
export const verifyEnterpriseAccount = (row: EnterpriseAccount, enterpriseId: number, evidence: string) => requestData<null>(`${base}/${row.id}/verify`, {
  method: 'POST', body: JSON.stringify({ enterpriseId, expectedRevision: row.revision, evidence }),
})
export const revokeEnterpriseVerification = (row: EnterpriseAccount, evidence: string) => requestData<null>(`${base}/${row.id}/revoke`, {
  method: 'POST', body: JSON.stringify({ expectedRevision: row.revision, evidence }),
})
export const resetEnterpriseAccountPassword = (id: number, newPassword: string) => requestData<null>(`${base}/${id}/password`, {
  method: 'POST', body: JSON.stringify({ newPassword }),
})
export const listVerificationAudits = (id: number, page: number) => requestData<Page<VerificationAudit>>(`${base}/${id}/audits?page=${page}&pageSize=20`)
