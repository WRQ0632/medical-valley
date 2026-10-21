import { requestData } from '@/api/http'
export interface ListSummary {
  total: number
  amount: number
  nearExpiryCount: number
  todayLoginCount: number
  byStatus: Record<string, number>
  byType: Record<string, number>
}
export const emptyListSummary = (): ListSummary => ({ total: 0, amount: 0, nearExpiryCount: 0,
  todayLoginCount: 0, byStatus: {}, byType: {} })
export const getListSummary = async (resource: string, scope: 'park' | 'settlement' = 'park'): Promise<ListSummary> => {
  if (scope === 'settlement') {
    const data = await requestData<{ total: number; byStatus: Record<string, number> }>(`/api/settlement/list-summary/${resource}`, { tokenKey: 'settlement-token' })
    return { ...emptyListSummary(), ...data }
  }
  return requestData<ListSummary>(`/api/list-summary/${resource}`)
}
