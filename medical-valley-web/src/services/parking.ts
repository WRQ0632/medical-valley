import { requestData } from '@/api/http'

export interface ParkingSpaceItem {
  id: number
  spaceNo: string
  location: string
  plate: string
  enterprise: string
  ownerName: string
  status: 'occupied' | 'idle' | 'reserved'
  entryTime: string
}

export interface ParkingUpsertRequest {
  spaceNo: string
  location: string
  areaCode: string
  plate?: string
  enterpriseId?: number
  ownerName?: string
  status: string
}

interface ParkingPageResponse {
  total: number
  records: ParkingSpaceItem[]
}

export const getParkingList = () => requestData<ParkingPageResponse>('/api/parkings')

export const getParkingDetail = (id: number) => requestData<ParkingSpaceItem>(`/api/parkings/${id}`)

export const createParking = (data: ParkingUpsertRequest) =>
  requestData<ParkingSpaceItem>('/api/parkings', {
    method: 'POST',
    body: JSON.stringify(data),
  })

export const updateParking = (id: number, data: ParkingUpsertRequest) =>
  requestData<ParkingSpaceItem>(`/api/parkings/${id}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  })

export const deleteParking = (id: number) =>
  requestData<void>(`/api/parkings/${id}`, {
    method: 'DELETE',
  })
