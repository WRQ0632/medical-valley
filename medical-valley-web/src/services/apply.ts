import { listQueryString, type ListQuery } from '@/composables/useServerList'
/**
 * 入驻申请服务模块
 * 提供入驻申请单的增删改查操作
 */
import { downloadParkFile, requestData } from '@/api/http'

/**
 * 入驻申请记录结构
 */
export interface ApplyItem {
  id: number                           // 申请ID
  applyNo: string                       // 申请编号
  name: string                          // 企业/申请人名称
  contact: string                       // 联系人
  phone: string                         // 联系电话
  applyDate: string                     // 申请日期
  status: 'pending' | 'processing' | 'approved' | 'rejected'  // 状态：待处理 | 处理中 | 已通过 | 已拒绝
  reason?: string                       // 申请理由或拒绝原因
}

/** 申请分页响应结构 */
interface ApplyPageResponse {
  total: number                         // 总记录数
  records: ApplyItem[]                   // 申请列表
}

/**
 * 获取入驻申请列表
 * @returns 申请分页数据
 */
export const getApplyList = (query: ListQuery = {}) => requestData<ApplyPageResponse>(`/api/applies${listQueryString(query)}`)

/**
 * 入驻申请创建/更新请求载荷
 */
export interface ApplyPayload {
  name: string                          // 企业/申请人名称
  contact: string                        // 联系人
  phone: string                          // 联系电话
  applyDate: string                      // 申请日期
  status: ApplyItem['status']            // 状态
  reason?: string                        // 申请理由
}

/**
 * 创建入驻申请
 * @param payload - 申请信息
 * @returns 创建的申请记录
 */
export const createApply = (payload: ApplyPayload) =>
  requestData<ApplyItem>('/api/applies', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

/**
 * 更新入驻申请
 * @param id - 申请ID
 * @param payload - 申请信息
 * @returns 更新后的申请记录
 */
export const updateApply = (id: number, payload: ApplyPayload) =>
  requestData<ApplyItem>(`/api/applies/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

/**
 * 删除入驻申请
 * @param id - 申请ID
 */
export const deleteApply = (id: number) =>
  requestData<null>(`/api/applies/${id}`, {
    method: 'DELETE',
  })

// ==================== 申请材料 ====================

/**
 * 入驻申请材料记录（与企业端同结构）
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
 * 获取入驻申请材料列表（管理端）
 * @param id - 申请ID
 * @returns 材料列表
 */
export const listApplyMaterialsAdmin = (id: number) =>
  requestData<ApplyMaterialItem[]>(`/api/applies/${id}/materials`)

/** 下载申请材料原件，始终携带管理端认证头。 */
export const downloadApplyMaterialAdmin = (id: number, material: ApplyMaterialItem) =>
  downloadParkFile(`/api/applies/${id}/materials/${material.id}/download`, material.fileName)
