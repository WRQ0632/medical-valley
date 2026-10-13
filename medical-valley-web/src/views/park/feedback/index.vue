<script setup lang="ts">
import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { ref, computed, onMounted } from 'vue'
import type { Component } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import VChart from 'vue-echarts'
import {
  ChatDotSquare,
  Plus,
  Search,
  Download,
  Edit,
  View,
  ChatRound,
  Clock,
  CircleCheck,
  WarnTriangleFilled,
  Check,
} from '@element-plus/icons-vue'

import { StatCard, ChartCard, DetailDialog } from '@/components/common'
import { useEcharts } from '@/composables/useEcharts'
import { getChartTheme } from '@/utils/chartTheme'
import { usePermission } from '@/composables/usePermission'
import { createFeedback, deleteFeedback, getFeedbackList, getFeedbackProcessTimeStats, updateFeedback, type FeedbackItem, type FeedbackProcessTimeStats } from '@/services/feedback'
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
const submitting = ref(false)
const editingId = ref<string | null>(null)
/** 本地时区的当前时间，格式 YYYY-MM-DD HH:mm（toISOString 是 UTC，会偏 8 小时） */
const localNowMinute = () => {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ${pad(now.getHours())}:${pad(now.getMinutes())}`
}

const feedbackForm = ref({
  userName: '',
  type: 'facility' as FeedbackItem['type'],
  content: '',
  submitTime: localNowMinute(),
  status: 'pending' as FeedbackItem['status'],
  processTime: 0,
})

const statusOptions = [
  { label: '全部状态', value: 'all' },
  ...getDictOptions('feedback_status').map(d => ({ label: d.label, value: d.code })),
]

const typeOptions = [
  { label: '全部类型', value: 'all' },
  ...getDictOptions('feedback_type').map(d => ({ label: d.label, value: d.code })),
]

// 统计数据
const { summary, loading: summaryLoading, error: summaryError, reload: loadSummary } = useListSummary('feedback')
const { records: feedbacks, total, currentPage, pageSize, loading, error: listError, reload } =
  useServerList<FeedbackItem>(getFeedbackList, () => ({ keyword: searchQuery.value, status: statusFilter.value, type: typeFilter.value }), 20)

const stats = computed(() => [
  { title: getDictLabel('feedback_status', 'pending'), value: (summary.value.byStatus['pending'] ?? 0), suffix: '条', trend: 0, trendLabel: '', gradient: 'orange' as const },
  { title: getDictLabel('feedback_status', 'processing'), value: (summary.value.byStatus['processing'] ?? 0), suffix: '条', trend: 0, trendLabel: '', gradient: 'blue' as const },
  { title: getDictLabel('feedback_status', 'replied'), value: (summary.value.byStatus['replied'] ?? 0), suffix: '条', trend: 0, trendLabel: '', gradient: 'cyan' as const },
  { title: getDictLabel('feedback_status', 'closed'), value: (summary.value.byStatus['closed'] ?? 0), suffix: '条', trend: 0, trendLabel: '', gradient: 'purple' as const },
])

// 处理时效统计数据（按反馈类型分组的平均处理时长，单位：小时）
const processTimeStats = ref<FeedbackProcessTimeStats>({ averageProcessTime: 0, byType: [] })

// 平均处理时间
const avgProcessTime = computed(() => Math.round(processTimeStats.value.averageProcessTime))

// 品牌色常量
const BRAND_COLORS = {
  blue: '#3b82f6',
  cyan: '#06b6d4',
  purple: '#8b5cf6',
  orange: '#f97316',
} as const

// 图表配置
const tooltipStyle = computed(() => ({
  backgroundColor: chartTheme.value.tooltipBg,
  borderColor: chartTheme.value.tooltipBorder,
  textStyle: { color: chartTheme.value.tooltipText },
}))

// 反馈类型分布饼图
const feedbackTypePieOption = computed(() => {
  const typeCount = {
    facility: (summary.value.byType['facility'] ?? 0),
    service: (summary.value.byType['service'] ?? 0),
    feature: (summary.value.byType['feature'] ?? 0),
    other: (summary.value.byType['other'] ?? 0),
  }

  return {
    backgroundColor: 'transparent',
    tooltip: {
      trigger: 'item',
      ...tooltipStyle.value,
      formatter: '{b}: {c} ({d}%)'
    },
    legend: {
      orient: 'vertical',
      right: '5%',
      top: 'center',
      itemWidth: 10,
      itemHeight: 10,
      itemGap: 10,
      textStyle: {
        color: chartTheme.value.textSecondary,
        fontSize: 12
      }
    },
    series: [{
      type: 'pie',
      radius: ['45%', '70%'],
      center: ['35%', '50%'],
      avoidLabelOverlap: true,
      itemStyle: {
        borderRadius: 6,
        borderColor: chartTheme.value.cardBg,
        borderWidth: 3
      },
      label: { show: false },
      emphasis: {
        scale: true,
        scaleSize: 8,
        label: { show: false }
      },
      data: [
        { value: typeCount.facility, name: '设施建议', itemStyle: { color: BRAND_COLORS.blue } },
        { value: typeCount.service, name: '服务投诉', itemStyle: { color: BRAND_COLORS.orange } },
        { value: typeCount.feature, name: '功能需求', itemStyle: { color: BRAND_COLORS.purple } },
        { value: typeCount.other, name: '其他', itemStyle: { color: '#94a3b8' } },
      ],
    }],
  }
})

// 处理时效统计（柱状图，按反馈类型分组的平均处理时长）
const processTimeBarOption = computed(() => ({
  backgroundColor: 'transparent',
  tooltip: {
    trigger: 'axis',
    ...tooltipStyle.value,
    axisPointer: { type: 'shadow' },
    formatter: '{b}: {c} 小时'
  },
  grid: {
    left: '3%',
    right: '8%',
    bottom: '3%',
    top: '10%',
    containLabel: true
  },
  xAxis: {
    type: 'category',
    data: processTimeStats.value.byType.map(item => getDictLabel('feedback_type', item.type)),
    axisLine: { show: false },
    axisTick: { show: false },
    axisLabel: {
      color: chartTheme.value.textMuted,
      fontSize: 11
    }
  },
  yAxis: {
    type: 'value',
    name: '平均处理时长（小时）',
    nameTextStyle: {
      color: chartTheme.value.textMuted,
      fontSize: 10,
      padding: [0, 0, 0, -20]
    },
    axisLine: { show: false },
    axisTick: { show: false },
    splitLine: {
      lineStyle: { color: chartTheme.value.splitLine }
    },
    axisLabel: {
      color: chartTheme.value.textMuted,
      fontSize: 11
    }
  },
  series: [{
    type: 'bar',
    barWidth: '40%',
    itemStyle: {
      borderRadius: [6, 6, 0, 0],
      color: {
        type: 'linear',
        x: 0, y: 0, x2: 0, y2: 1,
        colorStops: [
          { offset: 0, color: BRAND_COLORS.cyan },
          { offset: 1, color: BRAND_COLORS.blue }
        ]
      }
    },
    data: processTimeStats.value.byType.map(item => Math.round(item.avgProcessTime * 10) / 10),
  }],
}))

const filteredFeedbacks = computed(() => feedbacks.value)

const getStatusLabel = (status: FeedbackItem['status']) => {
  return getDictLabel('feedback_status', status)
}

const getTypeLabel = (type: FeedbackItem['type']) => {
  return getDictLabel('feedback_type', type)
}

/** 导出当前筛选条件下的全部反馈记录为 CSV */
const exporting = ref(false)
const handleExport = async () => {
  if (exporting.value) {
    return
  }
  exporting.value = true
  try {
    const all = await fetchAllPages(getFeedbackList, {
      keyword: searchQuery.value,
      status: statusFilter.value,
      type: typeFilter.value,
    })
    exportCsv(
      `意见反馈_${new Date().toISOString().slice(0, 10)}.csv`,
      ['反馈ID', '提交用户', '类型', '内容', '提交时间', '状态', '处理时长（小时）'],
      all.map((item) => [
        item.id, item.userName, getTypeLabel(item.type), item.content,
        item.submitTime, getStatusLabel(item.status), item.processTime ?? '',
      ]),
    )
    ElMessage({ message: `已导出 ${all.length} 条反馈记录`, type: 'success', plain: true })
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '导出失败', type: 'error', plain: true })
  } finally {
    exporting.value = false
  }
}

const getTypeIcon = (type: FeedbackItem['type']): Component => {
  const map: Record<FeedbackItem['type'], Component> = {
    facility: CircleCheck,
    service: WarnTriangleFilled,
    feature: Check,
    other: ChatRound,
  }
  return map[type]
}

const loadFeedbacks = async () => { await Promise.all([reload(), loadSummary()]) }

const loadProcessTimeStats = async () => {
  try {
    processTimeStats.value = await getFeedbackProcessTimeStats()
  } catch (error) {
    console.error(error)
  }
}

const resetForm = () => {
  feedbackForm.value = {
    userName: '',
    type: 'facility',
    content: '',
    submitTime: localNowMinute(),
    status: 'pending',
    processTime: 0,
  }
}

const openCreateDialog = () => {
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

const openEditDialog = (row: FeedbackItem) => {
  editingId.value = row.id
  feedbackForm.value = {
    userName: row.userName,
    type: row.type,
    content: row.content,
    submitTime: row.submitTime,
    status: row.status,
    processTime: row.processTime ?? 0,
  }
  dialogVisible.value = true
}

const submitFeedback = async () => {
  if (!feedbackForm.value.userName.trim() || !feedbackForm.value.content.trim()) {
    ElMessage({ message: '反馈人和反馈内容不能为空', type: 'warning', plain: true })
    return
  }

  submitting.value = true
  try {
    const payload = {
      userName: feedbackForm.value.userName.trim(),
      type: feedbackForm.value.type,
      content: feedbackForm.value.content.trim(),
      submitTime: feedbackForm.value.submitTime,
      status: feedbackForm.value.status,
      processTime: feedbackForm.value.processTime,
    }
    if (editingId.value === null) {
      await createFeedback(payload)
      ElMessage({ message: '反馈创建成功', type: 'success', plain: true })
    } else {
      await updateFeedback(editingId.value, payload)
      ElMessage({ message: '反馈更新成功', type: 'success', plain: true })
    }
    dialogVisible.value = false
    await loadFeedbacks()
    void loadProcessTimeStats()
  } catch (error) {
    console.error(error)
    ElMessage({ message: error instanceof Error ? error.message : '反馈保存失败', type: 'error', plain: true })
  } finally {
    submitting.value = false
  }
}

/** 反馈详情对话框 */
const detailVisible = ref(false)
const detailFields = ref<{ label: string; value: string | number | undefined }[]>([])
const openDetail = (row: FeedbackItem) => {
  detailFields.value = [
    { label: '反馈ID', value: row.id },
    { label: '提交用户', value: row.userName },
    { label: '类型', value: getTypeLabel(row.type) },
    { label: '内容', value: row.content },
    { label: '提交时间', value: row.submitTime },
    { label: '状态', value: getStatusLabel(row.status) },
    { label: '处理时长', value: row.processTime !== undefined ? `${row.processTime} 小时` : undefined },
  ]
  detailVisible.value = true
}

const handleAction = async (action: string, row?: FeedbackItem) => {
  if (action === '新增反馈') {
    openCreateDialog()
    return
  }
  if (!row) {
    return
  }
  if (action === '查看') {
    openDetail(row)
    return
  }
  if (action === '回复' || action === '编辑') {
    openEditDialog(row)
    if (action === '回复' && (row.status === 'pending' || row.status === 'processing')) {
      feedbackForm.value.status = row.status === 'pending' ? 'processing' : 'replied'
    }
    return
  }
  if (action === '删除') {
    try {
      await ElMessageBox.confirm(`确认删除反馈“${row.id}”吗？`, '删除确认', {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
      })
      await deleteFeedback(row.id)
      ElMessage({ message: '反馈删除成功', type: 'success', plain: true })
      await loadFeedbacks()
      void loadProcessTimeStats()
    } catch (error) {
      if (error === 'cancel' || error === 'close') {
        return
      }
      console.error(error)
      ElMessage({ message: error instanceof Error ? error.message : '反馈删除失败', type: 'error', plain: true })
    }
  }
}

onMounted(() => {
  void loadFeedbacks()
  void loadProcessTimeStats()
})
</script>

<template>
  <div class="feedback">
    <!-- 页面头部 -->
    <header class="feedback-header">
      <div class="feedback-header__left">
        <h1>建议与意见</h1>
        <p>收集和处理园区用户的反馈建议，支持查看、回复和状态跟踪。</p>
      </div>
      <div class="feedback-header__actions">
        <button class="btn btn--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出数据' }}
        </button>
        <button class="btn btn--primary" @click="handleAction('新增反馈')">
          <el-icon :size="14"><Plus /></el-icon>
          新增反馈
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

    <!-- 主体区域：图表 + 反馈列表 -->
    <section class="main-content">
      <!-- 左侧图表区域 -->
      <div class="charts-section">
        <!-- 反馈类型分布 -->
        <ChartCard v-if="!summaryLoading && !summaryError" title="反馈类型分布" subtitle="全部记录各类型反馈占比" class="chart-item">
          <v-chart :option="feedbackTypePieOption" autoresize style="height: 100%" />
        </ChartCard>

        <!-- 处理时效统计 -->
        <ChartCard v-if="!summaryLoading && !summaryError" title="处理时效统计" subtitle="平均处理时长对比" class="chart-item">
          <template #actions>
            <div class="avg-time-badge">
              <el-icon :size="12"><Clock /></el-icon>
              平均 {{ avgProcessTime }}h
            </div>
          </template>
          <v-chart :option="processTimeBarOption" autoresize style="height: 100%" />
        </ChartCard>
      </div>

      <!-- 右侧反馈列表 -->
      <div class="feedback-section">
        <!-- 搜索筛选 -->
        <div class="filter-bar">
          <div class="search-box">
            <el-icon :size="16"><Search /></el-icon>
            <input
              v-model="searchQuery"
              type="text"
              placeholder="搜索反馈编号、内容、用户名称..."
            />
          </div>
          <div class="filter-controls">
            <el-select v-model="typeFilter" class="filter-select">
              <el-option
                v-for="opt in typeOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
            <el-select v-model="statusFilter" class="filter-select">
              <el-option
                v-for="opt in statusOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </div>
        </div>

        <!-- 反馈卡片列表 -->
        <div class="feedback-list">
          <div
            v-for="item in filteredFeedbacks"
            :key="item.id"
            class="feedback-card"
          >
            <div class="feedback-card__header">
              <div class="feedback-card__meta">
                <span class="feedback-id">{{ item.id }}</span>
                <span class="feedback-type" :class="`feedback-type--${item.type}`">
                  <el-icon :size="12"><component :is="getTypeIcon(item.type)" /></el-icon>
                  {{ getTypeLabel(item.type) }}
                </span>
              </div>
              <span class="status-tag" :class="`status-tag--${item.status}`">
                {{ getStatusLabel(item.status) }}
              </span>
            </div>
            <div class="feedback-card__body">
              <p class="feedback-content">{{ item.content }}</p>
            </div>
            <div class="feedback-card__footer">
              <div class="feedback-card__info">
                <span class="feedback-user">
                  <el-icon :size="14"><View /></el-icon>
                  {{ item.userName }}
                </span>
                <span class="feedback-time">
                  <el-icon :size="14"><Clock /></el-icon>
                  {{ item.submitTime }}
                </span>
              </div>
              <div class="action-buttons">
                <button class="action-btn" title="查看" @click="handleAction('查看', item)">
                  <el-icon :size="14"><View /></el-icon>
                </button>
                <button v-if="hasPermission('feedback:reply')" class="action-btn" title="回复" @click="handleAction('回复', item)">
                  <el-icon :size="14"><ChatRound /></el-icon>
                </button>
                <button v-if="hasPermission('feedback:reply')" class="action-btn" title="编辑" @click="handleAction('编辑', item)">
                  <el-icon :size="14"><Edit /></el-icon>
                </button>
              </div>
            </div>
          </div>

          <!-- 空状态 -->
          <div v-if="filteredFeedbacks.length === 0" class="empty-state">
            <el-icon :size="48"><ChatDotSquare /></el-icon>
            <p>暂无符合条件的反馈</p>
          </div>
        </div>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId === null ? '新增反馈' : '处理反馈'"
      width="580px"
      destroy-on-close
    >
      <el-form label-width="88px">
        <el-form-item label="反馈人">
          <el-input v-model="feedbackForm.userName" maxlength="32" />
        </el-form-item>
        <el-form-item label="反馈类型">
          <el-select v-model="feedbackForm.type" class="filter-select">
            <el-option label="设施建议" value="facility" />
            <el-option label="服务投诉" value="service" />
            <el-option label="功能需求" value="feature" />
            <el-option label="其他" value="other" />
          </el-select>
        </el-form-item>
        <el-form-item label="提交时间">
          <el-date-picker v-model="feedbackForm.submitTime" type="datetime" value-format="YYYY-MM-DD HH:mm" class="filter-select" />
        </el-form-item>
        <el-form-item label="处理状态">
          <el-select v-model="feedbackForm.status" class="filter-select">
            <el-option label="待处理" value="pending" />
            <el-option label="处理中" value="processing" />
            <el-option label="已回复" value="replied" />
            <el-option label="已关闭" value="closed" />
          </el-select>
        </el-form-item>
        <el-form-item label="处理时长">
          <el-input-number v-model="feedbackForm.processTime" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="反馈内容">
          <el-input v-model="feedbackForm.content" type="textarea" :rows="5" maxlength="300" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitFeedback">保存</el-button>
      </template>
    </el-dialog>
    <DetailDialog v-model="detailVisible" title="反馈详情" :fields="detailFields" />
    <el-alert v-if="summaryError" :title="'全量统计不可用：' + summaryError" type="error" :closable="false" show-icon />
    <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon />
    <div v-loading="loading" style="min-height: 36px; margin-top: 16px">
      <el-pagination v-model:current-page="currentPage" :page-size="pageSize" :total="total"
        :disabled="loading" layout="total, prev, pager, next, jumper" />
    </div>
  </div>
</template>

<style scoped>
.feedback {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 8px;
  min-height: 0;
  box-sizing: border-box;
}

/* 页面头部 */
.feedback-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 10px 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
  transition: all 0.25s var(--ease-out);
}

.feedback-header:hover {
  border-color: var(--border-hover);
}

.feedback-header__left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.feedback-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.feedback-header__actions {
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

/* 统计卡片行 */
.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  flex-shrink: 0;
}

/* 主体内容区域 */
.main-content {
  display: grid;
  grid-template-columns: 380px 1fr;
  gap: 8px;
  flex: 1;
  min-height: 0;
}

/* 图表区域 */
.charts-section {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-height: 0;
}

.chart-item {
  flex: 1;
  min-height: 0;
}

.avg-time-badge {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 10px;
  border-radius: 20px;
  font-size: 11px;
  font-weight: 600;
  background: var(--accent-soft);
  color: var(--accent);
}

/* 反馈列表区域 */
.feedback-section {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-height: 0;
  background: var(--bg-card);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 12px 14px;
  overflow: hidden;
}

/* 筛选栏 */
.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-shrink: 0;
}

.search-box {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  max-width: 280px;
  padding: 0 12px;
  height: 36px;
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

.filter-select {
  width: 110px;
}

/* 反馈列表 */
.feedback-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-right: 4px;
}

.feedback-list::-webkit-scrollbar {
  width: 6px;
}

.feedback-list::-webkit-scrollbar-track {
  background: transparent;
}

.feedback-list::-webkit-scrollbar-thumb {
  background: var(--border);
  border-radius: 3px;
}

.feedback-list::-webkit-scrollbar-thumb:hover {
  background: var(--border-hover);
}

.feedback-card {
  padding: 14px;
  border-radius: 12px;
  background: var(--bg-secondary);
  border: 1px solid transparent;
  transition: all 0.2s var(--ease-out);
}

.feedback-card:hover {
  border-color: var(--accent);
  background: var(--bg-card);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.05);
}

.feedback-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.feedback-card__meta {
  display: flex;
  align-items: center;
  gap: 10px;
}

.feedback-id {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.feedback-type {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 8px;
  border-radius: 4px;
  font-size: 11px;
  font-weight: 500;
}

.feedback-type--facility {
  background: var(--accent-soft);
  color: var(--accent);
}

.feedback-type--service {
  background: var(--danger-bg);
  color: var(--danger);
}

.feedback-type--feature {
  background: rgba(139, 92, 246, 0.1);
  color: var(--purple);
}

.feedback-type--other {
  background: var(--bg-card);
  color: var(--text-muted);
}

.feedback-card__body {
  margin-bottom: 10px;
}

.feedback-content {
  margin: 0;
  font-size: 13px;
  color: var(--text-secondary);
  line-height: 1.6;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.feedback-card__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 10px;
  border-top: 1px solid var(--border);
}

.feedback-card__info {
  display: flex;
  align-items: center;
  gap: 16px;
}

.feedback-user,
.feedback-time {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--text-muted);
}

.status-tag {
  display: inline-block;
  padding: 4px 10px;
  border-radius: 20px;
  font-size: 11px;
  font-weight: 600;
}

.status-tag--pending {
  background: var(--warning-bg);
  color: var(--warning);
}

.status-tag--processing {
  background: var(--accent-soft);
  color: var(--accent);
}

.status-tag--replied {
  background: var(--success-bg);
  color: var(--success);
}

.status-tag--closed {
  background: var(--bg-card);
  color: var(--text-muted);
}

.action-buttons {
  display: flex;
  gap: 4px;
}

.action-btn {
  width: 28px;
  height: 28px;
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

/* 空状态 */
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 48px 24px;
  color: var(--text-muted);
}

.empty-state p {
  margin: 0;
  font-size: 13px;
}
</style>
