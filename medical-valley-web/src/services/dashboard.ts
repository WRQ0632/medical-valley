/**
 * 仪表盘服务模块
 * 提供园区管理后台首页的数据统计和图表数据
 */
import { requestData } from '@/api/http'

/**
 * 仪表盘概览数据
 */
export interface DashboardOverview {
  enterpriseCount: number           // 企业总数
  spaceUsageRate: number            // 场地使用率
  parkingUsageRate: number          // 车位使用率
  pendingRepairCount: number         // 待处理报修数量
  pendingApplyCount: number          // 待处理入驻申请数量
  expiringContractCount: number      // 即将到期合同数量
  unreadFeedbackCount: number        // 未读反馈数量
}

/**
 * 仪表盘图表数据
 */
export interface DashboardChartData {
  spaceTrendData: number[]           // 场地趋势数据
  enterpriseGrowthData: number[]     // 企业增长数据
  repairTypeDistribution: number[]   // 报修类型分布
  parkingUsageRate: number          // 车位使用率
}

/**
 * 获取仪表盘概览数据
 * @returns 包含各类统计指标的概览数据
 */
export const getDashboardOverview = () => requestData<DashboardOverview>('/api/dashboard/overview')

/**
 * 获取仪表盘图表数据
 * @returns 用于图表展示的趋势和分布数据
 */
export const getDashboardChartData = () => requestData<DashboardChartData>('/api/dashboard/chart-data')
