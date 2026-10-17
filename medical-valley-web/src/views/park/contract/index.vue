<script setup lang="ts">
import {
  ElAlert, ElButton, ElDatePicker, ElDialog, ElForm, ElFormItem, ElIcon,
  ElInput, ElInputNumber, ElOption, ElPagination, ElSelect,
} from 'element-plus'

import { computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import VChart from 'vue-echarts'
import {
  Document,
  Plus,
  Download,
  Edit,
  Delete,
  View,
  Warning,
  Clock,
} from '@element-plus/icons-vue'

import { StatCard, ChartCard, ParkSearchInput } from '@/components/common'
import { useEcharts } from '@/composables/useEcharts'
import { registerContractCharts } from '@/composables/echarts/registerContractCharts'
import { getChartTheme } from '@/utils/chartTheme'
import { useContractManagement } from '@/composables/useContractManagement'
import { usePermission } from '@/composables/usePermission'

const { isDark } = useEcharts()
registerContractCharts()
// 图表主题色（canvas 无法解析 CSS 变量，需按主题取实色）
const chartTheme = computed(() => getChartTheme(isDark.value))
const { hasPermission } = usePermission()

type GradientType = 'blue' | 'cyan' | 'purple' | 'orange'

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

const {
  searchQuery, statusFilter, typeFilter, enterpriseOptions, dialogVisible, dialogMode,
  submitting, exporting, contractForm, statusOptions, typeOptions,
  summary, summaryLoading, summaryError, contracts, total, currentPage, pageSize,
  loading, listError, expiringWithin3Days, monthlyTrend, getStatusLabel, getTypeLabel,
  loadContracts, loadEnterpriseOptions, resetContractForm, openContractDialog,
  submitContract, handleAction, handleExport,
} = useContractManagement()

const totalAmount = computed(() => summary.value.amount)
const stats = computed(() => [
  { title: '有效合同', value: (summary.value.byStatus['active'] ?? 0), suffix: '份', trend: 0, trendLabel: '', gradient: 'blue' as GradientType },
  { title: '即将到期', value: (summary.value.byStatus['expiring'] ?? 0), suffix: '份', trend: 0, trendLabel: '', gradient: 'orange' as GradientType },
  { title: '已到期', value: (summary.value.byStatus['expired'] ?? 0), suffix: '份', trend: 0, trendLabel: '', gradient: 'purple' as GradientType },
  { title: '合同总额', value: totalAmount.value, suffix: '元', trend: 0, trendLabel: '', gradient: 'cyan' as GradientType },
])

const monthlyTrendData = computed(() => monthlyTrend.value.amounts.map(amount => Math.round(amount / 10000)))
const monthlyTrendPeak = computed(() => (monthlyTrendData.value.length ? Math.max(...monthlyTrendData.value) : 0))
const monthlyTrendAverage = computed(() => {
  if (monthlyTrendData.value.length === 0) return 0
  const total = monthlyTrendData.value.reduce((sum, value) => sum + value, 0)
  return Math.round(total / monthlyTrendData.value.length)
})
const paginatedContracts = computed(() => contracts.value)

const formatAmount = (amount: number) => {
  return new Intl.NumberFormat('zh-CN', {
    style: 'currency',
    currency: 'CNY',
    minimumFractionDigits: 0,
  }).format(amount)
}

/** 快捷统计：本月签订金额、全部合同、平均金额、租赁占比 */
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
        <h1>企业合同</h1>
        <p>登记合同，查看到期时间</p>
      </div>
      <div class="contract-header__actions">
        <button class="btn park-button--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出列表' }}
        </button>
        <button v-if="hasPermission('contract:create')" class="btn park-button--primary" @click="handleAction('添加合同')">
          <el-icon :size="14"><Plus /></el-icon>
          添加合同
        </button>
      </div>
    </header>

    <!-- 统计卡片 -->
    <p style="color: var(--text-secondary); font-size: 12px">统计包含全部记录，不受筛选影响</p>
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
        <ChartCard v-if="!summaryLoading && !summaryError" title="金额变化" subtitle="近12个月合同金额变化" class="chart-flex-1 chart-flex-1--trend">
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
        <ChartCard v-if="!summaryLoading && !summaryError" title="类型分布" subtitle="各类型合同占比" class="chart-flex-1">
          <v-chart :option="contractTypePieOption" autoresize class="pie-chart" />
        </ChartCard>
      </div>

      <!-- 右侧到期提醒 -->
      <div class="charts-right">
        <div class="panel panel--reminder">
          <div class="panel__header">
            <h3><el-icon :size="16"><Warning /></el-icon> 到期提醒</h3>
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
        <ParkSearchInput
          v-model="searchQuery"
          class="search-box"
          placeholder="搜索合同编号、企业名称..."
        />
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
              <th>所属企业</th>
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
      :title="dialogMode === 'create' ? '添加合同' : dialogMode === 'edit' ? '编辑合同' : '合同详情'"
      width="580px"
      destroy-on-close
     align-center append-to-body>
      <el-form label-position="top" class="dialog-form-grid">
        <el-form-item label="合同编号" label-position="top">
          <el-input v-model="contractForm.contractNo" :disabled="dialogMode === 'view'" />
        </el-form-item>
        <el-form-item label="所属企业" label-position="top">
          <el-select filterable remote :remote-method="loadEnterpriseOptions" v-model="contractForm.enterpriseId" style="width: 100%" :disabled="dialogMode === 'view'">
            <el-option
              v-for="item in enterpriseOptions"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="合同类型" label-position="top">
          <el-select v-model="contractForm.contractType" style="width: 100%" :disabled="dialogMode === 'view'">
            <el-option v-for="item in typeOptions.slice(1)" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="签订日期" label-position="top">
          <el-date-picker
            v-model="contractForm.signingDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
            :disabled="dialogMode === 'view'"
          />
        </el-form-item>
        <el-form-item label="到期日期" label-position="top">
          <el-date-picker
            v-model="contractForm.expireDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
            :disabled="dialogMode === 'view'"
          />
        </el-form-item>
        <el-form-item label="合同状态" label-position="top">
          <el-select v-model="contractForm.status" style="width: 100%" :disabled="dialogMode === 'view'">
            <el-option v-for="item in statusOptions.slice(1)" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="合同金额（元）" label-position="top">
          <el-input-number :controls="false"
            v-model="contractForm.amount"
            :min="0"
            :step="10000"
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
    <el-alert v-if="summaryError" :title="'暂时无法获取统计：' + summaryError" type="error" :closable="false" show-icon />
    <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon />
    <div v-loading="loading" style="min-height: 36px; margin-top: 16px">
      <el-pagination v-model:current-page="currentPage" :page-size="pageSize" :total="total"
        :disabled="loading" layout="total, prev, pager, next, jumper" />
    </div>
  </div>
</template>

<style scoped src="./index.css"></style>
