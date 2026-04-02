/**
 * 企业端服务模块
 * 提供入驻企业端用户的登录、申请、合同、报修、公告等操作
 */
import { requestData } from '@/api/http'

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
  })

/**
 * 获取企业端申请列表
 * @returns 申请分页数据
 */
export const getSettlementApplyList = () =>
  requestData<ApplyPageResponse>('/api/settlement/apply/list', {
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
  })

/**
 * 提交入驻申请
 * @param payload - 申请信息
 * @returns 申请响应
 */
export const submitSettlementApply = (payload: SettlementApplyPayload) =>
  requestData<SettlementLoginResponse>('/api/settlement/apply/submit', {
    method: 'POST',
    body: JSON.stringify(payload),
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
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
 * @returns 合同列表
 */
export const getSettlementContractList = () =>
  requestData<SettlementContractItem[]>('/api/settlement/contracts/list', {
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
  })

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
  repairType: string                         // 报修类型
  content: string                             // 报修内容
  reporter: string                           // 报修人
  phone: string                               // 联系电话
}

/**
 * 获取企业端报修列表
 * @returns 报修列表
 */
export const getSettlementRepairList = () =>
  requestData<SettlementRepairItem[]>('/api/settlement/repairs/list', {
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
  })

/**
 * 提交报修
 * @param payload - 报修信息
 * @returns 报修记录
 */
export const submitSettlementRepair = (payload: SettlementRepairPayload) =>
  requestData<SettlementRepairItem>('/api/settlement/repairs/submit', {
    method: 'POST',
    body: JSON.stringify(payload),
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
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
 * @returns 公告列表
 */
export const getSettlementNoticeList = () =>
  requestData<SettlementNoticeItem[]>('/api/settlement/notices/list', {
    headers: {
      Authorization: `Bearer ${localStorage.getItem('settlement-token')}`,
    },
  })
