import { listQueryString, type ListQuery } from '@/composables/useServerList'
/**
 * 车位管理服务模块
 * 提供车位信息的增删改查操作
 */
import { requestData } from '@/api/http'

/**
 * 车位记录结构
 */
export interface ParkingSpaceItem {
  id: number                              // 车位ID
  spaceNo: string                          // 车位编号
  location: string                        // 车位位置
  areaCode: string                         // 停车区域编码
  plate: string                            // 车牌号
  enterpriseId: number | null              // 所属企业ID（无关联时为 null）
  enterprise: string                       // 所属企业
  ownerName: string                        // 车主姓名
  status: 'occupied' | 'idle' | 'reserved'  // 状态：已占用 | 空闲 | 已预约
  entryTime: string                        // 进入时间
}

/** 车位创建/更新请求结构 */
export interface ParkingUpsertRequest {
  spaceNo: string                          // 车位编号
  location: string                         // 车位位置
  areaCode: string                         // 区域编码
  plate?: string                           // 车牌号
  enterpriseId?: number | null              // 关联企业ID；null 表示解除关联
  ownerName?: string                       // 车主姓名
  status: string                           // 状态
}

export interface ParkingBatchAssignmentRequest {
  ids: number[]
  enterpriseId: number | null
}

/** 车位分页响应结构 */
interface ParkingPageResponse {
  total: number                            // 总记录数
  records: ParkingSpaceItem[]               // 车位列表
}

/**
 * 获取车位列表
 * @returns 车位分页数据
 */
export const getParkingList = (query: ListQuery = {}) => requestData<ParkingPageResponse>(`/api/parkings${listQueryString(query)}`)

export const getParkingAreaOptions = () => requestData<string[]>('/api/parkings/areas')

export const updateParkingEnterpriseAssignments = (data: ParkingBatchAssignmentRequest) =>
  requestData<null>('/api/parkings/batch-assignment', {
    method: 'POST',
    body: JSON.stringify(data),
  })

/**
 * 获取车位详情
 * @param id - 车位ID
 * @returns 车位详细信息
 */
export const getParkingDetail = (id: number) => requestData<ParkingSpaceItem>(`/api/parkings/${id}`)

/**
 * 创建车位
 * @param data - 车位信息
 * @returns 创建的车位记录
 */
export const createParking = (data: ParkingUpsertRequest) =>
  requestData<ParkingSpaceItem>('/api/parkings', {
    method: 'POST',
    body: JSON.stringify(data),
  })

/**
 * 更新车位信息
 * @param id - 车位ID
 * @param data - 车位信息
 * @returns 更新后的车位记录
 */
export const updateParking = (id: number, data: ParkingUpsertRequest) =>
  requestData<ParkingSpaceItem>(`/api/parkings/${id}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  })

/**
 * 删除车位
 * @param id - 车位ID
 */
export const deleteParking = (id: number) =>
  requestData<void>(`/api/parkings/${id}`, {
    method: 'DELETE',
  })
