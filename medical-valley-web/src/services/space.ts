import { listQueryString, type ListQuery } from '@/composables/useServerList'
/**
 * 场地管理服务模块
 * 提供场地/工位信息的增删改查操作
 */
import { requestData } from '@/api/http'

/**
 * 场地记录结构
 */
export interface SpaceItem {
  id: number                                    // 场地ID
  code: string                                  // 场地编号
  name: string                                   // 场地名称
  location: string                               // 所在位置
  building: string                               // 所属楼宇
  floor: number                                  // 楼层
  area: number                                   // 面积（平方米）
  capacity: number                               // 可容纳人数
  status: 'available' | 'reserved' | 'in-use' | 'maintenance'  // 状态：可用 | 已预约 | 使用中 | 维护中
  enterpriseId: number | null                     // 关联企业ID（无关联为 null）
  enterprise: string | null                       // 所属企业（无关联为 null）
}

/** 场地分页响应结构 */
interface SpacePageResponse {
  total: number                                  // 总记录数
  records: SpaceItem[]                           // 场地列表
}

/**
 * 获取场地列表
 * @returns 场地分页数据
 */
export const getSpaceList = (query: ListQuery = {}) => requestData<SpacePageResponse>(`/api/spaces${listQueryString(query)}`)

export const getSpaceBuildingOptions = () => requestData<string[]>('/api/spaces/buildings')

/**
 * 场地创建/更新请求载荷
 */
export interface SpacePayload {
  code: string                                   // 场地编号
  name: string                                    // 场地名称
  location: string                                // 所在位置
  building: string                                // 所属楼宇
  floor: number                                   // 楼层
  area: number                                    // 面积
  capacity: number                                // 可容纳人数
  status: SpaceItem['status']                      // 状态
  enterpriseId?: number | null                     // 关联企业ID
}

/**
 * 创建场地
 * @param payload - 场地信息
 * @returns 创建的场地记录
 */
export const createSpace = (payload: SpacePayload) =>
  requestData<SpaceItem>('/api/spaces', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

/**
 * 更新场地信息
 * @param id - 场地ID
 * @param payload - 场地信息
 * @returns 更新后的场地记录
 */
export const updateSpace = (id: number, payload: SpacePayload) =>
  requestData<SpaceItem>(`/api/spaces/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

/**
 * 删除场地
 * @param id - 场地ID
 */
export const deleteSpace = (id: number) =>
  requestData<null>(`/api/spaces/${id}`, {
    method: 'DELETE',
  })
