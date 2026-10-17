import { use } from 'echarts/core'
import { BarChart, GaugeChart, LineChart, PieChart } from 'echarts/charts'

/** 注册园区总览页使用的折线、柱状、饼图和仪表盘。 */
export function registerDashboardCharts() {
  use([LineChart, BarChart, PieChart, GaugeChart])
}
