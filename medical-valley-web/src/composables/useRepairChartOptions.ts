import { computed, type Ref } from 'vue'
import { getDictLabel } from '@/services/dict'
import type { ListSummary } from '@/services/listSummary'
import type { RepairStats } from '@/services/repair'
import { useEcharts } from '@/composables/useEcharts'
import { registerBarPieCharts } from '@/composables/echarts/registerBarPieCharts'
import { getChartTheme } from '@/utils/chartTheme'

export const REPAIR_BRAND_COLORS = {
  blue: '#3b82f6',
  cyan: '#06b6d4',
  purple: '#8b5cf6',
  orange: '#f97316',
  red: '#ef4444',
} as const

const TYPE_CHART_COLORS = ['#2563eb', '#16a34a', '#dc2626', '#d97706', '#64748b']

/** 报修页面统计图表的主题、数据映射和 ECharts 配置。 */
export function useRepairChartOptions(summary: Ref<ListSummary>, repairStats: Ref<RepairStats>) {
  const { isDark } = useEcharts()
  registerBarPieCharts()
  const chartTheme = computed(() => getChartTheme(isDark.value))

  const typeDistribution = computed(() => [
    { name: '水电维修', value: summary.value.byType.water ?? 0 },
    { name: '空调维修', value: summary.value.byType.ac ?? 0 },
    { name: '消防维修', value: summary.value.byType.fire ?? 0 },
    { name: '门禁维修', value: summary.value.byType.access ?? 0 },
    { name: '其他', value: summary.value.byType.other ?? 0 },
  ])

  const pieOption = computed(() => ({
    backgroundColor: 'transparent',
    tooltip: {
      trigger: 'item',
      backgroundColor: chartTheme.value.tooltipBg,
      borderColor: chartTheme.value.tooltipBorder,
      textStyle: { color: chartTheme.value.tooltipText },
    },
    legend: {
      orient: 'vertical',
      right: '5%',
      top: 'center',
      textStyle: { color: chartTheme.value.textSecondary, fontSize: 11 },
    },
    series: [{
      type: 'pie',
      radius: ['45%', '70%'],
      center: ['35%', '50%'],
      avoidLabelOverlap: false,
      itemStyle: {
        borderRadius: 6,
        borderColor: chartTheme.value.cardBg,
        borderWidth: 2,
      },
      label: { show: false },
      emphasis: { label: { show: false } },
      data: typeDistribution.value.map((item, index) => ({
        ...item,
        itemStyle: { color: TYPE_CHART_COLORS[index] },
      })),
    }],
  }))

  const statusStatsOption = computed(() => ({
    backgroundColor: 'transparent',
    tooltip: {
      trigger: 'axis',
      backgroundColor: chartTheme.value.tooltipBg,
      borderColor: chartTheme.value.tooltipBorder,
      textStyle: { color: chartTheme.value.tooltipText },
      formatter: '{b}: {c} 单',
    },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '15%', containLabel: true },
    xAxis: {
      type: 'category',
      data: [
        getDictLabel('repair_status', 'pending'),
        getDictLabel('repair_status', 'processing'),
        getDictLabel('repair_status', 'completed'),
        getDictLabel('repair_status', 'timeout'),
      ],
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: chartTheme.value.textSecondary, fontSize: 11 },
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: chartTheme.value.textMuted, fontSize: 10 },
      splitLine: { lineStyle: { color: chartTheme.value.splitLine, type: 'dashed' } },
    },
    series: [{
      type: 'bar',
      data: [
        { value: repairStats.value.pendingCount, itemStyle: { color: REPAIR_BRAND_COLORS.orange, borderRadius: [4, 4, 0, 0] } },
        { value: repairStats.value.processingCount, itemStyle: { color: REPAIR_BRAND_COLORS.blue, borderRadius: [4, 4, 0, 0] } },
        { value: repairStats.value.completedCount, itemStyle: { color: REPAIR_BRAND_COLORS.cyan, borderRadius: [4, 4, 0, 0] } },
        { value: repairStats.value.timeoutCount, itemStyle: { color: REPAIR_BRAND_COLORS.red, borderRadius: [4, 4, 0, 0] } },
      ],
      barWidth: '40%',
      label: {
        show: true,
        position: 'top',
        formatter: '{c}',
        color: chartTheme.value.text,
        fontSize: 12,
        fontWeight: 'bold',
      },
    }],
  }))

  return { pieOption, statusStatsOption }
}
