/**
 * 企业服务模块
 * 提供企业信息的增删改查操作
 */
import { requestData } from '@/api/http'

/**
 * 企业记录结构
 */
export interface EnterpriseItem {
  id: number                              // 企业ID
  name: string                             // 企业名称
  industry: string                         // 所属行业
  scale: string                            // 企业规模
  scaleValue: number                       // 规模值（用于排序）
  contact: string                          // 联系人
  phone: string                            // 联系电话
  status: 'active' | 'pending' | 'expired'  // 状态：正常 | 待审核 | 已过期
  entryDate: string                        // 入园日期
}

/** 企业分页响应结构 */
interface EnterprisePageResponse {
  total: number                            // 总记录数
  page: number                             // 当前页码
  pageSize: number                         // 每页条数
  totalPages: number                       // 总页数
  records: EnterpriseItem[]                // 企业列表
}

/**
 * 企业创建/更新请求载荷
 */
export interface EnterprisePayload {
  name: string                             // 企业名称
  industry: string                         // 所属行业
  scale: string                            // 企业规模
  scaleValue: number                       // 规模值
  contact: string                          // 联系人
  phone: string                            // 联系电话
  status: EnterpriseItem['status']         // 状态
  entryDate: string                        // 入园日期
}

/** 企业列表查询参数 */
export interface EnterpriseListParams {
  keyword?: string                          // 关键词搜索
  status?: string                           // 状态筛选
  page?: number                             // 页码
  pageSize?: number                         // 每页条数
}

/**
 * 获取企业列表
 * @param params - 查询参数（可选）
 * @returns 企业分页数据
 */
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

/**
 * 按行业统计的企业数量
 */
export interface EnterpriseIndustryCount {
  industry: string                         // 行业
  count: number                            // 企业数量
}

/**
 * 按规模统计的企业数量
 */
export interface EnterpriseScaleCount {
  scale: string                            // 规模标签
  count: number                            // 企业数量
}

/**
 * 按状态统计的企业数量
 */
export interface EnterpriseStatusCount {
  status: string                           // 状态编码（active / pending / expired）
  count: number                            // 企业数量
}

/**
 * 企业分布统计数据（行业分布、规模分布、状态分布，全量聚合供图表与统计卡片使用）
 */
export interface EnterpriseDistribution {
  industries: EnterpriseIndustryCount[]    // 各行业企业数量
  scales: EnterpriseScaleCount[]           // 各规模企业数量
  statuses: EnterpriseStatusCount[]        // 各状态企业数量
}

/**
 * 获取企业分布统计
 * @returns 企业行业/规模分布数据
 */
export const getEnterpriseDistribution = () =>
  requestData<EnterpriseDistribution>('/api/enterprises/stats/distribution')

/**
 * 创建企业信息
 * @param payload - 企业信息
 * @returns 创建的企业记录
 */
export const createEnterprise = (payload: EnterprisePayload) =>
  requestData<EnterpriseItem>('/api/enterprises', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

/**
 * 更新企业信息
 * @param id - 企业ID
 * @param payload - 企业信息
 * @returns 更新后的企业记录
 */
export const updateEnterprise = (id: number, payload: EnterprisePayload) =>
  requestData<EnterpriseItem>(`/api/enterprises/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

/**
 * 删除企业信息
 * @param id - 企业ID
 */
export const deleteEnterprise = (id: number) =>
  requestData<null>(`/api/enterprises/${id}`, {
    method: 'DELETE',
  })
