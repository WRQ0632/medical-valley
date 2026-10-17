/**
 * 数据字典服务模块
 * 提供系统字典数据的获取和缓存管理
 */
import { requestData } from '@/api/http'

/**
 * 字典项结构
 */
export interface DictItem {
  type: string                      // 字典类型
  code: string                      // 字典编码
  label: string                     // 字典标签（显示文本）
  sortOrder: number                  // 排序号
}

/** 字典Map结构，键为字典类型，值为该类型下的字典项数组 */
export type DictMap = Record<string, DictItem[]>

/** 界面用词按 type/code 统一；只改显示，不改服务端字典或业务代码。 */
const displayLabels: Record<string, Record<string, string>> = {
  repair_type: { water: '水电维修' },
  feedback_type: { facility: '设施建议', feature: '功能建议' },
  space_status: { reserved: '已预留' },
  parking_status: { occupied: '已占用', reserved: '已预留' },
  contract_status: { expired: '已到期' },
  repair_status: { timeout: '已超时' },
}

const displayItem = (item: DictItem): DictItem => ({
  ...item,
  label: displayLabels[item.type]?.[item.code] ?? item.label,
})

/** 字典缓存，初始化后会被重用 */
let dictCache: DictMap | null = null

/**
 * 获取所有字典数据
 * @returns 完整的字典Map
 */
export const getAllDicts = () =>
  requestData<DictMap>('/api/dicts')

/**
 * 根据类型获取字典项
 * @param type - 字典类型
 * @returns 该类型下的字典项数组
 */
export const getDictsByType = (type: string) =>
  requestData<DictItem[]>('/api/dicts/' + type)

/**
 * 加载所有字典数据（带缓存）
 * @returns 完整的字典Map
 */
export const loadAllDicts = async (): Promise<DictMap> => {
  if (dictCache) return dictCache
  dictCache = await getAllDicts()
  return dictCache
}

/**
 * 根据字典类型和编码获取标签文本
 * @param type - 字典类型
 * @param code - 字典编码
 * @returns 对应的标签文本，如果未找到则返回编码
 */
export const getDictLabel = (type: string, code: string): string => {
  if (!dictCache) return code
  const items = dictCache[type] ?? []
  const item = items.find(item => item.code === code)
  return item ? displayItem(item).label : code
}

/**
 * 获取指定类型的字典选项列表
 * @param type - 字典类型
 * @returns 字典项数组
 */
export const getDictOptions = (type: string): DictItem[] => {
  if (!dictCache) return []
  return (dictCache[type] ?? []).map(displayItem)
}
