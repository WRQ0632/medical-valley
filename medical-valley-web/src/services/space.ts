import { requestData } from '@/api/http'

export interface SpaceItem {
  id: number
  code: string
  name: string
  location: string
  building: string
  floor: number
  area: number
  capacity: number
  status: 'available' | 'reserved' | 'in-use' | 'maintenance'
  enterpriseId?: number
  enterprise?: string
}

interface SpacePageResponse {
  total: number
  records: SpaceItem[]
}

export const getSpaceList = () => requestData<SpacePageResponse>('/api/spaces')

export interface SpacePayload {
  code: string
  name: string
  location: string
  building: string
  floor: number
  area: number
  capacity: number
  status: SpaceItem['status']
  enterpriseId?: number | null
}

export const createSpace = (payload: SpacePayload) =>
  requestData<SpaceItem>('/api/spaces', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

export const updateSpace = (id: number, payload: SpacePayload) =>
  requestData<SpaceItem>(`/api/spaces/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

export const deleteSpace = (id: number) =>
  requestData<null>(`/api/spaces/${id}`, {
    method: 'DELETE',
  })
