<script setup lang="ts">
import {
  ElAlert,
  ElButton,
  ElDialog,
  ElMessage,
  ElMessageBox,
  ElForm,
  ElFormItem,
  ElIcon,
  ElInput,
  ElInputNumber,
  ElOption,
  ElPagination,
  ElSelect,
} from 'element-plus'

import RepairHistoryDialog from '@/components/common/RepairHistoryDialog.vue'
import { formatRepairMinutes, createHistoryLoader } from '@/utils/repairHistory'
import { createManagedRepairSubmission } from '@/utils/repairSubmission'
import { ApiError } from '@/api/http'
import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { ref, computed, onMounted, onBeforeUnmount, reactive, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { Component } from 'vue'
import VChart from 'vue-echarts'
import {
  Plus,
  Download,
  View,
  Edit,
  Delete,
  Clock,
  Check,
  Warning,
} from '@element-plus/icons-vue'

import { REPAIR_BRAND_COLORS as BRAND_COLORS, useRepairChartOptions } from '@/composables/useRepairChartOptions'
import { usePermission } from '@/composables/usePermission'
import { ParkSearchInput } from '@/components/common'
import { createRepair, deleteRepair, getRepairList, getRepairStats, updateRepair, type RepairItem, type RepairPayload, type RepairStats } from '@/services/repair'
import { getDictLabel, getDictOptions } from '@/services/dict'
import { exportCsv } from '@/utils/exportCsv'
import { confirmAndFetchAllPages } from '@/utils/exportConfirmation'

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

const statusOptions = computed(() => [
  { label: '全部状态', value: 'all' },
  ...getDictOptions('repair_status').map(d => ({ label: d.label, value: d.code })),
])

const typeOptions = computed(() => [
  { label: '全部类型', value: 'all' },
  ...getDictOptions('repair_type').map(d => ({ label: d.label, value: d.code })),
  ...(getDictOptions('repair_type').some(d => d.code === 'other') ? [] : [{ label: '其他', value: 'other' }]),
])

const { summary, loading: summaryLoading, error: summaryError, reload: loadSummary } = useListSummary('repair')
const { records: repairs, total, currentPage, pageSize, loading, error: listError, reload } =
  useServerList<RepairItem>(getRepairList, () => ({ keyword: searchQuery.value, status: statusFilter.value, type: typeFilter.value }), 10)

const stats = computed(() => [
  { label: getDictLabel('repair_status', 'pending'), value: (summary.value.byStatus['pending'] ?? 0), gradient: 'orange' },
  { label: getDictLabel('repair_status', 'processing'), value: (summary.value.byStatus['processing'] ?? 0), gradient: 'blue' },
  { label: getDictLabel('repair_status', 'completed'), value: (summary.value.byStatus['completed'] ?? 0), gradient: 'cyan' },
  { label: getDictLabel('repair_status', 'timeout'), value: (summary.value.byStatus['timeout'] ?? 0), gradient: 'red' },
])

const typeColors = {
  water: { bg: '#dbeafe', color: '#2563eb' },
  ac: { bg: '#dcfce7', color: '#16a34a' },
  fire: { bg: '#fee2e2', color: '#dc2626' },
  access: { bg: '#fef3c7', color: '#d97706' },
  other: { bg: '#f1f5f9', color: '#64748b' },
}

const filteredRepairs = computed(() => repairs.value)

const paginatedRepairs = computed(() => repairs.value)


// 时效来自服务端接收、首次处理及完成时间；只统计有效样本。
const repairStats = ref<RepairStats>({
  pendingCount: 0,
  processingCount: 0,
  completedCount: 0,
  timeoutCount: 0,
  avgProgress: 0,
  completionRate: 0,
})
const { pieOption, statusStatsOption } = useRepairChartOptions(summary, repairStats)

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

const loadRepairs = async () => { await Promise.all([reload(), loadSummary(), loadRepairStats()]) }

/** 导出当前筛选条件下的全部工单记录为 CSV */
const exporting = ref(false)
const handleExport = async () => {
  if (exporting.value) {
    return
  }
  exporting.value = true
  try {
    const filters = {
      keyword: searchQuery.value,
      status: statusFilter.value,
      type: typeFilter.value,
    }
    const all = await confirmAndFetchAllPages(getRepairList, filters, {
      resource: '报修工单',
      scope: '当前工单列表筛选结果（关键词、状态、类型）',
      sensitiveFields: '报修内容、报修人姓名、联系电话和处理记录',
    })
    if (all === null) return
    exportCsv(
      `报修工单_${new Date().toISOString().slice(0, 10)}.csv`,
      ['报修编号', '类型', '报修内容', '报修人', '联系电话', '提交时间', '状态', '处理人', '进度（%）'],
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

const timingError = ref(false)
const timingLoading = ref(false)
const statsLoader = createHistoryLoader<RepairStats>(() => localStorage.getItem('park-token'))
const loadRepairStats = async () => {
  timingLoading.value = true
  timingError.value = false
  await statsLoader.load(getRepairStats,
    value => { repairStats.value = value },
    () => { timingError.value = true },
    () => { timingLoading.value = false })
}
onBeforeUnmount(() => statsLoader.cancel())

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
  if (dialogMode.value === 'create') return statusOptions.value.filter(option => option.value === 'pending')
  const allowed: Record<string, string[]> = {
    pending: ['pending', 'processing', 'completed'], processing: ['processing', 'completed'],
    timeout: ['timeout', 'processing', 'completed'], completed: ['completed'],
  }
  return statusOptions.value.filter(option => (allowed[currentRepair.value?.status ?? 'pending'] ?? []).includes(option.value))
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
      ElMessage({ message: '报修已添加', type: 'success', plain: true })
    } else if (currentRepair.value) {
      await updateRepair(currentRepair.value.id, { ...repairForm })
      ElMessage({ message: '报修已保存', type: 'success', plain: true })
    }
    dialogVisible.value = false
    await loadRepairs()
  } catch (error) {
    if (error instanceof ApiError && error.status === 409) await loadRepairs()
    ElMessage({ message: error instanceof Error ? error.message : '报修保存失败', type: 'error', plain: true })
  } finally {
    submitting.value = false
  }
}

/** 报修详情对话框 */
const detailVisible = ref(false)
const detailRepairId = ref<number | null>(null)
const openDetail = (row: RepairItem) => {
  detailRepairId.value = row.id
  detailVisible.value = true
}

const handleAction = async (action: string, row?: RepairItem) => {
  if (action === '添加报修') {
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
      ElMessage({ message: '报修已删除', type: 'success', plain: true })
      await loadRepairs()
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
  maybeOpenCreate()
})


</script>

<template>
  <div class="repair">
    <!-- 页面头部 -->
    <header class="repair-header">
      <div class="repair-header__left">
        <h1>报修处理</h1>
        <p>查看报修，更新处理进度</p>
      </div>
      <div class="repair-header__actions">
        <button class="btn park-button--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出列表' }}
        </button>
        <button v-if="hasPermission('repair:create')" class="btn park-button--primary" @click="handleAction('添加报修')">
          <el-icon :size="14"><Plus /></el-icon>
          添加报修
        </button>
      </div>
    </header>

    <!-- 统计卡片 - 左侧竖条样式 -->
    <p style="color: var(--text-secondary); font-size: 12px">统计包含全部记录，不受筛选影响</p>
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
        <!-- 类型分布饼图 -->
        <div class="chart-card">
          <div class="chart-card__header">
            <h3>类型分布</h3>
          </div>
          <div class="chart-card__body">
            <v-chart class="pie-chart" :option="pieOption" autoresize />
          </div>
        </div>

        <!-- 处理统计 -->
        <div class="chart-card">
          <div class="chart-card__header">
            <h3>处理统计</h3>
          </div>
          <div class="chart-card__body">
            <div class="efficiency-stats">
              <div class="efficiency-item">
                <div class="efficiency-item__icon" style="background: rgba(59, 130, 246, 0.15); color: #3b82f6;">
                  <el-icon :size="16"><Clock /></el-icon>
                </div>
                <div class="efficiency-item__info">
                  <span class="efficiency-item__value">{{ repairStats.avgProgress }}<small>%</small></span>
                  <span class="efficiency-item__label" title="处理中报修的平均进度">平均进度</span>
                </div>
              </div>
              <div class="efficiency-item">
                <div class="efficiency-item__icon" style="background: rgba(6, 182, 212, 0.15); color: #06b6d4;">
                  <el-icon :size="16"><Check /></el-icon>
                </div>
                <div class="efficiency-item__info">
                  <span class="efficiency-item__value">{{ repairStats.completionRate }}<small>%</small></span>
                  <span class="efficiency-item__label" title="全部报修中已完成的比例">完成比例</span>
                </div>
              </div>
            </div>
            <p v-if="timingLoading" role="status">正在读取时效统计…</p>
            <p v-else-if="timingError">时效统计读取失败 <el-button link type="primary" @click="loadRepairStats">重试</el-button></p>
            <div v-else class="repair-timing" aria-label="真实时效统计">
              <p>平均首次响应：{{ formatRepairMinutes(repairStats.timing?.avgResponseMinutes, repairStats.timing?.responseSampleCount) }}<small> · {{ repairStats.timing?.responseSampleCount ?? 0 }} 个样本</small></p>
              <p>平均完成耗时：{{ formatRepairMinutes(repairStats.timing?.avgCompletionMinutes, repairStats.timing?.completionSampleCount) }}<small> · {{ repairStats.timing?.completionSampleCount ?? 0 }} 个样本</small></p>
              <small>全量工单有效样本；从系统接收起算，历史缺失时间不计入。</small>
            </div>
            <v-chart class="bar-chart" :option="statusStatsOption" autoresize />
          </div>
        </div>
      </aside>

      <!-- 右侧报修列表 -->
      <div class="repair-panel">
        <!-- 筛选栏 -->
        <div class="filter-bar">
          <ParkSearchInput
            v-model="searchQuery"
            class="search-box"
            placeholder="搜索报修编号、内容、报修人..."
          />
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
      :title="dialogMode === 'create' ? '添加报修' : '编辑报修'"
      width="560px"
      destroy-on-close
     align-center append-to-body>
      <el-form label-position="top" class="dialog-form-grid">
        <el-form-item label="报修类型" label-position="top">
          <el-select v-model="repairForm.type" style="width: 100%">
            <el-option v-for="item in typeOptions.slice(1)" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="报修内容" label-position="top">
          <el-input v-model="repairForm.content" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="报修人" label-position="top">
          <el-input v-model="repairForm.reporter" />
        </el-form-item>
        <el-form-item label="联系电话" label-position="top">
          <el-input v-model="repairForm.phone" />
        </el-form-item>
        <el-form-item label="提交时间" label-position="top">
          <el-input :disabled="dialogMode === 'edit'" v-model="repairForm.submitTime" placeholder="YYYY-MM-DD HH:mm" />
        </el-form-item>
        <el-form-item label="处理状态" label-position="top">
          <el-select v-model="repairForm.status" style="width: 100%">
            <el-option v-for="item in editableStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="处理人" label-position="top">
          <el-input v-model="repairForm.handler" />
        </el-form-item>
        <el-form-item label="处理进度（%）" label-position="top">
          <el-input-number :controls="false" v-model="repairForm.progress" :disabled="repairForm.status === 'pending' || repairForm.status === 'completed'" :min="0" :max="repairForm.status === 'processing' ? 99 : 100" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitRepair">保存</el-button>
      </template>
    </el-dialog>
    <RepairHistoryDialog v-model="detailVisible" :repair-id="detailRepairId" scope="park" />
    <el-alert v-if="summaryError" :title="'暂时无法获取统计：' + summaryError" type="error" :closable="false" show-icon />
    <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon />
    <div v-loading="loading" style="min-height: 36px; margin-top: 16px">
      <el-pagination v-model:current-page="currentPage" :page-size="pageSize" :total="total"
        :disabled="loading" layout="total, prev, pager, next, jumper" />
    </div>
  </div>
</template>

<style scoped src="./index.css"></style>
