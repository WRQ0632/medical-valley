<script setup lang="ts">
import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { ref, computed, onMounted, reactive, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import VChart from 'vue-echarts'
import {
  Document,
  Plus,
  Search,
  Download,
  Edit,
  Delete,
  View,
  Warning,
  Clock,
} from '@element-plus/icons-vue'

import { StatCard, ChartCard } from '@/components/common'
import { useEcharts } from '@/composables/useEcharts'
import { getChartTheme } from '@/utils/chartTheme'
import {
  createContract,
  deleteContract,
  getContractAmountTrend,
  getContractList,
  getExpiringContracts,
  updateContract,
  type ContractAmountTrend,
  type ContractItem,
  type ContractPayload,
} from '@/services/contract'
import { getEnterpriseList, type EnterpriseItem } from '@/services/enterprise'
import { usePermission } from '@/composables/usePermission'
import { getDictLabel, getDictOptions } from '@/services/dict'
import { exportCsv, fetchAllPages } from '@/utils/exportCsv'

const { isDark } = useEcharts()
// 图表主题色（canvas 无法解析 CSS 变量，需按主题取实色）
const chartTheme = computed(() => getChartTheme(isDark.value))
const { hasPermission } = usePermission()

type GradientType = 'blue' | 'cyan' | 'purple' | 'orange'
type ContractType = ContractItem['contractType']
type ContractStatus = ContractItem['status']

const searchQuery = ref('')
const statusFilter = ref<string>('all')
const typeFilter = ref<string>('all')
const enterpriseOptions = ref<EnterpriseItem[]>([])
const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit' | 'view'>('create')
const currentContractId = ref<number | null>(null)
const submitting = ref(false)
const contractForm = reactive<ContractPayload>({
  contractNo: '',
  enterpriseId: 0,
  contractType: 'lease',
  signingDate: '',
  expireDate: '',
  status: 'active',
  amount: 0,
})

const statusOptions = [
  { label: '全部状态', value: 'all' },
  ...getDictOptions('contract_status').map(d => ({ label: d.label, value: d.code })),
]

const typeOptions = [
  { label: '全部类型', value: 'all' },
  ...getDictOptions('contract_type').map(d => ({ label: d.label, value: d.code })),
]

const BRAND_COLORS = {
  blue: '#3b82f6',
  cyan: '#06b6d4',
  purple: '#8b5cf6',
  orange: '#f97316',
} as const

const typeColors = {
  lease: BRAND_COLORS.blue,
  service: BRAND_COLORS.cyan,
  management: BRAND_COLORS.purple,
  other: BRAND_COLORS.orange,
}

const { summary, loading: summaryLoading, error: summaryError, reload: loadSummary } = useListSummary('contract')
const { records: contracts, total, currentPage, pageSize, loading, error: listError, reload } =
  useServerList<ContractItem>(getContractList, () => ({ keyword: searchQuery.value, status: statusFilter.value, type: typeFilter.value }), 10)

const totalAmount = computed(() => summary.value.amount)

const stats = computed(() => [
  { title: '有效合同', value: (summary.value.byStatus['active'] ?? 0), suffix: '份', trend: 0, trendLabel: '', gradient: 'blue' as GradientType },
  { title: '即将到期', value: (summary.value.byStatus['expiring'] ?? 0), suffix: '份', trend: 0, trendLabel: '', gradient: 'orange' as GradientType },
  { title: '已到期', value: (summary.value.byStatus['expired'] ?? 0), suffix: '份', trend: 0, trendLabel: '', gradient: 'purple' as GradientType },
  { title: '合同总金额', value: totalAmount.value, suffix: '元', trend: 0, trendLabel: '', gradient: 'cyan' as GradientType },
])


const expiringWithin3Days = ref<ContractItem[]>([])
const loadExpiring = async () => {
  try { expiringWithin3Days.value = (await getExpiringContracts(3, 10)).records }
  catch { expiringWithin3Days.value = []; ElMessage.error('加载到期提醒失败') }
}

// 合同金额月度趋势（接口返回单位为元，图表按万元展示）
const monthlyTrend = ref<ContractAmountTrend>({ months: [], amounts: [] })
const monthlyTrendData = computed(() => monthlyTrend.value.amounts.map(amount => Math.round(amount / 10000)))
const monthlyTrendPeak = computed(() => (monthlyTrendData.value.length ? Math.max(...monthlyTrendData.value) : 0))
const monthlyTrendAverage = computed(() => {
  if (monthlyTrendData.value.length === 0) return 0
  const total = monthlyTrendData.value.reduce((sum, value) => sum + value, 0)
  return Math.round(total / monthlyTrendData.value.length)
})

const paginatedContracts = computed(() => contracts.value)

const getStatusLabel = (status: ContractStatus) => {
  return getDictLabel('contract_status', status)
}

const getTypeLabel = (type: ContractType) => {
  return getDictLabel('contract_type', type)
}

/** 导出当前筛选条件下的全部合同记录为 CSV */
const exporting = ref(false)
const handleExport = async () => {
  if (exporting.value) {
    return
  }
  exporting.value = true
  try {
    const all = await fetchAllPages(getContractList, {
      keyword: searchQuery.value,
      status: statusFilter.value,
      type: typeFilter.value,
    })
    exportCsv(
      `合同列表_${new Date().toISOString().slice(0, 10)}.csv`,
      ['合同编号', '企业名称', '合同类型', '签订日期', '到期日期', '状态', '合同金额（元）'],
      all.map((item) => [
        item.contractNo, item.enterpriseName, getTypeLabel(item.contractType),
        item.signingDate, item.expireDate, getStatusLabel(item.status), item.amount,
      ]),
    )
    ElMessage({ message: `已导出 ${all.length} 条合同记录`, type: 'success', plain: true })
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '导出失败', type: 'error', plain: true })
  } finally {
    exporting.value = false
  }
}

const formatAmount = (amount: number) => {
  return new Intl.NumberFormat('zh-CN', {
    style: 'currency',
    currency: 'CNY',
    minimumFractionDigits: 0,
  }).format(amount)
}

/** 快捷统计（全部来自真实接口数据）：本月签订金额、全部合同、平均金额、租赁占比 */
const formatWan = (amount: number) => (amount >= 10000 ? `${(amount / 10000).toFixed(1)}万` : `${Math.round(amount)}元`)
const currentMonthAmount = computed(() => {
  const amounts = monthlyTrend.value.amounts
  return amounts.length === 0 ? '0' : formatWan(amounts[amounts.length - 1]!)
})
const totalContracts = computed(() => `${summary.value.total}份`)
const averageAmount = computed(() => (
  summary.value.total === 0 ? '0' : formatWan(summary.value.amount / summary.value.total)
))
const leaseRatio = computed(() => (
  summary.value.total === 0 ? '0%'
    : `${Math.round(((summary.value.byType['lease'] ?? 0) / summary.value.total) * 100)}%`
))

const formatDate = (dateStr: string) => {
  const date = new Date(dateStr)
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

const getDaysRemaining = (dateStr: string) => {
  const now = new Date()
  const target = new Date(dateStr)
  const diff = Math.ceil((target.getTime() - now.getTime()) / (1000 * 60 * 60 * 24))
  return diff
}

/** 本地时区的今日日期（toISOString 是 UTC，0–8 点会差一天） */
const localToday = () => {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

const resetContractForm = () => {
  currentContractId.value = null
  contractForm.contractNo = ''
  contractForm.enterpriseId = enterpriseOptions.value[0]?.id ?? 0
  contractForm.contractType = 'lease'
  contractForm.signingDate = localToday()
  contractForm.expireDate = localToday()
  contractForm.status = 'active'
  contractForm.amount = 0
}

const loadContracts = async () => { await Promise.all([reload(), loadSummary(), loadExpiring(), loadAmountTrend()]) }

let enterpriseRequest = 0
const loadEnterpriseOptions = async (keyword = '') => {
  const request = ++enterpriseRequest
  try {
    const data = await getEnterpriseList({ keyword, page: 1, pageSize: 30 })
    if (request !== enterpriseRequest) return
    enterpriseOptions.value = data.records
    const firstEnterprise = enterpriseOptions.value[0]
    if (!keyword && !contractForm.enterpriseId && firstEnterprise) {
      contractForm.enterpriseId = firstEnterprise.id
    }
  } catch (error) {
    console.error(error)
  }
}

const loadAmountTrend = async () => {
  try {
    monthlyTrend.value = await getContractAmountTrend()
  } catch (error) {
    console.error(error)
  }
}

let dialogRequest = 0
const openContractDialog = async (mode: 'create' | 'edit' | 'view', item?: ContractItem) => {
  const request = ++dialogRequest
  if (item) await loadEnterpriseOptions(item.enterpriseName)
  if (request !== dialogRequest) return
  dialogMode.value = mode

  if (!item) {
    resetContractForm()
  } else {
    currentContractId.value = item.id
    contractForm.contractNo = item.contractNo
    contractForm.enterpriseId = item.enterpriseId ?? enterpriseOptions.value.find((enterprise) => enterprise.name === item.enterpriseName)?.id ?? 0
    contractForm.contractType = item.contractType
    contractForm.signingDate = item.signingDate
    contractForm.expireDate = item.expireDate
    contractForm.status = item.status
    contractForm.amount = item.amount
  }

  dialogVisible.value = true
}

const validateContractForm = () => {
  if (!contractForm.contractNo.trim()) return '合同编号不能为空'
  if (!contractForm.enterpriseId) return '请选择关联企业'
  if (!contractForm.signingDate || !contractForm.expireDate) return '签订日期和到期日期不能为空'
  if (contractForm.expireDate < contractForm.signingDate) return '到期日期不能早于签订日期'
  if (contractForm.amount < 0) return '合同金额不能为负数'
  return ''
}

const submitContract = async () => {
  const validationError = validateContractForm()
  if (validationError) {
    ElMessage({ message: validationError, type: 'warning', plain: true })
    return
  }

  submitting.value = true

  try {
    if (dialogMode.value === 'create') {
      await createContract({ ...contractForm })
      ElMessage({ message: '合同创建成功', type: 'success', plain: true })
    } else if (currentContractId.value != null) {
      await updateContract(currentContractId.value, { ...contractForm })
      ElMessage({ message: '合同更新成功', type: 'success', plain: true })
    }

    dialogVisible.value = false
    await loadContracts()
  } catch (error) {
    ElMessage({
      message: error instanceof Error ? error.message : '合同保存失败',
      type: 'error',
      plain: true,
    })
  } finally {
    submitting.value = false
  }
}

const handleAction = async (action: string, row?: ContractItem) => {
  if (action === '新增合同') {
    openContractDialog('create')
    return
  }

  if (!row) {
    return
  }

  if (action === '查看') {
    openContractDialog('view', row)
    return
  }

  if (action === '编辑') {
    openContractDialog('edit', row)
    return
  }

  if (action === '删除') {
    try {
      await ElMessageBox.confirm(`确认删除合同“${row.contractNo}”吗？`, '删除确认', {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
      })

      await deleteContract(row.id)
      ElMessage({ message: '合同删除成功', type: 'success', plain: true })
      await loadContracts()
    } catch (error) {
      if (error === 'cancel') {
        return
      }
      ElMessage({
        message: error instanceof Error ? error.message : '合同删除失败',
        type: 'error',
        plain: true,
      })
    }
  }
}


const tooltipStyle = computed(() => ({
  backgroundColor: chartTheme.value.tooltipBg,
  borderColor: chartTheme.value.tooltipBorder,
  textStyle: { color: chartTheme.value.tooltipText },
}))

const baseGrid = { left: 8, right: 10, bottom: 8, top: 14, containLabel: true }

const getBaseAxis = () => ({
  axisLine: { show: false },
  axisTick: { show: false },
  axisLabel: { color: chartTheme.value.textMuted, fontSize: 10 },
})

const monthlyTrendOption = computed(() => ({
  backgroundColor: 'transparent',
  tooltip: {
    trigger: 'axis',
    ...tooltipStyle.value,
    formatter: '{b}<br />合同金额：{c} 万元',
    padding: [10, 12],
    borderWidth: 1,
  },
  grid: baseGrid,
  xAxis: {
    ...getBaseAxis(),
    type: 'category',
    boundaryGap: false,
    axisLabel: {
      color: chartTheme.value.textMuted,
      fontSize: 10,
      margin: 12,
    },
    data: monthlyTrend.value.months,
  },
  yAxis: {
    ...getBaseAxis(),
    type: 'value',
    min: 0,
    splitLine: {
      lineStyle: {
        color: isDark.value ? 'rgba(148, 163, 184, 0.14)' : 'rgba(148, 163, 184, 0.16)',
        width: 1,
      },
    },
    axisLabel: { color: chartTheme.value.textMuted, fontSize: 10, formatter: '{value}万', margin: 10 },
  },
  series: [{
    name: '合同金额',
    type: 'line',
    smooth: true,
    symbol: 'circle',
    symbolSize: 7,
    showSymbol: true,
    lineStyle: {
      color: BRAND_COLORS.cyan,
      width: 3,
      shadowColor: isDark.value ? 'rgba(34, 211, 238, 0.18)' : 'rgba(6, 182, 212, 0.16)',
      shadowBlur: 10,
    },
    itemStyle: {
      color: '#ffffff',
      borderWidth: 3,
      borderColor: BRAND_COLORS.cyan,
    },
    emphasis: {
      scale: 1.15,
    },
    areaStyle: {
      color: {
        type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
        colorStops: [
          { offset: 0, color: isDark.value ? 'rgba(6, 182, 212, 0.22)' : 'rgba(6, 182, 212, 0.18)' },
          { offset: 0.65, color: isDark.value ? 'rgba(6, 182, 212, 0.08)' : 'rgba(6, 182, 212, 0.05)' },
          { offset: 1, color: 'rgba(6, 182, 212, 0)' },
        ],
      },
    },
    data: monthlyTrendData.value,
  }],
}))

const contractTypePieOption = computed(() => {
  const typeData = {
    lease: (summary.value.byType['lease'] ?? 0),
    service: (summary.value.byType['service'] ?? 0),
    management: (summary.value.byType['management'] ?? 0),
    other: (summary.value.byType['other'] ?? 0),
  }
  return {
    backgroundColor: 'transparent',
    tooltip: { trigger: 'item', ...tooltipStyle.value, formatter: '{b}: {c}份 ({d}%)' },
    legend: {
      orient: 'vertical',
      right: '4%',
      top: 'middle',
      itemWidth: 10,
      itemHeight: 10,
      itemGap: 10,
      textStyle: { color: chartTheme.value.textSecondary, fontSize: 12 },
    },
    series: [{
      type: 'pie',
      radius: ['56%', '78%'],
      center: ['32%', '52%'],
      avoidLabelOverlap: true,
      itemStyle: { borderRadius: 6, borderColor: chartTheme.value.cardBg, borderWidth: 2 },
      label: { show: false },
      emphasis: { scale: true, scaleSize: 8, label: { show: false } },
      data: [
        { value: typeData.lease, name: '租赁合同', itemStyle: { color: typeColors.lease } },
        { value: typeData.service, name: '服务合同', itemStyle: { color: typeColors.service } },
        { value: typeData.management, name: '管理合同', itemStyle: { color: typeColors.management } },
        { value: typeData.other, name: '其他合同', itemStyle: { color: typeColors.other } },
      ],
    }],
  }
})

// 顶栏「新建」快捷入口带 create=1 跳转进来时，有权限则直接打开新建对话框
const route = useRoute()
const router = useRouter()
const maybeOpenCreate = () => {
  if (route.query.create !== '1') {
    return
  }
  void router.replace({ query: {} })
  if (hasPermission('contract:create')) {
    void openContractDialog('create')
  }
}
watch(() => route.query.create, maybeOpenCreate)

onMounted(() => {
  resetContractForm()
  void loadEnterpriseOptions()
  void loadContracts()
  maybeOpenCreate()
})


</script>

<template>
  <div class="contract">
    <!-- 页面头部 -->
    <header class="contract-header">
      <div class="contract-header__left">
        <h1>合同管理</h1>
        <p>管理园区企业合同，支持新增、编辑和状态跟踪。</p>
      </div>
      <div class="contract-header__actions">
        <button class="btn btn--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出数据' }}
        </button>
        <button v-if="hasPermission('contract:create')" class="btn btn--primary" @click="handleAction('新增合同')">
          <el-icon :size="14"><Plus /></el-icon>
          新增合同
        </button>
      </div>
    </header>

    <!-- 统计卡片 -->
    <p style="color: var(--text-secondary); font-size: 12px">以下统计为全部记录，不随列表筛选或翻页变化</p>
    <section v-if="!summaryLoading && !summaryError" class="stats-row">
      <StatCard
        v-for="stat in stats"
        :key="stat.title"
        :title="stat.title"
        :value="stat.value"
        :suffix="stat.suffix"
        :trend="stat.trend"
        :trend-label="stat.trendLabel"
        :gradient="stat.gradient"
      />
    </section>

    <!-- 图表区域 -->
    <section class="charts-row">
      <!-- 左侧图表区 -->
      <div class="charts-left">
        <ChartCard v-if="!summaryLoading && !summaryError" title="合同金额月度趋势" subtitle="近12个月合同金额变化" class="chart-flex-1 chart-flex-1--trend">
          <template #actions>
            <div class="chart-summary">
              <span class="chart-summary__item">
                峰值
                <strong>{{ monthlyTrendPeak }}万</strong>
              </span>
              <span class="chart-summary__divider"></span>
              <span class="chart-summary__item">
                均值
                <strong>{{ monthlyTrendAverage }}万</strong>
              </span>
            </div>
          </template>
          <v-chart :option="monthlyTrendOption" autoresize class="trend-chart" />
        </ChartCard>
        <ChartCard v-if="!summaryLoading && !summaryError" title="合同类型分布" subtitle="各类型合同占比" class="chart-flex-1">
          <v-chart :option="contractTypePieOption" autoresize class="pie-chart" />
        </ChartCard>
      </div>

      <!-- 右侧到期提醒 -->
      <div class="charts-right">
        <div class="panel panel--reminder">
          <div class="panel__header">
            <h3><el-icon :size="16"><Warning /></el-icon> 即将到期提醒</h3>
            <span class="badge badge--warning" v-if="expiringWithin3Days.length > 0">
              {{ summary.nearExpiryCount }}份
            </span>
          </div>
          <div class="reminder-list" v-if="expiringWithin3Days.length > 0">
            <div
              v-for="item in expiringWithin3Days"
              :key="item.id"
              class="reminder-item"
              @click="handleAction('查看', item)"
            >
              <div class="reminder-item__icon">
                <el-icon :size="16"><Clock /></el-icon>
              </div>
              <div class="reminder-item__content">
                <strong>{{ item.enterpriseName }}</strong>
                <span>{{ item.contractNo }}</span>
              </div>
              <div class="reminder-item__right">
                <b class="reminder-item__days" :class="{ 'danger': getDaysRemaining(item.expireDate) <= 1 }">
                  {{ getDaysRemaining(item.expireDate) }}天
                </b>
                <span class="reminder-item__date">{{ formatDate(item.expireDate) }}</span>
              </div>
            </div>
          </div>
          <div class="reminder-empty" v-else>
            <el-icon :size="32"><Clock /></el-icon>
            <span>暂无即将到期的合同</span>
          </div>
        </div>

        <div class="panel panel--quick">
          <div class="panel__header">
            <h3>快捷统计</h3>
          </div>
          <div class="quick-stats">
            <div class="quick-stat">
              <span class="quick-stat__label">本月签订</span>
              <span class="quick-stat__value" style="color: var(--accent)">{{ currentMonthAmount }}</span>
            </div>
            <div class="quick-stat">
              <span class="quick-stat__label">全部合同</span>
              <span class="quick-stat__value" style="color: var(--warning)">{{ totalContracts }}</span>
            </div>
            <div class="quick-stat">
              <span class="quick-stat__label">平均金额</span>
              <span class="quick-stat__value" style="color: var(--cyan)">{{ averageAmount }}</span>
            </div>
            <div class="quick-stat">
              <span class="quick-stat__label">租赁占比</span>
              <span class="quick-stat__value" style="color: var(--purple)">{{ leaseRatio }}</span>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- 表格区域包装器 -->
    <section class="table-section">
      <!-- 搜索筛选 -->
      <div class="filter-bar">
        <div class="search-box">
          <el-icon :size="16"><Search /></el-icon>
          <input
            v-model="searchQuery"
            type="text"
            placeholder="搜索合同编号、企业名称..."
          />
        </div>
        <div class="filter-controls">
          <el-select v-model="statusFilter" class="filter-select">
            <el-option
              v-for="opt in statusOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
          <el-select v-model="typeFilter" class="filter-select">
            <el-option
              v-for="opt in typeOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </div>
      </div>

      <!-- 表格 -->
      <div class="table-container">
        <table class="data-table">
          <thead>
            <tr>
              <th>合同编号</th>
              <th>关联企业</th>
              <th>合同类型</th>
              <th>签订日期</th>
              <th>到期日期</th>
              <th>状态</th>
              <th>金额</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in paginatedContracts" :key="item.id">
              <td>
                <div class="contract-no">
                  <span class="contract-icon">
                    <el-icon :size="14"><Document /></el-icon>
                  </span>
                  {{ item.contractNo }}
                </div>
              </td>
              <td>{{ item.enterpriseName }}</td>
              <td>
                <span class="type-tag" :style="{ '--tag-color': typeColors[item.contractType] }">
                  {{ getTypeLabel(item.contractType) }}
                </span>
              </td>
              <td>{{ item.signingDate }}</td>
              <td>{{ item.expireDate }}</td>
              <td>
                <span class="status-tag" :class="`status-tag--${item.status}`">
                  {{ getStatusLabel(item.status) }}
                </span>
              </td>
              <td class="amount-cell">{{ formatAmount(item.amount) }}</td>
              <td>
                <div class="action-buttons">
                  <button class="action-btn" title="查看" @click="handleAction('查看', item)">
                    <el-icon :size="14"><View /></el-icon>
                  </button>
                  <button v-if="hasPermission('contract:update')" class="action-btn" title="编辑" @click="handleAction('编辑', item)">
                    <el-icon :size="14"><Edit /></el-icon>
                  </button>
                  <button v-if="hasPermission('contract:delete')" class="action-btn action-btn--danger" title="删除" @click="handleAction('删除', item)">
                    <el-icon :size="14"><Delete /></el-icon>
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 分页 -->

    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增合同' : dialogMode === 'edit' ? '编辑合同' : '合同详情'"
      width="580px"
      destroy-on-close
    >
      <el-form label-width="88px">
        <el-form-item label="合同编号">
          <el-input v-model="contractForm.contractNo" :disabled="dialogMode === 'view'" />
        </el-form-item>
        <el-form-item label="关联企业">
          <el-select filterable remote :remote-method="loadEnterpriseOptions" v-model="contractForm.enterpriseId" style="width: 100%" :disabled="dialogMode === 'view'">
            <el-option
              v-for="item in enterpriseOptions"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="合同类型">
          <el-select v-model="contractForm.contractType" style="width: 100%" :disabled="dialogMode === 'view'">
            <el-option v-for="item in typeOptions.slice(1)" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="签订日期">
          <el-date-picker
            v-model="contractForm.signingDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
            :disabled="dialogMode === 'view'"
          />
        </el-form-item>
        <el-form-item label="到期日期">
          <el-date-picker
            v-model="contractForm.expireDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
            :disabled="dialogMode === 'view'"
          />
        </el-form-item>
        <el-form-item label="合同状态">
          <el-select v-model="contractForm.status" style="width: 100%" :disabled="dialogMode === 'view'">
            <el-option v-for="item in statusOptions.slice(1)" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="合同金额">
          <el-input-number
            v-model="contractForm.amount"
            :min="0"
            :step="10000"
            controls-position="right"
            style="width: 100%"
            :disabled="dialogMode === 'view'"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <div v-if="dialogMode !== 'view'" class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="submitting" @click="submitContract">保存</el-button>
        </div>
      </template>
    </el-dialog>
    <el-alert v-if="summaryError" :title="'全量统计不可用：' + summaryError" type="error" :closable="false" show-icon />
    <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon />
    <div v-loading="loading" style="min-height: 36px; margin-top: 16px">
      <el-pagination v-model:current-page="currentPage" :page-size="pageSize" :total="total"
        :disabled="loading" layout="total, prev, pager, next, jumper" />
    </div>
  </div>
</template>

<style scoped>
.contract {
  display: flex;
  flex-direction: column;
  height: auto;
  gap: 6px;
  min-height: 100%;
  box-sizing: border-box;
}

/* 页面头部 */
.contract-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 9px 12px;
  border-radius: 10px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

.contract-header__left h1 {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--text-primary);
}

.contract-header__left p {
  margin: 2px 0 0;
  font-size: 10px;
  color: var(--text-secondary);
}

.contract-header__actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

/* 按钮 */
.btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 12px;
  border-radius: 9px;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.btn--secondary {
  border: 1px solid var(--border);
  background: var(--bg-secondary);
  color: var(--text-secondary);
}

.btn--secondary:hover {
  border-color: var(--accent);
  color: var(--accent);
  background: var(--accent-soft);
}

.btn--primary {
  border: none;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  box-shadow: 0 3px 10px rgba(59, 130, 246, 0.3);
}

.btn--primary:hover {
  box-shadow: 0 4px 14px rgba(59, 130, 246, 0.4);
}

/* 统计卡片行 */
.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 6px;
  flex-shrink: 0;
}

.stats-row :deep(.stat-card) {
  padding: 11px 12px;
  border-radius: 12px;
}

.stats-row :deep(.stat-card__glow) {
  width: 88px;
  height: 88px;
  top: -30px;
  right: -30px;
  filter: blur(28px);
}

.stats-row :deep(.stat-card__title) {
  font-size: 10px;
}

.stats-row :deep(.stat-card__value-row) {
  margin-top: 6px;
}

.stats-row :deep(.stat-card__value) {
  font-size: 27px;
}

.stats-row :deep(.stat-card__suffix) {
  font-size: 11px;
}

.stats-row :deep(.stat-card__trend) {
  margin-top: 8px;
  padding: 3px 8px;
  font-size: 10px;
  gap: 4px;
}

/* 图表区域 */
.charts-row {
  display: grid;
  grid-template-columns: 1fr 248px;
  gap: 6px;
  flex-shrink: 0;
  min-height: 0;
}

.charts-left {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
  min-height: 0;
}

.chart-flex-1 {
  min-height: 0;
}

.chart-flex-1--trend {
  min-height: 276px;
}

.chart-summary {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 5px 9px;
  border-radius: 999px;
  background: var(--bg-secondary);
  border: 1px solid var(--border);
  flex-shrink: 0;
  margin-left: 8px;
}

.chart-summary__item {
  display: inline-flex;
  align-items: baseline;
  gap: 5px;
  font-size: 10px;
  color: var(--text-secondary);
}

.chart-summary__item strong {
  font-size: 11px;
  color: var(--text-primary);
}

.chart-summary__divider {
  width: 1px;
  height: 14px;
  background: var(--border);
}

.trend-chart {
  height: 186px;
}

.pie-chart {
  height: 186px;
}

.charts-right {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

/* 面板 */
.panel {
  display: flex;
  flex-direction: column;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  overflow: hidden;
  transition: all 0.25s var(--ease-out);
}

.panel:hover {
  border-color: var(--border-hover);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.06);
}

.panel--reminder {
  flex: 1;
  min-height: 0;
}

.panel--quick {
  flex-shrink: 0;
}

.panel__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
  flex-shrink: 0;
}

.panel__header h3 {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-primary);
}

.badge {
  padding: 3px 8px;
  border-radius: 20px;
  font-size: 10px;
  font-weight: 600;
}

.badge--warning {
  background: linear-gradient(135deg, var(--warning) 0%, #ea580c 100%);
  color: #fff;
  box-shadow: 0 2px 6px var(--warning-bg);
}

/* 提醒列表 */
.reminder-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex: 1;
  overflow-y: auto;
  min-height: 0;
  scrollbar-width: thin;
  scrollbar-color: var(--border-hover) transparent;
}

.reminder-list::-webkit-scrollbar {
  width: 4px;
}

.reminder-list::-webkit-scrollbar-track {
  background: transparent;
  border-radius: 2px;
}

.reminder-list::-webkit-scrollbar-thumb {
  background: var(--border-hover);
  border-radius: 2px;
}

.reminder-list::-webkit-scrollbar-thumb:hover {
  background: var(--text-muted);
}

.reminder-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px;
  border-radius: 8px;
  background: var(--bg-secondary);
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
  border: 1px solid transparent;
}

.reminder-item:hover {
  background: var(--accent-soft);
  border-color: var(--accent);
  transform: translateX(2px);
}

.reminder-item__icon {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  background: var(--warning-bg);
  color: var(--warning);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.reminder-item__content {
  flex: 1;
  min-width: 0;
}

.reminder-item__content strong {
  display: block;
  font-size: 11px;
  font-weight: 600;
  color: var(--text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.reminder-item__content span {
  display: block;
  margin-top: 2px;
  font-size: 9px;
  color: var(--text-muted);
}

.reminder-item__right {
  text-align: right;
  flex-shrink: 0;
}

.reminder-item__days {
  display: block;
  font-size: 13px;
  font-weight: 700;
  color: var(--warning);
}

.reminder-item__days.danger {
  color: var(--danger);
}

.reminder-item__date {
  display: block;
  margin-top: 2px;
  font-size: 9px;
  color: var(--text-muted);
}

.reminder-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  flex: 1;
  color: var(--text-muted);
  font-size: 11px;
}

/* 快捷统计 */
.quick-stats {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 6px;
}

.quick-stat {
  display: flex;
  flex-direction: column;
  padding: 8px;
  border-radius: 8px;
  background: var(--bg-secondary);
}

.quick-stat__label {
  font-size: 10px;
  color: var(--text-muted);
}

.quick-stat__value {
  font-size: 14px;
  font-weight: 700;
  margin-top: 3px;
}

/* 表格区域包装器 */
.table-section {
  display: flex;
  flex-direction: column;
  flex: none;
  min-height: auto;
  gap: 6px;
}

/* 筛选栏 */
.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 9px 12px;
  border-radius: 10px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
  position: sticky;
  top: 0;
  z-index: 3;
  backdrop-filter: blur(8px);
}

.search-box {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  max-width: 320px;
  padding: 0 10px;
  height: 34px;
  border-radius: 8px;
  background: var(--bg-secondary);
  color: var(--text-muted);
}

.search-box input {
  flex: 1;
  border: none;
  background: transparent;
  font-size: 12px;
  color: var(--text-primary);
  outline: none;
}

.search-box input::placeholder {
  color: var(--text-muted);
}

.filter-controls {
  display: flex;
  align-items: center;
  gap: 8px;
}

.filter-select {
  width: 112px;
}

/* 表格 */
.table-container {
  flex: none;
  min-height: auto;
  overflow-x: auto;
  overflow-y: visible;
  border-radius: 10px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  scrollbar-width: thin;
  scrollbar-color: var(--border-hover) transparent;
}

/* 表格容器滚动条 - Webkit */
.table-container::-webkit-scrollbar {
  width: 6px;
  height: 6px;
}

.table-container::-webkit-scrollbar-track {
  background: transparent;
  border-radius: 3px;
}

.table-container::-webkit-scrollbar-thumb {
  background: var(--border-hover);
  border-radius: 3px;
  transition: background 0.2s;
}

.table-container::-webkit-scrollbar-thumb:hover {
  background: var(--text-muted);
}

.table-container::-webkit-scrollbar-corner {
  background: transparent;
}

.data-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
}

.data-table th,
.data-table td {
  padding: 10px 12px;
  text-align: left;
  white-space: nowrap;
}

.data-table th {
  font-weight: 600;
  color: var(--text-secondary);
  font-size: 11px;
  background: var(--bg-secondary);
  border-bottom: 1px solid var(--border);
}

.data-table td {
  color: var(--text-primary);
  border-bottom: 1px solid var(--border);
}

.data-table tr:last-child td {
  border-bottom: none;
}

.data-table tr:hover td {
  background: var(--bg-secondary);
}

.contract-no {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 500;
}

.contract-icon {
  width: 24px;
  height: 24px;
  border-radius: 6px;
  background: var(--accent-soft);
  color: var(--accent);
  display: flex;
  align-items: center;
  justify-content: center;
}

.type-tag {
  display: inline-block;
  padding: 3px 8px;
  border-radius: 20px;
  font-size: 10px;
  font-weight: 600;
  background: color-mix(in srgb, var(--tag-color) 15%, transparent);
  color: var(--tag-color);
}

.amount-cell {
  font-weight: 600;
  color: var(--accent);
}

.status-tag {
  display: inline-block;
  padding: 3px 8px;
  border-radius: 20px;
  font-size: 10px;
  font-weight: 600;
}

.status-tag--active {
  background: var(--success-bg);
  color: var(--success);
}

.status-tag--expiring {
  background: var(--warning-bg);
  color: var(--warning);
}

.status-tag--expired {
  background: var(--bg-secondary);
  color: var(--text-muted);
}

.action-buttons {
  display: flex;
  gap: 4px;
}

.action-btn {
  width: 24px;
  height: 24px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--text-secondary);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s var(--ease-out);
}

.action-btn:hover {
  background: var(--accent-soft);
  color: var(--accent);
}

.action-btn--danger:hover {
  background: var(--danger-bg);
  color: var(--danger);
}

/* 分页 */
.pagination-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 10px;
  border-radius: 10px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

@media (max-width: 1400px) {
  .charts-row {
    grid-template-columns: 1fr;
  }

  .charts-left {
    grid-template-columns: 1fr;
  }

  .charts-right {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }

  .chart-flex-1--trend {
    min-height: 288px;
  }
}

@media (max-width: 960px) {
  .stats-row {
    grid-template-columns: repeat(2, 1fr);
  }

  .filter-bar {
    flex-direction: column;
    align-items: stretch;
  }

  .search-box {
    max-width: none;
  }

  .filter-controls {
    width: 100%;
  }

  .filter-select {
    width: 100%;
  }

  .charts-right {
    grid-template-columns: 1fr;
  }

  .chart-flex-1--trend {
    min-height: 260px;
  }

  .trend-chart {
    height: 176px;
  }

  .chart-summary {
    margin-left: 0;
    width: 100%;
    justify-content: center;
  }

  .pagination-bar {
    flex-direction: column;
    align-items: flex-start;
    gap: 8px;
  }
}

.pagination-info {
  font-size: 11px;
  color: var(--text-secondary);
}

.pagination {
  display: flex;
  align-items: center;
  gap: 4px;
}

.pagination-summary {
  padding: 0 6px;
  font-size: 11px;
  color: var(--text-secondary);
}

.pagination-btn {
  min-width: 28px;
  height: 28px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 12px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s var(--ease-out);
}

.pagination-btn:hover:not(:disabled) {
  border-color: var(--accent);
  color: var(--accent);
}

.pagination-btn.is-active {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
}

.pagination-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
</style>
