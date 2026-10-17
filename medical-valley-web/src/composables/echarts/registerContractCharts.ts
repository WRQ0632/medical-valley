import { use } from 'echarts/core'
import { LineChart, PieChart } from 'echarts/charts'

/** 注册合同页面使用的折线图与饼图。 */
export function registerContractCharts() {
  use([LineChart, PieChart])
}
