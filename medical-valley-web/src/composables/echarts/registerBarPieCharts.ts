import { use } from 'echarts/core'
import { BarChart, PieChart } from 'echarts/charts'

/** 注册企业、报修、反馈和账号页面使用的柱状图与饼图。 */
export function registerBarPieCharts() {
  use([BarChart, PieChart])
}
