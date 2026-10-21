<script setup lang="ts">
import {
  ElMessage,
  ElIcon,
} from 'element-plus'

import { ref, computed, inject, onMounted } from 'vue'
import VChart from 'vue-echarts'
import {
  OfficeBuilding,
  House,
  TrendCharts,
  DataAnalysis,
  CircleCheck,
  Clock,
  Warning,
  ArrowRight,
} from '@element-plus/icons-vue'

import { StatCard, ChartCard } from '@/components/common'
import { useEcharts } from '@/composables/useEcharts'
import { registerDashboardCharts } from '@/composables/echarts/registerDashboardCharts'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { getChartTheme } from '@/utils/chartTheme'
import { useRouter } from 'vue-router'
import { usePermission } from '@/composables/usePermission'
import { exportCsv } from '@/utils/exportCsv'
import { confirmCsvExport } from '@/utils/exportConfirmation'
import { getDashboardOverview, getDashboardChartData } from '@/services/dashboard'

// 初始化 ECharts 公共组件和本页使用的图表类型
const { isDark } = useEcharts()
registerDashboardCharts()
const prefersReducedMotion = useMediaQuery('(prefers-reduced-motion: reduce)')
const chartMotion = computed(() => prefersReducedMotion.value
  ? { animation: false, animationDuration: 0, animationDurationUpdate: 0 }
  : { animation: true, animationDuration: 220, animationDurationUpdate: 140 })
// 图表主题色（canvas 无法解析 CSS 变量，需按主题取实色）
const chartTheme = computed(() => getChartTheme(isDark.value))
const router = useRouter()
const { hasPermission } = usePermission()

// 注入用户信息
const currentUser = inject<{ name: string }>('currentUser', { name: '总管理员' })

type GradientType = 'blue' | 'cyan' | 'purple' | 'orange'
type ReminderType = 'warning' | 'info' | 'danger'

interface StatItem {
  title: string
  value: number
  suffix: string
  trend: number
  trendLabel: string
  gradient: GradientType
}

interface QuickAction {
  title: string
  icon: typeof OfficeBuilding
  color: string
  permission: string
}

interface ReminderItem {
  type: ReminderType
  title: string
  count: number
  desc: string
}

const stats = ref<StatItem[]>([
  { title: '入驻企业', value: 0, suffix: '家', trend: 0, trendLabel: '家', gradient: 'blue' },
  { title: '场地使用', value: 0, suffix: '%', trend: 0, trendLabel: '%', gradient: 'cyan' },
  { title: '车位占用', value: 0, suffix: '%', trend: 0, trendLabel: '%', gradient: 'purple' },
  { title: '待办报修', value: 0, suffix: '项', trend: 0, trendLabel: '项', gradient: 'orange' },
])
const statsLoading = ref(false)

// 图表数据
const contractTrendData = ref<number[]>([0, 0, 0, 0, 0, 0])
const enterpriseGrowthData = ref<number[]>([0, 0, 0, 0, 0, 0])
const repairTypeDistribution = ref<number[]>([0, 0, 0, 0, 0])
const parkingUsageRate = ref(0)

const quickActionItems: QuickAction[] = [
  { title: '添加企业', icon: OfficeBuilding, color: 'var(--accent)', permission: 'enterprise:create' },
  { title: '查看场地', icon: House, color: 'var(--cyan)', permission: 'space:allocate' },
  { title: '处理报修', icon: TrendCharts, color: 'var(--orange)', permission: 'repair:process' },
]
const quickActions = computed(() => quickActionItems.filter(action => hasPermission(action.permission)))

// 运营提醒初始为空，由接口结果填充；请求失败时保持空态。
const reminders = ref<ReminderItem[]>([])

// 月份由服务端提供，避免本地日期与聚合范围不一致。
const monthAxisLabels = ref<string[]>([])

// 品牌色常量
const BRAND_COLORS = {
  blue: '#3b82f6',
  cyan: '#06b6d4',
  purple: '#8b5cf6',
  orange: '#f97316',
} as const

// 通用图表配置
const baseGrid = { left: '3%', right: '4%', bottom: '3%', top: '8%', containLabel: true }

const getBaseAxis = () => ({
  axisLine: { show: false },
  axisTick: { show: false },
  axisLabel: { color: chartTheme.value.textMuted, fontSize: 11 },
})

const tooltipStyle = computed(() => ({
  backgroundColor: chartTheme.value.tooltipBg,
  borderColor: chartTheme.value.tooltipBorder,
  textStyle: { color: chartTheme.value.tooltipText },
}))

const contractTrendOption = computed(() => ({
  ...chartMotion.value,
  backgroundColor: 'transparent',
  tooltip: { trigger: 'axis', ...tooltipStyle.value },
  grid: baseGrid,
  xAxis: {
    ...getBaseAxis(),
    type: 'category',
    boundaryGap: false,
    data: monthAxisLabels.value,
  },
  yAxis: {
    ...getBaseAxis(),
    type: 'value',
    minInterval: 1,
    splitLine: { lineStyle: { color: chartTheme.value.splitLine } },
    axisLabel: { color: chartTheme.value.textMuted, fontSize: 11 },
  },
  series: [{
    name: '签订数量', type: 'line', smooth: true, symbol: 'circle', symbolSize: 6,
    lineStyle: { color: BRAND_COLORS.blue, width: 2.5 },
    itemStyle: { color: BRAND_COLORS.blue, borderWidth: 2, borderColor: chartTheme.value.cardBg },
    areaStyle: {
      color: {
        type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
        colorStops: [
          { offset: 0, color: isDark.value ? 'rgba(59, 130, 246, 0.3)' : 'rgba(59, 130, 246, 0.2)' },
          { offset: 1, color: 'rgba(59, 130, 246, 0.02)' },
        ],
      },
    },
    data: contractTrendData.value,
  }],
}))

const enterpriseBarOption = computed(() => ({
  ...chartMotion.value,
  backgroundColor: 'transparent',
  tooltip: { trigger: 'axis', ...tooltipStyle.value },
  grid: baseGrid,
  xAxis: {
    ...getBaseAxis(),
    type: 'category',
    data: monthAxisLabels.value,
  },
  yAxis: {
    ...getBaseAxis(),
    type: 'value',
    splitLine: { lineStyle: { color: chartTheme.value.splitLine } },
  },
  series: [{
    type: 'bar', barWidth: '45%',
    itemStyle: { borderRadius: [6, 6, 0, 0], color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: BRAND_COLORS.cyan }, { offset: 1, color: '#0891b2' }] } },
    data: enterpriseGrowthData.value,
  }],
}))

const repairPieOption = computed(() => ({
  ...chartMotion.value,
  backgroundColor: 'transparent',
  tooltip: { trigger: 'item', ...tooltipStyle.value, formatter: '{b}: {c} ({d}%)' },
  legend: { orient: 'vertical', right: '2%', top: 'center', itemWidth: 10, itemHeight: 10, itemGap: 8, textStyle: { color: chartTheme.value.textSecondary, fontSize: 12 } },
  series: [{
    type: 'pie', radius: ['40%', '65%'], center: ['28%', '50%'], avoidLabelOverlap: true,
    itemStyle: { borderRadius: 6, borderColor: chartTheme.value.cardBg, borderWidth: 2 },
    label: { show: false },
    emphasis: { scale: true, scaleSize: 8, label: { show: false } },
    data: [
      { value: repairTypeDistribution.value[0] || 0, name: '水电维修', itemStyle: { color: BRAND_COLORS.blue } },
      { value: repairTypeDistribution.value[1] || 0, name: '空调维修', itemStyle: { color: BRAND_COLORS.cyan } },
      { value: repairTypeDistribution.value[2] || 0, name: '消防维修', itemStyle: { color: BRAND_COLORS.purple } },
      { value: repairTypeDistribution.value[3] || 0, name: '门禁维修', itemStyle: { color: BRAND_COLORS.orange } },
      { value: repairTypeDistribution.value[4] || 0, name: '其他', itemStyle: { color: '#94a3b8' } },
    ],
  }],
}))

const parkingGaugeOption = computed(() => ({
  ...chartMotion.value,
  backgroundColor: 'transparent',
  series: [{
    type: 'gauge', startAngle: 200, endAngle: -20, min: 0, max: 100, splitNumber: 5, radius: '80%', center: ['50%', '55%'],
    axisLine: { lineStyle: { width: 10, color: [[0.6, isDark.value ? '#334155' : '#cbd5e1'], [0.75, BRAND_COLORS.blue], [0.85, BRAND_COLORS.cyan], [1, '#ef4444']] } },
    pointer: { icon: 'path://M12.8,0.7l12,40.1H0.7L12.8,0.7z', length: '50%', width: 6, offsetCenter: [0, '-10%'], itemStyle: { color: BRAND_COLORS.blue } },
    axisTick: { show: false },
    splitLine: { show: false },
    axisLabel: { show: false },
    title: { offsetCenter: [0, '70%'], fontSize: 12, color: chartTheme.value.textSecondary, fontWeight: 400 },
    detail: { valueAnimation: !prefersReducedMotion.value, offsetCenter: [0, '30%'], fontSize: 28, fontWeight: 700, formatter: '{value}%', color: chartTheme.value.text },
    data: [{ value: parkingUsageRate.value, name: '使用率' }],
  }],
}))

// 事件处理
const handleAction = (title: string, action: string) => {
  // 添加企业直达园区企业页并自动打开新建对话框（目标页处理 create=1 参数）
  if (title === '添加企业') {
    void router.push({ path: '/park/enterprise', query: { create: '1' } })
    return
  }
  const routeMap: Record<string, string> = {
    '查看场地': '/park/space',
    '处理报修': '/park/repair',
    '到期合同': '/park/contract',
    '待审申请': '/park/apply',
    '待办反馈': '/park/feedback',
  }
  const path = routeMap[title]
  if (path) {
    void router.push(path)
  } else {
    ElMessage({ message: `正在${action}${title}...`, type: 'info', plain: true })
  }
}

const loadOverview = async () => {
  statsLoading.value = true

  try {
    const [overview, chartData] = await Promise.all([
      getDashboardOverview(),
      getDashboardChartData(),
    ])
    stats.value = [
      { title: '入驻企业', value: overview.enterpriseCount, suffix: '家', trend: 0, trendLabel: '家', gradient: 'blue' },
      { title: '场地使用', value: overview.spaceUsageRate, suffix: '%', trend: 0, trendLabel: '%', gradient: 'cyan' },
      { title: '车位占用', value: overview.parkingUsageRate, suffix: '%', trend: 0, trendLabel: '%', gradient: 'purple' },
      { title: '待办报修', value: overview.pendingRepairCount, suffix: '项', trend: 0, trendLabel: '项', gradient: 'orange' },
    ]
    reminders.value = [
      { type: 'warning', title: '到期合同', count: overview.expiringContractCount, desc: '近期需关注续签' },
      { type: 'info', title: '待审申请', count: overview.pendingApplyCount, desc: '新企业申请' },
      { type: 'danger', title: '待办反馈', count: overview.unreadFeedbackCount, desc: '待回复意见建议' },
    ]
    // 图表数据
    monthAxisLabels.value = chartData.months
    contractTrendData.value = chartData.contractTrendData
    enterpriseGrowthData.value = chartData.enterpriseGrowthData
    repairTypeDistribution.value = chartData.repairTypeDistribution
    parkingUsageRate.value = chartData.parkingUsageRate
  } catch (error) {
    ElMessage({
      message: error instanceof Error ? error.message : '园区概况数据加载失败',
      type: 'error',
      plain: true,
    })
  } finally {
    statsLoading.value = false
  }
}

onMounted(() => {
  void loadOverview()
})

/** 导出当前运营概览指标为 CSV */
const exportingReport = ref(false)
const handleExportReport = async () => {
  if (exportingReport.value) return
  exportingReport.value = true
  const rows = [
    ...stats.value.map((item) => [item.title, `${item.value}${item.suffix}`] as (string | number)[]),
    ...reminders.value.map((item) => [item.title, `${item.count} 项（${item.desc}）`] as (string | number)[]),
  ]
  try {
    const confirmed = await confirmCsvExport({
      resource: '运营概览指标',
      scope: '当前已加载的园区指标和提醒数量',
      sensitiveFields: '仅汇总数据，不包含联系人或个人联系方式',
      recordCount: rows.length,
    })
    if (!confirmed) return
    exportCsv(`运营概览_${new Date().toISOString().slice(0, 10)}.csv`, ['指标', '数值'], rows)
    ElMessage({ message: '已导出运营概览', type: 'success', plain: true })
  } finally {
    exportingReport.value = false
  }
}
</script>

<template>
  <div class="dashboard">
    <!-- 页面头部 -->
    <header class="dashboard-header">
      <div class="dashboard-header__left">
        <h1>园区概况</h1>
        <p>欢迎回来，{{ currentUser.name }}。查看园区数据和待办事项。</p>
      </div>
      <div class="dashboard-header__actions">
        <button class="btn park-button--secondary" :disabled="exportingReport" @click="handleExportReport">
          <el-icon :size="14"><DataAnalysis /></el-icon>
          导出概况
        </button>
        <button v-if="hasPermission('enterprise:create')" class="btn park-button--primary" @click="handleAction('添加企业', '打开')">
          <el-icon :size="14"><OfficeBuilding /></el-icon>
          添加企业
        </button>
      </div>
    </header>

    <!-- 统计卡片 -->
    <section class="stats-row">
      <StatCard
        v-for="stat in stats"
        :key="stat.title"
        :title="stat.title"
        :value="stat.value"
        :suffix="stat.suffix"
        :trend="stat.trend"
        :trend-label="stat.trendLabel"
        :gradient="stat.gradient"
        :loading="statsLoading"
      />
    </section>

    <!-- 图表区域 -->
    <section class="charts-row">
      <ChartCard title="签约趋势" subtitle="近6个月签订合同数量" class="chart-flex-1">
        <v-chart :option="contractTrendOption" autoresize style="height: 100%" />
      </ChartCard>
      <ChartCard title="入驻统计" subtitle="近6个月添加企业数量" class="chart-flex-1">
        <v-chart :option="enterpriseBarOption" autoresize style="height: 100%" />
      </ChartCard>
    </section>

    <!-- 下方区域 -->
    <section class="bottom-row">
      <ChartCard title="类型分布" subtitle="本月报修占比" class="chart-col">
        <v-chart :option="repairPieOption" autoresize style="height: 100%" />
      </ChartCard>

      <ChartCard title="车位使用" subtitle="当前车位占用比例" class="chart-col">
        <v-chart :option="parkingGaugeOption" autoresize style="height: 100%" />
      </ChartCard>

      <div class="panel panel--reminder">
        <div class="panel__header">
          <h3><el-icon :size="16"><Warning /></el-icon> 运营提醒</h3>
          <span class="badge badge--danger">待处理</span>
        </div>
        <div class="reminder-list">
          <div v-if="reminders.length === 0" class="reminder-empty">
            {{ statsLoading ? '加载中...' : '暂无运营提醒数据' }}
          </div>
          <div
            v-for="item in reminders"
            :key="item.title"
            class="reminder-item"
            :class="`reminder-item--${item.type}`"
            @click="handleAction(item.title, '跳转到')"
          >
            <div class="reminder-item__icon">
              <el-icon v-if="item.type === 'warning'" :size="16"><Clock /></el-icon>
              <el-icon v-else-if="item.type === 'info'" :size="16"><CircleCheck /></el-icon>
              <el-icon v-else :size="16"><Warning /></el-icon>
            </div>
            <div class="reminder-item__content">
              <strong>{{ item.title }}</strong>
              <span>{{ item.desc }}</span>
            </div>
            <b class="reminder-item__count">{{ item.count }}</b>
            <el-icon :size="12" class="reminder-item__arrow"><ArrowRight /></el-icon>
          </div>
        </div>
      </div>

      <div class="panel panel--quick">
        <div class="panel__header">
          <h3>快捷操作</h3>
        </div>
        <div class="quick-grid">
          <button
            v-for="action in quickActions"
            :key="action.title"
            class="quick-item"
            @click="handleAction(action.title, '打开')"
          >
            <span class="quick-item__icon" :style="{ background: action.color }">
              <el-icon :size="18"><component :is="action.icon" /></el-icon>
            </span>
            <strong>{{ action.title }}</strong>
          </button>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 8px;
  min-height: 0;
  box-sizing: border-box;
}

/* 页面头部 */
.dashboard-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 10px 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
  transition: border-color var(--motion-normal) var(--ease-out);
  box-sizing: border-box;
}

.dashboard-header:hover {
  border-color: var(--border-hover);
}

.dashboard-header__left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.dashboard-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.dashboard-header__actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

/* 按钮 */
.btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 14px;
  border-radius: 10px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition:
    background-color var(--motion-fast) var(--ease-out),
    border-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out),
    box-shadow var(--motion-fast) var(--ease-out),
    transform var(--motion-fast) var(--ease-out);
}

/* 统计卡片行 */
.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  flex-shrink: 0;
}

/* 图表行 */
.charts-row {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 8px;
  flex: 1;
  min-height: 0;
}

.chart-flex-1 {
  min-height: 0;
}

/* 下方区域 - 图表占小比例，提示和操作占大比例 */
.bottom-row {
  display: grid;
  grid-template-columns: 1fr 1fr 1.2fr 1.2fr;
  gap: 8px;
  flex-shrink: 0;
}

.chart-col {
  min-height: 0;
}

/* 面板 */
.panel {
  display: flex;
  flex-direction: column;
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  overflow: hidden;
  transition:
    border-color var(--motion-normal) var(--ease-out),
    box-shadow var(--motion-normal) var(--ease-out);
}

.panel:hover {
  border-color: var(--border-hover);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.06);
}

.panel__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.panel__header h3 {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.badge {
  padding: 3px 8px;
  border-radius: 20px;
  font-size: 10px;
  font-weight: 600;
}

.badge--danger {
  background: linear-gradient(135deg, var(--danger) 0%, #dc2626 100%);
  color: #fff;
  box-shadow: 0 2px 6px var(--danger-bg);
}

/* 提醒列表 */
.reminder-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex: 1;
}

.reminder-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: var(--text-muted);
}

.reminder-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 10px;
  border-radius: 8px;
  background: var(--bg-secondary);
  cursor: pointer;
  transition:
    background-color var(--motion-fast) var(--ease-out),
    border-color var(--motion-fast) var(--ease-out),
    transform var(--motion-fast) var(--ease-out);
  border: 1px solid transparent;
}

.reminder-item:hover {
  background: var(--accent-soft);
  border-color: var(--accent);
  transform: translateX(2px);
}

.reminder-item__icon {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.reminder-item--warning .reminder-item__icon {
  background: var(--warning-bg);
  color: var(--warning);
}

.reminder-item--info .reminder-item__icon {
  background: var(--success-bg);
  color: var(--success);
}

.reminder-item--danger .reminder-item__icon {
  background: var(--danger-bg);
  color: var(--danger);
}

.reminder-item__content {
  flex: 1;
  min-width: 0;
}

.reminder-item__content strong {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-primary);
}

.reminder-item__content span {
  display: block;
  margin-top: 2px;
  font-size: 10px;
  color: var(--text-muted);
}

.reminder-item__count {
  font-size: 18px;
  font-weight: 700;
  color: var(--text-primary);
  min-width: 28px;
  text-align: center;
}

.reminder-item__arrow {
  color: var(--text-muted);
  transition: color var(--motion-fast) var(--ease-out), transform var(--motion-fast) var(--ease-out);
}

.reminder-item:hover .reminder-item__arrow {
  transform: translateX(2px);
  color: var(--accent);
}

/* 快捷操作 */
.quick-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px;
  flex: 1;
}

.quick-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 12px 10px;
  border: none;
  border-radius: 10px;
  background: var(--bg-secondary);
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out), transform var(--motion-fast) var(--ease-out);
}

.quick-item:hover {
  background: var(--accent-soft);
  transform: translateY(-1px);
}

.quick-item:hover .quick-item__icon {
  transform: scale(1.05);
}

.quick-item__icon {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.12);
  transition: transform var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) var(--ease-out);
}

.quick-item strong {
  font-size: 11px;
  font-weight: 600;
  color: var(--text-primary);
}
</style>
