import { requestData } from '@/api/http'

export interface DictItem {
  type: string
  code: string
  label: string
  sortOrder: number
}

export type DictMap = Record<string, DictItem[]>

let dictCache: DictMap | null = null

export const getAllDicts = () =>
  requestData<DictMap>('/api/dicts')

export const getDictsByType = (type: string) =>
  requestData<DictItem[]>('/api/dicts/' + type)

export const loadAllDicts = async (): Promise<DictMap> => {
  if (dictCache) return dictCache
  dictCache = await getAllDicts()
  return dictCache
}

export const getDictLabel = (type: string, code: string): string => {
  if (!dictCache) return code
  const items = dictCache[type] ?? []
  return items.find(item => item.code === code)?.label ?? code
}

export const getDictOptions = (type: string): DictItem[] => {
  if (!dictCache) return []
  return dictCache[type] ?? []
}
