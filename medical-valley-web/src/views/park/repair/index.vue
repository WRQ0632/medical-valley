<script setup lang="ts">
import { createManagedRepairSubmission } from '@/utils/repairSubmission'
import { ApiError } from '@/api/http'
import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { ref, computed, onMounted, reactive, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { Component } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import VChart from 'vue-echarts'
import {
  Plus,
  Search,
  Download,
  View,
  Edit,
  Delete,
  Clock,
  Check,
  Warning,
} from '@element-plus/icons-vue'

import { useEcharts } from '@/composables/useEcharts'
import { getChartTheme } from '@/utils/chartTheme'
import { usePermission } from '@/composables/usePermission'
import { DetailDialog } from '@/components/common'
import { createRepair, deleteRepair, getRepairList, getRepairStats, updateRepair, type RepairItem, type RepairPayload, type RepairStats } from '@/services/repair'
import { getDictLabel, getDictOptions } from '@/services/dict'
import { exportCsv, fetchAllPages } from '@/utils/exportCsv'

const { isDark } = useEcharts()
// 图表主题色（canvas 无法解析 CSS 变量，需按主题取实色）
const chartTheme = computed(() => getChartTheme(isDark.value))
const { hasPermission } = usePermission()

const searchQuery = ref('')
const statusFilter = ref<string>('all')
const typeFilter = ref<string>('all')
const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const currentRepair = ref<RepairItem | null>(null)
const submitting = ref(false)
const repairForm = reactive<RepairPayload>({
  expectedRevision: 0,
  type: 'water',
  content: '',
  reporter: '',
  phone: '',
  submitTime: '',
  status: 'pending',
  handler: '',
  progress: 0,
})

const statusOptions = [
  { label: '全部状态', value: 'all' },
  ...getDictOptions('repair_status').map(d => ({ label: d.label, value: d.code })),
]

const typeOptions = [
  { label: '全部类型', value: 'all' },
  ...getDictOptions('repair_type').map(d => ({ label: d.label, value: d.code })),
  ...(getDictOptions('repair_type').some(d => d.code === 'other') ? [] : [{ label: '其他', value: 'other' }]),
]

const { summary, loading: summaryLoading, error: summaryError, reload: loadSummary } = useListSummary('repair')
const { records: repairs, total, currentPage, pageSize, loading, error: listError, reload } =
  useServerList<RepairItem>(getRepairList, () => ({ keyword: searchQuery.value, status: statusFilter.value, type: typeFilter.value }), 10)

const stats = computed(() => [
  { label: getDictLabel('repair_status', 'pending'), value: (summary.value.byStatus['pending'] ?? 0), gradient: 'orange' },
  { label: getDictLabel('repair_status', 'processing'), value: (summary.value.byStatus['processing'] ?? 0), gradient: 'blue' },
  { label: getDictLabel('repair_status', 'completed'), value: (summary.value.byStatus['completed'] ?? 0), gradient: 'cyan' },
  { label: getDictLabel('repair_status', 'timeout'), value: (summary.value.byStatus['timeout'] ?? 0), gradient: 'red' },
])

const BRAND_COLORS = {
  blue: '#3b82f6',
  cyan: '#06b6d4',
  purple: '#8b5cf6',
  orange: '#f97316',
  red: '#ef4444',
}

const typeColors = {
  water: { bg: '#dbeafe', color: '#2563eb' },
  ac: { bg: '#dcfce7', color: '#16a34a' },
  fire: { bg: '#fee2e2', color: '#dc2626' },
  access: { bg: '#fef3c7', color: '#d97706' },
  other: { bg: '#f1f5f9', color: '#64748b' },
}

const typeChartColors = ['#2563eb', '#16a34a', '#dc2626', '#d97706', '#64748b']

const filteredRepairs = computed(() => repairs.value)

const paginatedRepairs = computed(() => repairs.value)


// 报修类型分布数据
const typeDistribution = computed(() => {
  const counts = { water: summary.value.byType.water ?? 0, ac: summary.value.byType.ac ?? 0,
    fire: summary.value.byType.fire ?? 0, access: summary.value.byType.access ?? 0 }
  return [
    { name: '水电维修', value: counts.water },
    { name: '空调维护', value: counts.ac },
    { name: '消防设施', value: counts.fire },
    { name: '门禁系统', value: counts.access },
    { name: '其他', value: summary.value.byType.other ?? 0 },
  ]
})

// 报修类型分布饼图配置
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
    emphasis: {
      label: { show: false },
    },
    data: typeDistribution.value.map((item, index) => ({
      ...item,
      itemStyle: { color: typeChartColors[index] },
    })),
  }],
}))

// 工单统计数据（工单无完成时间字段，以平均进度和完成率作为真实指标）
const repairStats = ref<RepairStats>({
  pendingCount: 0,
  processingCount: 0,
  completedCount: 0,
  timeoutCount: 0,
  avgProgress: 0,
  completionRate: 0,
})

// 各状态工单数量柱状图配置
const statusStatsOption = computed(() => ({
  backgroundColor: 'transparent',
  tooltip: {
    trigger: 'axis',
    backgroundColor: chartTheme.value.tooltipBg,
    borderColor: chartTheme.value.tooltipBorder,
    textStyle: { color: chartTheme.value.tooltipText },
    formatter: '{b}: {c} 单'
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
  series: [
    {
      type: 'bar',
      data: [
        { value: repairStats.value.pendingCount, itemStyle: { color: BRAND_COLORS.orange, borderRadius: [4, 4, 0, 0] } },
        { value: repairStats.value.processingCount, itemStyle: { color: BRAND_COLORS.blue, borderRadius: [4, 4, 0, 0] } },
        { value: repairStats.value.completedCount, itemStyle: { color: BRAND_COLORS.cyan, borderRadius: [4, 4, 0, 0] } },
        { value: repairStats.value.timeoutCount, itemStyle: { color: BRAND_COLORS.red, borderRadius: [4, 4, 0, 0] } },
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
    },
  ],
}))

const getTypeLabel = (type: RepairItem['type']) => {
  return getDictLabel('repair_type', type)
}

const getStatusInfo = (status: RepairItem['status']) => {
  const colorMap: Record<string, string> = {
    pending: '#f97316',
    processing: '#3b82f6',
    completed: '#22c55e',
    timeout: '#ef4444',
  }
  const iconMap: Record<string, Component> = {
    pending: Clock,
    processing: Clock,
    completed: Check,
    timeout: Warning,
  }
  return {
    label: getDictLabel('repair_status', status),
    color: colorMap[status] ?? '#94a3b8',
    icon: iconMap[status] ?? Clock,
  }
}

const loadRepairs = async () => { await Promise.all([reload(), loadSummary()]) }

/** 导出当前筛选条件下的全部工单记录为 CSV */
const exporting = ref(false)
const handleExport = async () => {
  if (exporting.value) {
    return
  }
  exporting.value = true
  try {
    const all = await fetchAllPages(getRepairList, {
      keyword: searchQuery.value,
      status: statusFilter.value,
      type: typeFilter.value,
    })
    exportCsv(
      `报修工单_${new Date().toISOString().slice(0, 10)}.csv`,
      ['工单编号', '类型', '报修内容', '报修人', '联系电话', '提交时间', '状态', '处理人', '进度（%）'],
      all.map((item) => [
        item.repairNo, getTypeLabel(item.type), item.content, item.reporter, item.phone,
        item.submitTime, getStatusInfo(item.status).label, item.handler ?? '', item.progress ?? 0,
      ]),
    )
    ElMessage({ message: `已导出 ${all.length} 条工单记录`, type: 'success', plain: true })
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '导出失败', type: 'error', plain: true })
  } finally {
    exporting.value = false
  }
}

const loadRepairStats = async () => {
  try {
    repairStats.value = await getRepairStats()
  } catch (error) {
    console.error(error)
  }
}

/** 本地时区的当前时间，格式 YYYY-MM-DD HH:mm（toISOString 是 UTC，会偏 8 小时） */
const localNowMinute = () => {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ${pad(now.getHours())}:${pad(now.getMinutes())}`
}

const resetRepairForm = () => {
  repairForm.expectedRevision = 0
  currentRepair.value = null
  repairForm.type = 'water'
  repairForm.content = ''
  repairForm.reporter = ''
  repairForm.phone = ''
  repairForm.submitTime = localNowMinute()
  repairForm.status = 'pending'
  repairForm.handler = ''
  repairForm.progress = 0
}

const openRepairDialog = (mode: 'create' | 'edit', row?: RepairItem) => {
  dialogMode.value = mode
  if (!row) {
    resetRepairForm()
  } else {
    currentRepair.value = row
    repairForm.expectedRevision = row.revision
    repairForm.type = row.type
    repairForm.content = row.content
    repairForm.reporter = row.reporter
    repairForm.phone = row.phone
    repairForm.submitTime = row.submitTime
    repairForm.status = row.status
    repairForm.handler = row.handler ?? ''
    repairForm.progress = row.status === 'completed' ? 100 : row.progress ?? 0
  }
  dialogVisible.value = true
}

const editableStatusOptions = computed(() => {
  if (dialogMode.value === 'create') return statusOptions.filter(option => option.value === 'pending')
  const allowed: Record<string, string[]> = {
    pending: ['pending', 'processing', 'completed'], processing: ['processing', 'completed'],
    timeout: ['timeout', 'processing', 'completed'], completed: ['completed'],
  }
  return statusOptions.filter(option => (allowed[currentRepair.value?.status ?? 'pending'] ?? []).includes(option.value))
})
watch(() => repairForm.status, status => {
  if (status === 'completed') repairForm.progress = 100
  else if (status === 'pending') repairForm.progress = 0
  else if (status === 'processing' && (repairForm.progress ?? 0) >= 100) repairForm.progress = 99
}, { flush: 'sync' })

const managedSubmission = createManagedRepairSubmission()
const submitRepair = async () => {
  if (submitting.value) return
  if (!repairForm.content.trim() || !repairForm.reporter.trim()) {
    ElMessage({ message: '报修内容和报修人不能为空', type: 'warning', plain: true })
    return
  }
  if (!/^1\d{10}$/.test(repairForm.phone.trim())) {
    ElMessage({ message: '联系电话格式不正确', type: 'warning', plain: true })
    return
  }

  submitting.value = true
  try {
    if (dialogMode.value === 'create') {
      await createRepair(managedSubmission.prepare({ ...repairForm }))
      managedSubmission.reset()
      ElMessage({ message: '报修创建成功', type: 'success', plain: true })
    } else if (currentRepair.value) {
      await updateRepair(currentRepair.value.id, { ...repairForm })
      ElMessage({ message: '报修更新成功', type: 'success', plain: true })
    }
    dialogVisible.value = false
    await loadRepairs()
    void loadRepairStats()
  } catch (error) {
    if (error instanceof ApiError && error.status === 409) await loadRepairs()
    ElMessage({ message: error instanceof Error ? error.message : '报修保存失败', type: 'error', plain: true })
  } finally {
    submitting.value = false
  }
}

/** 工单详情对话框 */
const detailVisible = ref(false)
const detailFields = ref<{ label: string; value: string | number | undefined }[]>([])
const openDetail = (row: RepairItem) => {
  detailFields.value = [
    { label: '工单编号', value: row.repairNo },
    { label: '类型', value: getTypeLabel(row.type) },
    { label: '报修内容', value: row.content },
    { label: '报修人', value: row.reporter },
    { label: '联系电话', value: row.phone },
    { label: '提交时间', value: row.submitTime },
    { label: '状态', value: getStatusInfo(row.status).label },
    { label: '处理人', value: row.handler },
    { label: '进度', value: `${row.progress ?? 0}%` },
  ]
  detailVisible.value = true
}

const handleAction = async (action: string, row?: RepairItem) => {
  if (action === '新增报修') {
    openRepairDialog('create')
    return
  }
  if (!row) return
  if (action === '查看详情') {
    openDetail(row)
    return
  }
  if (action === '编辑') {
    openRepairDialog('edit', row)
    return
  }
  if (action === '删除') {
    try {
      await ElMessageBox.confirm(`确认删除报修“${row.repairNo}”吗？`, '删除确认', {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
      })
      await deleteRepair(row.id)
      ElMessage({ message: '报修删除成功', type: 'success', plain: true })
      await loadRepairs()
      void loadRepairStats()
    } catch (error) {
      if (error === 'cancel') return
      ElMessage({ message: error instanceof Error ? error.message : '报修删除失败', type: 'error', plain: true })
    }
  }
}

// 顶栏「新建」快捷入口带 create=1 跳转进来时，有权限则直接打开新建对话框
const route = useRoute()
const router = useRouter()
const maybeOpenCreate = () => {
  if (route.query.create !== '1') {
    return
  }
  void router.replace({ query: {} })
  if (hasPermission('repair:create')) {
    openRepairDialog('create')
  }
}
watch(() => route.query.create, maybeOpenCreate)

onMounted(() => {
  resetRepairForm()
  void loadRepairs()
  void loadRepairStats()
  maybeOpenCreate()
})


</script>

<template>
  <div class="repair">
    <!-- 页面头部 -->
    <header class="repair-header">
      <div class="repair-header__left">
        <h1>报修管理</h1>
        <p>管理园区设施报修信息，实时跟踪处理进度。</p>
      </div>
      <div class="repair-header__actions">
        <button class="btn btn--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出数据' }}
        </button>
        <button v-if="hasPermission('repair:create')" class="btn btn--primary" @click="handleAction('新增报修')">
          <el-icon :size="14"><Plus /></el-icon>
          新增报修
        </button>
      </div>
    </header>

    <!-- 统计卡片 - 左侧竖条样式 -->
    <p style="color: var(--text-secondary); font-size: 12px">以下统计为全部记录，不随列表筛选或翻页变化</p>
    <section v-if="!summaryLoading && !summaryError" class="stats-row">
      <div
        v-for="(stat, idx) in stats"
        :key="stat.label"
        class="stat-card"
        :style="{ '--stat-color': BRAND_COLORS[stat.gradient as keyof typeof BRAND_COLORS] }"
      >
        <div class="stat-card__bar"></div>
        <div class="stat-card__icon">
          <el-icon :size="18">
            <Warning v-if="idx === 0" />
            <Clock v-else-if="idx === 1" />
            <Check v-else-if="idx === 2" />
            <Warning v-else />
          </el-icon>
        </div>
        <div class="stat-card__content">
          <div class="stat-card__value">{{ stat.value }}</div>
          <div class="stat-card__label">{{ stat.label }}</div>
        </div>
      </div>
    </section>

    <!-- 主体区域：左侧图表 + 右侧报修列表 -->
    <section class="main-content">
      <!-- 左侧图表区域 -->
      <aside class="charts-panel">
        <!-- 报修类型分布饼图 -->
        <div class="chart-card">
          <div class="chart-card__header">
            <h3>报修类型分布</h3>
          </div>
          <div class="chart-card__body">
            <v-chart class="pie-chart" :option="pieOption" autoresize />
          </div>
        </div>

        <!-- 工单处理统计 -->
        <div class="chart-card">
          <div class="chart-card__header">
            <h3>工单处理统计</h3>
          </div>
          <div class="chart-card__body">
            <div class="efficiency-stats">
              <div class="efficiency-item">
                <div class="efficiency-item__icon" style="background: rgba(59, 130, 246, 0.15); color: #3b82f6;">
                  <el-icon :size="16"><Clock /></el-icon>
                </div>
                <div class="efficiency-item__info">
                  <span class="efficiency-item__value">{{ repairStats.avgProgress }}<small>%</small></span>
                  <span class="efficiency-item__label">处理中平均进度</span>
                </div>
              </div>
              <div class="efficiency-item">
                <div class="efficiency-item__icon" style="background: rgba(6, 182, 212, 0.15); color: #06b6d4;">
                  <el-icon :size="16"><Check /></el-icon>
                </div>
                <div class="efficiency-item__info">
                  <span class="efficiency-item__value">{{ repairStats.completionRate }}<small>%</small></span>
                  <span class="efficiency-item__label">工单完成率</span>
                </div>
              </div>
            </div>
            <v-chart class="bar-chart" :option="statusStatsOption" autoresize />
          </div>
        </div>
      </aside>

      <!-- 右侧报修列表 -->
      <div class="repair-panel">
        <!-- 筛选栏 -->
        <div class="filter-bar">
          <div class="search-box">
            <el-icon :size="16"><Search /></el-icon>
            <input
              v-model="searchQuery"
              type="text"
              placeholder="搜索报修编号、内容、报修人..."
            />
          </div>
          <div class="filter-controls">
            <el-select v-model="typeFilter" class="type-select">
              <el-option v-for="opt in typeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
            <el-select v-model="statusFilter" class="status-select">
              <el-option v-for="opt in statusOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </div>
        </div>

        <!-- 报修卡片列表 -->
        <div class="repair-list">
          <div
            v-for="item in paginatedRepairs"
            :key="item.id"
            class="repair-card"
            :class="{ 'repair-card--timeout': item.status === 'timeout' }"
          >
            <div class="repair-card__header">
              <div class="repair-card__type" :style="{ background: typeColors[item.type].bg, color: typeColors[item.type].color }">
                {{ getTypeLabel(item.type) }}
              </div>
              <div class="repair-card__status" :style="{ color: getStatusInfo(item.status).color }">
                <el-icon :size="14"><component :is="getStatusInfo(item.status).icon" /></el-icon>
                {{ getStatusInfo(item.status).label }}
              </div>
            </div>

            <div class="repair-card__body">
              <div class="repair-card__no">
                <span class="repair-no">{{ item.repairNo }}</span>
              </div>
              <p class="repair-card__content">{{ item.content }}</p>

              <div class="repair-card__info">
                <span><el-icon :size="12"><Clock /></el-icon> {{ item.submitTime }}</span>
                <span><el-icon :size="12"><View /></el-icon> {{ item.reporter }} · {{ item.phone }}</span>
              </div>

              <!-- 进度条 -->
              <div v-if="item.status === 'processing'" class="repair-card__progress">
                <div class="progress-header">
                  <span>处理进度</span>
                  <span>{{ item.progress }}%</span>
                </div>
                <div class="progress-bar">
                  <div class="progress-fill" :style="{ width: item.progress + '%' }"></div>
                </div>
                <div class="progress-handler">处理人：{{ item.handler }}</div>
              </div>

              <div v-if="item.status === 'completed'" class="repair-card__complete">
                <el-icon :size="14"><Check /></el-icon>
                已完成 · 处理人：{{ item.handler }}
              </div>
            </div>

            <div class="repair-card__actions">
              <button class="action-btn" title="查看详情" @click="handleAction('查看详情', item)">
                <el-icon :size="14"><View /></el-icon>
              </button>
              <button v-if="hasPermission('repair:update') || hasPermission('repair:process')" class="action-btn" title="编辑" @click="handleAction('编辑', item)">
                <el-icon :size="14"><Edit /></el-icon>
              </button>
              <button v-if="hasPermission('repair:delete')" class="action-btn action-btn--danger" title="删除" @click="handleAction('删除', item)">
                <el-icon :size="14"><Delete /></el-icon>
              </button>
            </div>
          </div>

          <div v-if="filteredRepairs.length === 0" class="empty-state">
            <el-icon :size="48"><Warning /></el-icon>
            <p>暂无报修信息</p>
          </div>
        </div>

      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增报修' : '编辑报修'"
      width="560px"
      destroy-on-close
    >
      <el-form label-width="88px">
        <el-form-item label="报修类型">
          <el-select v-model="repairForm.type" style="width: 100%">
            <el-option v-for="item in typeOptions.slice(1)" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="报修内容">
          <el-input v-model="repairForm.content" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="报修人">
          <el-input v-model="repairForm.reporter" />
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="repairForm.phone" />
        </el-form-item>
        <el-form-item label="提交时间">
          <el-input :disabled="dialogMode === 'edit'" v-model="repairForm.submitTime" placeholder="YYYY-MM-DD HH:mm" />
        </el-form-item>
        <el-form-item label="处理状态">
          <el-select v-model="repairForm.status" style="width: 100%">
            <el-option v-for="item in editableStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="处理人">
          <el-input v-model="repairForm.handler" />
        </el-form-item>
        <el-form-item label="处理进度">
          <el-input-number v-model="repairForm.progress" :disabled="repairForm.status === 'pending' || repairForm.status === 'completed'" :min="0" :max="repairForm.status === 'processing' ? 99 : 100" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitRepair">保存</el-button>
      </template>
    </el-dialog>
    <DetailDialog v-model="detailVisible" title="工单详情" :fields="detailFields" />
    <el-alert v-if="summaryError" :title="'全量统计不可用：' + summaryError" type="error" :closable="false" show-icon />
    <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon />
    <div v-loading="loading" style="min-height: 36px; margin-top: 16px">
      <el-pagination v-model:current-page="currentPage" :page-size="pageSize" :total="total"
        :disabled="loading" layout="total, prev, pager, next, jumper" />
    </div>
  </div>
</template>

<style scoped>
.repair {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 8px;
  min-height: 0;
  box-sizing: border-box;
}

/* 页面头部 */
.repair-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 10px 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

.repair-header__left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.repair-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.repair-header__actions {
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

/* 统计卡片 - 左侧竖条样式 */
.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  flex-shrink: 0;
}

.stat-card {
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  display: flex;
  align-items: center;
  gap: 10px;
  position: relative;
  overflow: hidden;
}

.stat-card__bar {
  position: absolute;
  top: 0;
  left: 0;
  width: 4px;
  height: 100%;
  background: var(--stat-color);
  border-radius: 12px 0 0 12px;
}

.stat-card__icon {
  width: 36px;
  height: 36px;
  border-radius: 8px;
  background: color-mix(in srgb, var(--stat-color) 15%, transparent);
  color: var(--stat-color);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-left: 4px;
}

.stat-card__content {
  display: flex;
  flex-direction: column;
}

.stat-card__value {
  font-size: 22px;
  font-weight: 700;
  color: var(--text-primary);
}

.stat-card__label {
  font-size: 11px;
  color: var(--text-secondary);
  margin-top: 2px;
}

/* 主体区域 */
.main-content {
  flex: 1;
  min-height: 0;
  display: flex;
  gap: 8px;
}

/* 左侧图表面板 */
.charts-panel {
  width: 280px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.chart-card {
  background: var(--bg-card);
  border: 1px solid var(--border);
  border-radius: 12px;
  display: flex;
  flex-direction: column;
}

.chart-card__header {
  padding: 12px 14px 8px;
  border-bottom: 1px solid var(--border);
}

.chart-card__header h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.chart-card__body {
  padding: 12px;
  flex: 1;
  min-height: 0;
}

.pie-chart {
  height: 160px;
}

.bar-chart {
  height: 100px;
}

/* 时效统计 */
.efficiency-stats {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.efficiency-item {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  background: var(--bg-secondary);
  border-radius: 8px;
}

.efficiency-item__icon {
  width: 28px;
  height: 28px;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.efficiency-item__info {
  display: flex;
  flex-direction: column;
}

.efficiency-item__value {
  font-size: 14px;
  font-weight: 700;
  color: var(--text-primary);
  line-height: 1.2;
}

.efficiency-item__value small {
  font-size: 10px;
  font-weight: 400;
  color: var(--text-secondary);
  margin-left: 2px;
}

.efficiency-item__label {
  font-size: 10px;
  color: var(--text-muted);
  margin-top: 2px;
}

/* 右侧报修面板 */
.repair-panel {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

/* 筛选栏 */
.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

.search-box {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  max-width: 280px;
  padding: 0 12px;
  height: 34px;
  border-radius: 8px;
  background: var(--bg-secondary);
  color: var(--text-muted);
}

.search-box input {
  flex: 1;
  border: none;
  background: transparent;
  font-size: 13px;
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

.type-select,
.status-select {
  width: 110px;
}

/* 报修卡片列表 */
.repair-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px;
  padding-right: 4px;
}

.repair-card {
  display: flex;
  flex-direction: column;
  padding: 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  transition: all 0.2s var(--ease-out);
  position: relative;
}

.repair-card:hover {
  border-color: var(--accent);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.repair-card--timeout {
  border-color: var(--danger);
  background: color-mix(in srgb, var(--danger) 3%, var(--bg-card));
}

.repair-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.repair-card__type {
  padding: 3px 10px;
  border-radius: 20px;
  font-size: 11px;
  font-weight: 600;
}

.repair-card__status {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  font-weight: 600;
}

.repair-card__no {
  margin-bottom: 6px;
}

.repair-no {
  font-family: monospace;
  font-size: 12px;
  padding: 2px 8px;
  background: var(--bg-secondary);
  border-radius: 4px;
  color: var(--text-secondary);
}

.repair-card__content {
  margin: 0 0 10px;
  font-size: 13px;
  color: var(--text-primary);
  line-height: 1.5;
}

.repair-card__info {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 11px;
  color: var(--text-muted);
}

.repair-card__info span {
  display: flex;
  align-items: center;
  gap: 4px;
}

/* 进度条 */
.repair-card__progress {
  margin-top: 12px;
  padding: 10px;
  background: var(--bg-secondary);
  border-radius: 8px;
}

.progress-header {
  display: flex;
  justify-content: space-between;
  font-size: 11px;
  color: var(--text-secondary);
  margin-bottom: 6px;
}

.progress-bar {
  height: 6px;
  background: var(--border);
  border-radius: 3px;
  overflow: hidden;
}

.progress-fill {
  height: 100%;
  background: var(--accent);
  border-radius: 3px;
  transition: width 0.3s ease;
}

.progress-handler {
  margin-top: 6px;
  font-size: 11px;
  color: var(--text-muted);
}

.repair-card__complete {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 12px;
  padding: 8px 12px;
  background: var(--success-bg);
  color: var(--success);
  border-radius: 8px;
  font-size: 12px;
  font-weight: 500;
}

.repair-card__actions {
  position: absolute;
  top: 14px;
  right: 14px;
  display: flex;
  gap: 4px;
  opacity: 0;
  transition: opacity 0.2s ease;
}

.repair-card:hover .repair-card__actions {
  opacity: 1;
}

.action-btn {
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 6px;
  background: var(--bg-secondary);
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

/* 空状态 */
.empty-state {
  grid-column: 1 / -1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: var(--text-muted);
  padding: 40px;
}

.empty-state p {
  margin: 0;
  font-size: 14px;
}

/* 分页 */
.pagination-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

.pagination-info {
  font-size: 12px;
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
  min-width: 32px;
  height: 32px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 13px;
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
