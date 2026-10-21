import { listQueryString, type ListQuery } from '@/composables/useServerList'
/**
 * 合同服务模块
 * 提供合同的增删改查操作
 */
import { requestData } from '@/api/http'

/**
 * 合同记录结构
 */
export interface ContractItem {
  id: number                              // 合同ID
  contractNo: string                      // 合同编号
  enterpriseId: number | null             // 关联企业ID
  enterpriseName: string                  // 企业名称
  contractType: 'lease' | 'service' | 'management' | 'other'  // 合同类型：租赁 | 服务 | 管理 | 其他
  signingDate: string                     // 签订日期
  expireDate: string                      // 到期日期
  status: 'active' | 'expiring' | 'expired'  // 状态：生效中 | 即将到期 | 已到期
  amount: number                          // 合同金额
}

/** 合同分页响应结构 */
interface ContractPageResponse {
  total: number                           // 总记录数
  records: ContractItem[]                  // 合同列表
}

/** 合同查询参数 */
type ContractQuery = ListQuery

/**
 * 获取合同列表
 * @param query - 查询条件（可选）
 * @returns 合同分页数据
 */
export const getContractList = (query: ContractQuery = {}) =>
  requestData<ContractPageResponse>(`/api/contracts${listQueryString(query)}`)

/**
 * 合同创建/更新请求载荷
 */
export interface ContractPayload {
  contractNo: string                      // 合同编号
  enterpriseId: number                    // 关联企业ID
  contractType: ContractItem['contractType']  // 合同类型
  signingDate: string                     // 签订日期
  expireDate: string                      // 到期日期
  status: ContractItem['status']           // 状态
  amount: number                           // 合同金额
}

/**
 * 创建合同
 * @param payload - 合同信息
 * @returns 创建的合同记录
 */
export const createContract = (payload: ContractPayload) =>
  requestData<ContractItem>('/api/contracts', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

/**
 * 更新合同信息
 * @param id - 合同ID
 * @param payload - 合同信息
 * @returns 更新后的合同记录
 */
export const updateContract = (id: number, payload: ContractPayload) =>
  requestData<ContractItem>(`/api/contracts/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

/**
 * 删除合同
 * @param id - 合同ID
 */
export const deleteContract = (id: number) =>
  requestData<null>(`/api/contracts/${id}`, {
    method: 'DELETE',
  })

/**
 * 合同金额月度趋势数据
 */
export interface ContractAmountTrend {
  months: string[]                           // 月份列表（yyyy-MM，近12个月）
  amounts: number[]                          // 对应月份合同金额合计（元）
}

/**
 * 获取合同金额月度趋势
 * @returns 近12个月合同金额趋势数据
 */
export const getContractAmountTrend = () =>
  requestData<ContractAmountTrend>('/api/contracts/amount-trend')

export const getExpiringContracts = (days = 3, limit = 10) =>
  requestData<ContractPageResponse>(`/api/contracts/expiring?days=${days}&limit=${limit}`)
