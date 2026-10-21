import { listQueryString, type ListQuery } from '@/composables/useServerList'
/**
 * 企业端服务模块
 * 提供入驻企业端用户的登录、申请、合同、报修、公告等操作
 */
import { requestData } from '@/api/http'
import { getSettlementToken, handleSettlementUnauthorized } from '@/utils/settlementAuth'

/** 企业端登录响应结构 */
export interface SettlementLoginResponse {
  token: string                            // 认证令牌
  user: {
    account: string                        // 账号
    enterpriseName: string                 // 企业名称
    enterpriseUserId: number               // 企业用户ID
  }
  applyId: number | null                  // 关联的申请ID
}

/**
 * 入驻申请记录结构（企业端）
 */
export interface SettlementApplyItem {
  id: number                                // 申请ID
  applyNo: string                           // 申请编号
  enterpriseName: string                    // 企业名称
  contactName: string                       // 联系人
  contactPhone: string                      // 联系电话
  industry: string                          // 所属行业
  scale: string                             // 企业规模
  address: string                           // 企业地址
  description: string                        // 企业简介
  status: 'pending' | 'processing' | 'approved' | 'rejected'  // 状态
  reason: string | null                       // 审核原因（驳回时展示）
  submitTime: string                        // 提交时间
}

/**
 * 入驻申请请求载荷（企业端）
 */
export interface SettlementApplyPayload {
  enterpriseName: string                    // 企业名称
  contactName: string                       // 联系人
  contactPhone: string                      // 联系电话
  industry?: string                          // 所属行业
  scale?: string                             // 企业规模
  address?: string                           // 企业地址
  description?: string                       // 企业简介
}

/** 申请分页响应结构 */
interface ApplyPageResponse {
  total: number                             // 总记录数
  page: number                              // 当前页码
  pageSize: number                          // 每页条数
  totalPages: number                        // 总页数
  records: SettlementApplyItem[]            // 申请列表
}

/**
 * 企业端登录
 * @param account - 账号
 * @param password - 密码
 * @returns 登录响应信息
 */
export const settlementLogin = (account: string, password: string) =>
  requestData<SettlementLoginResponse>('/api/settlement/auth/login', {
    method: 'POST',
    body: JSON.stringify({ account, password }),
    skipAuth: true,
  })

/**
 * 企业端登出
 * 调用后端注销接口撤销服务器会话；失败由调用方兜底清理本地状态
 */
export const settlementLogout = () =>
  requestData<null>('/api/settlement/auth/logout', {
    method: 'POST',
    tokenKey: 'settlement-token',
  })

/**
 * 企业端注册
 * @param data - 注册信息（账号、密码、企业名称、联系人、电话）
 * @returns 注册响应信息
 */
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
    skipAuth: true,
  })

/**
 * 获取企业端申请列表
 * @returns 申请分页数据
 */
export const getSettlementApplyList = (query: ListQuery = {}) =>
  requestData<ApplyPageResponse>(`/api/settlement/apply/list${listQueryString(query)}`, {
    tokenKey: 'settlement-token',
  })

/**
 * 提交入驻申请响应（企业端）
 * 成功即创建申请记录；防重复兜底：已有待审核申请或已核验企业时后端返回 400
 */
export interface SettlementApplySubmitResult {
  applyId: number                         // 申请ID（材料上传使用）
  applyNo: string                         // 申请编号（展示用）
}

/**
 * 提交入驻申请
 * @param payload - 申请信息
 * @returns 申请ID与申请编号
 */
export const submitSettlementApply = (payload: SettlementApplyPayload) =>
  requestData<SettlementApplySubmitResult>('/api/settlement/apply/submit', {
    method: 'POST',
    body: JSON.stringify(payload),
    tokenKey: 'settlement-token',
  })

// ==================== 申请材料 ====================

/**
 * 入驻申请材料记录（企业端/管理端同结构）
 */
export interface ApplyMaterialItem {
  id: number                              // 材料ID
  applyId: number                         // 申请ID
  fileName: string                        // 原始文件名
  mimeType: string                        // 文件类型
  sizeBytes: number                       // 文件大小（字节）
  createdAt: string                       // 上传时间
}

/**
 * 上传入驻申请材料（multipart，字段名 file）
 * 约束与后端同口径：单文件 ≤5MB、仅 PDF/JPG/PNG、每申请 ≤5 份
 * @param applyId - 申请ID
 * @param file - 待上传文件
 * @returns 材料记录
 */
export const uploadApplyMaterial = (applyId: number, file: File) => {
  const body = new FormData()
  body.append('file', file)
  return requestData<ApplyMaterialItem>(`/api/settlement/apply/${applyId}/materials`, {
    method: 'POST',
    body,
    tokenKey: 'settlement-token',
  })
}

/**
 * 获取入驻申请材料列表（企业端）
 * @param applyId - 申请ID
 * @returns 材料列表
 */
export const listApplyMaterials = (applyId: number) =>
  requestData<ApplyMaterialItem[]>(`/api/settlement/apply/${applyId}/materials`, {
    tokenKey: 'settlement-token',
  })

// ==================== 合同 ====================

/**
 * 合同记录结构（企业端）
 */
export interface SettlementContractItem {
  id: number                                // 合同ID
  contractNo: string                        // 合同编号
  enterpriseName: string                    // 企业名称
  contractType: string                       // 合同类型
  signingDate: string                        // 签订日期
  expireDate: string                          // 到期日期
  status: string                             // 状态
  amount: number                             // 合同金额
}

/**
 * 获取企业端合同列表
 * @returns 合同分页数据
 */
export const getSettlementContractList = (query: ListQuery = {}) =>
  requestData<ContractPageResponse>(`/api/settlement/contracts/list${listQueryString(query)}`, {
    tokenKey: 'settlement-token',
  })

/** 合同分页响应结构 */
interface ContractPageResponse {
  total: number                             // 总记录数
  page: number                              // 当前页码
  pageSize: number                          // 每页条数
  totalPages: number                        // 总页数
  records: SettlementContractItem[]         // 合同列表
}

// ==================== 报修 ====================

/**
 * 报修记录结构（企业端）
 */
export interface SettlementRepairItem {
  id: number                                // 报修ID
  repairNo: string                          // 报修编号
  type: string                               // 报修类型
  content: string                             // 报修内容
  reporter: string                           // 报修人
  phone: string                               // 联系电话
  submitTime: string                          // 提交时间
  status: string                              // 状态
  handler: string                              // 处理人
  progress: number                            // 处理进度
}

/**
 * 报修请求载荷（企业端）
 */
export interface SettlementRepairPayload {
  requestId: string                           // 同一提交重试必须复用的 UUID
  repairType: string                         // 报修类型
  content: string                             // 报修内容
  reporter: string                           // 报修人
  phone: string                               // 联系电话
}

/**
 * 获取企业端报修列表
 * @returns 报修分页数据
 */
export const getSettlementRepairList = (query: ListQuery = {}) =>
  requestData<RepairPageResponse>(`/api/settlement/repairs/list${listQueryString(query)}`, {
    tokenKey: 'settlement-token',
  })

/** 报修分页响应结构 */
interface RepairPageResponse {
  total: number                             // 总记录数
  page: number                              // 当前页码
  pageSize: number                          // 每页条数
  totalPages: number                        // 总页数
  records: SettlementRepairItem[]           // 报修列表
}

/**
 * 提交报修
 * @param payload - 报修信息
 * @returns 报修记录
 */
export const submitSettlementRepair = (payload: SettlementRepairPayload) =>
  requestData<SettlementRepairItem>('/api/settlement/repairs/submit', {
    method: 'POST',
    body: JSON.stringify(payload),
    tokenKey: 'settlement-token',
  })

// ==================== 意见反馈 ====================

/**
 * 反馈记录结构（企业端）
 */
export interface SettlementFeedbackItem {
  id: string                                // 反馈ID
  type: string                               // 反馈类型
  content: string                            // 反馈内容
  submitTime: string                         // 提交时间
  status: string                             // 处理状态
  processTime: number                        // 处理时长（小时）
  replyContent?: string | null                 // 园区回复内容（旧服务可能未返回）
}

/**
 * 反馈请求载荷（企业端）
 */
export interface SettlementFeedbackPayload {
  feedbackType: string                       // 反馈类型
  content: string                            // 反馈内容
}

/**
 * 获取企业端反馈列表
 * @returns 反馈分页数据
 */
export const getSettlementFeedbackList = (query: ListQuery = {}) =>
  requestData<FeedbackPageResponse>(`/api/settlement/feedbacks/list${listQueryString(query)}`, {
    tokenKey: 'settlement-token',
  })

/** 反馈分页响应结构 */
interface FeedbackPageResponse {
  total: number                             // 总记录数
  page: number                              // 当前页码
  pageSize: number                          // 每页条数
  totalPages: number                        // 总页数
  records: SettlementFeedbackItem[]         // 反馈列表
}

/**
 * 提交意见反馈
 * @param payload - 反馈信息
 * @returns 反馈记录
 */
export const submitSettlementFeedback = (payload: SettlementFeedbackPayload) =>
  requestData<SettlementFeedbackItem>('/api/settlement/feedbacks/submit', {
    method: 'POST',
    body: JSON.stringify(payload),
    tokenKey: 'settlement-token',
  })

// ==================== 企业资料 ====================

/**
 * 企业资料结构（企业端）
 */
export interface SettlementProfile {
  enterpriseVerified: boolean
  account: string                            // 账号
  enterpriseName: string                     // 企业名称
  contactName: string                        // 联系人
  phone: string                              // 联系电话
  status: string                             // 状态
  lastLogin: string                          // 最后登录时间
}

/**
 * 获取企业资料
 * @returns 企业资料
 */
export const getSettlementProfile = () =>
  requestData<SettlementProfile>('/api/settlement/profile', {
    tokenKey: 'settlement-token',
  })

/**
 * 更新企业联系资料
 * @param payload - 联系人、联系电话
 * @returns 更新后的企业资料
 */
export const updateSettlementProfile = (payload: { contactName: string; phone: string }) =>
  requestData<SettlementProfile>('/api/settlement/profile', {
    method: 'PUT',
    body: JSON.stringify(payload),
    tokenKey: 'settlement-token',
  })

/**
 * 修改登录密码
 * @param payload - 原密码、新密码
 */
export const changeSettlementPassword = (payload: { oldPassword: string; newPassword: string }) =>
  requestData<null>('/api/settlement/profile/password', {
    method: 'PUT',
    body: JSON.stringify(payload),
    tokenKey: 'settlement-token',
  })

// ==================== 公告 ====================
/**
 * 公告记录结构（企业端）
 */
export interface SettlementNoticeItem {
  id: number                                // 公告ID
  title: string                             // 公告标题
  type: string                               // 公告类型
  content: string                            // 公告内容
  status: string                             // 状态
  publishTime: string                        // 发布时间
  publishDate: string                        // 发布日期
  publisher: string                          // 发布人
  views: number                               // 阅读量
}

/**
 * 获取企业端公告列表
 * @returns 公告分页数据
 */
export const getSettlementNoticeList = (query: ListQuery = {}) =>
  requestData<NoticePageResponse>(`/api/settlement/notices/list${listQueryString(query)}`, {
    tokenKey: 'settlement-token',
  })

/** 公告分页响应结构 */
interface NoticePageResponse {
  total: number                             // 总记录数
  page: number                              // 当前页码
  pageSize: number                          // 每页条数
  totalPages: number                        // 总页数
  records: SettlementNoticeItem[]           // 公告列表
}

// ==================== 助手办理任务（材料先保存，确认后整体提交） ====================
export type ApplyMaterialCategory = 'business_license' | 'legal_id' | 'industry_qualification' | 'other'
export interface ApplyTaskMaterial {
  id: number
  fileName: string
  mimeType: string
  sizeBytes: number
  category: ApplyMaterialCategory
  recognitionStatus: 'text_extracted' | 'manual_required'
  suggestedEnterpriseName: string | null
}
export interface ApplyTask {
  id: string
  revision: number
  status: 'editing' | 'submitted'
  payload: SettlementApplyPayload
  applyId: number | null
  applyNo: string | null
  materials: ApplyTaskMaterial[]
}
const taskOptions = { tokenKey: 'settlement-token' }
const taskPath = '/api/settlement/apply/tasks'
export const getLatestApplyTask = () => requestData<ApplyTask | null>(`${taskPath}/latest`, taskOptions)
export const getApplyTask = (id: string) => requestData<ApplyTask>(`${taskPath}/${encodeURIComponent(id)}`, taskOptions)
export const createApplyTask = () => requestData<ApplyTask>(taskPath, { ...taskOptions, method: 'POST' })
export const saveApplyTask = (id: string, expectedRevision: number, payload: SettlementApplyPayload) =>
  requestData<ApplyTask>(`${taskPath}/${id}`, { ...taskOptions, method: 'PUT', body: JSON.stringify({ expectedRevision, payload }) })
export const uploadTaskMaterial = (id: string, expectedRevision: number, category: ApplyMaterialCategory, file: File) => {
  const body = new FormData()
  body.append('file', file)
  body.append('expectedRevision', String(expectedRevision))
  body.append('category', category)
  return requestData<ApplyTask>(`${taskPath}/${id}/materials`, { ...taskOptions, method: 'POST', body })
}
export const removeTaskMaterial = (id: string, materialId: number, expectedRevision: number) =>
  requestData<ApplyTask>(`${taskPath}/${id}/materials/${materialId}?expectedRevision=${expectedRevision}`, { ...taskOptions, method: 'DELETE' })
export const submitApplyTask = (id: string, expectedRevision: number) =>
  requestData<ApplyTask>(`${taskPath}/${id}/submit`, { ...taskOptions, method: 'POST', body: JSON.stringify({ expectedRevision, confirmed: true }) })

/** 原件下载始终带企业认证头，禁止在 URL 中携带 Token。 */
export const downloadTaskMaterial = async (id: string, material: ApplyTaskMaterial) => {
  const baseUrl = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'
  const token = getSettlementToken()
  const response = await fetch(`${baseUrl}${taskPath}/${id}/materials/${material.id}/download`, {
    headers: { Authorization: `Bearer ${token ?? ''}` },
  })
  if (response.status === 401) handleSettlementUnauthorized(token)
  if (!response.ok) throw new Error('原件下载失败，请刷新任务或重新登录后重试')
  const url = URL.createObjectURL(await response.blob())
  const link = document.createElement('a')
  link.href = url
  link.download = material.fileName
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}

/** 删除本人未提交的草稿及附件；版本冲突或已提交时服务端拒绝。 */
export const deleteApplyTask = (id: string, expectedRevision: number) =>
  requestData<null>(`${taskPath}/${id}?expectedRevision=${expectedRevision}`, { ...taskOptions, method: 'DELETE' })
