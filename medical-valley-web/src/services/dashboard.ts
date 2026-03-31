import { requestData } from '@/api/http'

export interface DashboardOverview {
  enterpriseCount: number
  spaceUsageRate: number
  parkingUsageRate: number
  pendingRepairCount: number
  pendingApplyCount: number
  expiringContractCount: number
  unreadFeedbackCount: number
}

export interface DashboardChartData {
  spaceTrendData: number[]
  enterpriseGrowthData: number[]
  repairTypeDistribution: number[]
  parkingUsageRate: number
}

export const getDashboardOverview = () => requestData<DashboardOverview>('/api/dashboard/overview')

export const getDashboardChartData = () => requestData<DashboardChartData>('/api/dashboard/chart-data')
