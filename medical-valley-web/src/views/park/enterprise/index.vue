<script setup lang="ts">
import { ref, computed, onMounted, watch, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import VChart from 'vue-echarts'
import {
  OfficeBuilding,
  Plus,
  Search,
  Download,
  Edit,
  Delete,
  View,
} from '@element-plus/icons-vue'

import { StatCard, ChartCard } from '@/components/common'
import { useEcharts } from '@/composables/useEcharts'
import { getChartTheme } from '@/utils/chartTheme'
import { usePermission } from '@/composables/usePermission'
import { useServerList } from '@/composables/useServerList'
import {
  createEnterprise,
  deleteEnterprise,
  getEnterpriseDistribution,
  getEnterpriseList,
  updateEnterprise,
  type EnterpriseDistribution,
  type EnterpriseItem,
  type EnterprisePayload,
} from '@/services/enterprise'
import { getDictLabel, getDictOptions } from '@/services/dict'
import { exportCsv, fetchAllPages } from '@/utils/exportCsv'

// 权限控制
const { hasPermission } = usePermission()

// ECharts 注册
const { isDark } = useEcharts()
// 图表主题色（canvas 无法解析 CSS 变量，需按主题取实色）
const chartTheme = computed(() => getChartTheme(isDark.value))

const searchQuery = ref('')
// 回车或筛选变化时才生效的关键词，避免输入过程逐键触发请求
const appliedKeyword = ref('')
const statusFilter = ref<string>('all')
const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit' | 'view'>('create')
const currentEnterpriseId = ref<number | null>(null)
const submitting = ref(false)

const statusOptions = [
  { label: '全部状态', value: 'all' },
  ...getDictOptions('enterprise_status').map(d => ({ label: d.label, value: d.code })),
]

// 服务端分页列表（useServerList 内置请求序号保护，旧响应不会覆盖新筛选结果）
const { records: enterprises, total, currentPage, totalPages, loading, error: listError, reload: reloadEnterprises } =
  useServerList<EnterpriseItem>(getEnterpriseList, () => ({ keyword: appliedKeyword.value, status: statusFilter.value }), 10)

// 分布统计数据（全量聚合，供图表与统计卡片使用，不受列表分页影响）
const distribution = ref<EnterpriseDistribution>({ industries: [], scales: [], statuses: [] })
const enterpriseForm = reactive<EnterprisePayload>({
  name: '',
  industry: '',
  scale: '50-200人',
  scaleValue: 2,
  contact: '',
  phone: '',
  status: 'active',
  entryDate: '',
})

const scaleOptions = [
  { label: '50人以下', value: '50人以下', scaleValue: 1 },
  { label: '50-200人', value: '50-200人', scaleValue: 2 },
  { label: '200-500人', value: '200-500人', scaleValue: 3 },
  { label: '500人以上', value: '500人以上', scaleValue: 4 },
]

// 状态统计（全量聚合，来自统计接口，不受列表分页影响）
const statusCounts = computed(() => {
  const map: Record<string, number> = {}
  distribution.value.statuses.forEach(item => {
    map[item.status] = item.count
  })
  return map
})

const totalEnterprises = computed(() =>
  distribution.value.statuses.reduce((sum, item) => sum + item.count, 0)
)

const stats = computed(() => [
  { label: '入驻企业', value: totalEnterprises.value, suffix: '家', trend: 0, trendLabel: '家', gradient: 'blue' as const },
  { label: getDictLabel('enterprise_status', 'active'), value: statusCounts.value['active'] ?? 0, suffix: '家', trend: 0, trendLabel: '家', gradient: 'cyan' as const },
  { label: getDictLabel('enterprise_status', 'pending'), value: statusCounts.value['pending'] ?? 0, suffix: '家', trend: 0, trendLabel: '家', gradient: 'orange' as const },
  { label: getDictLabel('enterprise_status', 'expired'), value: statusCounts.value['expired'] ?? 0, suffix: '家', trend: 0, trendLabel: '家', gradient: 'purple' as const },
])

// 品牌色常量
const BRAND_COLORS = {
  blue: '#3b82f6',
  cyan: '#06b6d4',
  purple: '#8b5cf6',
  orange: '#f97316',
} as const

// 行业分布数据（来自统计接口全量聚合）
const industryData = computed(() => {
  const industryColors: Record<string, string> = {
    '生物医药': BRAND_COLORS.blue,
    '医疗器械': BRAND_COLORS.cyan,
    '医疗信息化': BRAND_COLORS.purple,
    '健康管理': '#10b981',
    '医学检验': BRAND_COLORS.orange,
    '医药研发': '#f59e0b',
    '医疗设备': '#64748b',
  }
  return distribution.value.industries.map(item => ({
    name: item.industry,
    value: item.count,
    itemStyle: { color: industryColors[item.industry] || '#94a3b8' }
  }))
})

// 规模分布数据（来自统计接口全量聚合）
const scaleData = computed(() => {
  const scaleLabels = ['50人以下', '50-200人', '200-500人', '500人以上']
  const countMap: Record<string, number> = {}
  distribution.value.scales.forEach(item => {
    countMap[item.scale] = item.count
  })
  return {
    labels: scaleLabels,
    values: scaleLabels.map(label => countMap[label] || 0)
  }
})

// 饼图配置
const industryPieOption = computed(() => ({
  backgroundColor: 'transparent',
  tooltip: {
    trigger: 'item',
    backgroundColor: chartTheme.value.tooltipBg,
    borderColor: chartTheme.value.tooltipBorder,
    textStyle: { color: chartTheme.value.tooltipText, fontSize: 12 },
    formatter: '{b}: {c} ({d}%)'
  },
  legend: {
    orient: 'vertical',
    right: '3%',
    top: 'center',
    itemWidth: 10,
    itemHeight: 10,
    itemGap: 10,
    textStyle: { color: chartTheme.value.textSecondary, fontSize: 11 },
  },
  series: [{
    type: 'pie',
    radius: ['42%', '68%'],
    center: ['30%', '50%'],
    avoidLabelOverlap: true,
    itemStyle: {
      borderRadius: 6,
      borderColor: chartTheme.value.cardBg,
      borderWidth: 2
    },
    label: { show: false },
    emphasis: {
      scale: true,
      scaleSize: 6,
      label: { show: false }
    },
    data: industryData.value,
  }],
}))

// 柱状图配置
const scaleBarOption = computed(() => {
  const { labels, values } = scaleData.value
  return {
    backgroundColor: 'transparent',
    tooltip: {
      trigger: 'axis',
      backgroundColor: chartTheme.value.tooltipBg,
      borderColor: chartTheme.value.tooltipBorder,
      textStyle: { color: chartTheme.value.tooltipText, fontSize: 12 },
      axisPointer: { type: 'shadow' }
    },
    grid: { left: '3%', right: '8%', bottom: '3%', top: '8%', containLabel: true },
    xAxis: {
      type: 'category',
      data: labels,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: chartTheme.value.textMuted, fontSize: 10, interval: 0 },
    },
    yAxis: {
      type: 'value',
      axisLine: { show: false },
      axisTick: { show: false },
      splitLine: { lineStyle: { color: chartTheme.value.splitLine, type: 'dashed' } },
      axisLabel: { color: chartTheme.value.textMuted, fontSize: 10 },
    },
    series: [{
      type: 'bar',
      barWidth: '50%',
      itemStyle: {
        borderRadius: [6, 6, 0, 0],
        color: {
          type: 'linear',
          x: 0, y: 0, x2: 0, y2: 1,
          colorStops: [
            { offset: 0, color: BRAND_COLORS.cyan },
            { offset: 1, color: '#0891b2' }
          ]
        }
      },
      data: values,
    }],
  }
})

// 服务端分页：总数来自接口，列表不再前端切片（筛选/搜索均走后端参数）
const goToPage = (page: number) => {
  if (page < 1 || page > totalPages.value) {
    return
  }
  currentPage.value = page
}

/** 搜索：应用关键词，筛选变化由 useServerList 负责回第一页并重新加载 */
const handleSearch = () => {
  appliedKeyword.value = searchQuery.value.trim()
}

const getStatusLabel = (status: EnterpriseItem['status']) => {
  return getDictLabel('enterprise_status', status)
}

const localToday = () => {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

const resetEnterpriseForm = () => {
  enterpriseForm.name = ''
  enterpriseForm.industry = ''
  enterpriseForm.scale = '50-200人'
  enterpriseForm.scaleValue = 2
  enterpriseForm.contact = ''
  enterpriseForm.phone = ''
  enterpriseForm.status = 'active'
  enterpriseForm.entryDate = localToday()
  currentEnterpriseId.value = null
}

const openEnterpriseDialog = (mode: 'create' | 'edit' | 'view', item?: EnterpriseItem) => {
  dialogMode.value = mode

  if (!item) {
    resetEnterpriseForm()
  } else {
    currentEnterpriseId.value = item.id
    enterpriseForm.name = item.name
    enterpriseForm.industry = item.industry
    enterpriseForm.scale = item.scale
    enterpriseForm.scaleValue = item.scaleValue
    enterpriseForm.contact = item.contact
    enterpriseForm.phone = item.phone
    enterpriseForm.status = item.status
    enterpriseForm.entryDate = item.entryDate
  }

  dialogVisible.value = true
}

const syncScaleValue = () => {
  const matched = scaleOptions.find((item) => item.value === enterpriseForm.scale)
  enterpriseForm.scaleValue = matched?.scaleValue ?? 2
}

const validateEnterpriseForm = () => {
  if (!enterpriseForm.name.trim()) return '企业名称不能为空'
  if (!enterpriseForm.industry.trim()) return '行业不能为空'
  if (!enterpriseForm.contact.trim()) return '联系人不能为空'
  if (!/^1\d{10}$/.test(enterpriseForm.phone.trim())) return '联系电话格式不正确'
  if (!enterpriseForm.entryDate) return '入驻日期不能为空'
  return ''
}

const submitEnterprise = async () => {
  const validationError = validateEnterpriseForm()
  if (validationError) {
    ElMessage({ message: validationError, type: 'warning', plain: true })
    return
  }

  submitting.value = true

  try {
    syncScaleValue()

    if (dialogMode.value === 'create') {
      await createEnterprise({ ...enterpriseForm })
      ElMessage({ message: '企业创建成功', type: 'success', plain: true })
    } else if (currentEnterpriseId.value != null) {
      await updateEnterprise(currentEnterpriseId.value, { ...enterpriseForm })
      ElMessage({ message: '企业更新成功', type: 'success', plain: true })
    }

    dialogVisible.value = false
    await reloadEnterprises()
    await loadDistribution()
  } catch (error) {
    ElMessage({
      message: error instanceof Error ? error.message : '企业保存失败',
      type: 'error',
      plain: true,
    })
  } finally {
    submitting.value = false
  }
}

const handleAction = async (action: string, row?: EnterpriseItem) => {
  if (action === '新增企业') {
    openEnterpriseDialog('create')
    return
  }

  if (!row) {
    return
  }

  if (action === '查看' || action === '查看详情') {
    openEnterpriseDialog('view', row)
    return
  }

  if (action === '编辑') {
    openEnterpriseDialog('edit', row)
    return
  }

  if (action === '删除') {
    try {
      await ElMessageBox.confirm(`确认删除企业“${row.name}”吗？`, '删除确认', {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
      })

      await deleteEnterprise(row.id)
      ElMessage({ message: '企业删除成功', type: 'success', plain: true })
      await reloadEnterprises()
      await loadDistribution()
    } catch (error) {
      if (error === 'cancel') {
        return
      }
      ElMessage({
        message: error instanceof Error ? error.message : '企业删除失败',
        type: 'error',
        plain: true,
      })
    }
  }
}

const loadDistribution = async () => {
  try {
    distribution.value = await getEnterpriseDistribution()
  } catch (error) {
    console.error(error)
  }
}

/** 导出当前筛选条件下的全部企业记录为 CSV */
const exporting = ref(false)
const handleExport = async () => {
  if (exporting.value) {
    return
  }
  exporting.value = true
  try {
    const all = await fetchAllPages(getEnterpriseList, {
      keyword: appliedKeyword.value,
      status: statusFilter.value,
    })
    exportCsv(
      `企业列表_${new Date().toISOString().slice(0, 10)}.csv`,
      ['企业名称', '所属行业', '企业规模', '联系人', '联系电话', '运营状态', '入驻日期'],
      all.map((item) => [
        item.name, item.industry, item.scale, item.contact, item.phone,
        getStatusLabel(item.status), item.entryDate,
      ]),
    )
    ElMessage({ message: `已导出 ${all.length} 条企业记录`, type: 'success', plain: true })
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '导出失败', type: 'error', plain: true })
  } finally {
    exporting.value = false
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
  if (hasPermission('enterprise:create')) {
    openEnterpriseDialog('create')
  }
}
watch(() => route.query.create, maybeOpenCreate)

onMounted(() => {
  resetEnterpriseForm()
  void reloadEnterprises()
  void loadDistribution()
  maybeOpenCreate()
})
</script>

<template>
  <div class="enterprise">
    <!-- 页面头部 -->
    <header class="enterprise-header">
      <div class="enterprise-header__left">
        <h1>企业管理</h1>
        <p>管理园区入驻企业信息，支持新增、编辑和状态跟踪。</p>
      </div>
      <div class="enterprise-header__actions">
        <button class="btn btn--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出数据' }}
        </button>
        <button v-if="hasPermission('enterprise:create')" class="btn btn--primary" @click="handleAction('新增企业')">
          <el-icon :size="14"><Plus /></el-icon>
          新增企业
        </button>
      </div>
    </header>

    <!-- 统计卡片 -->
    <section class="stats-row">
      <StatCard
        v-for="stat in stats"
        :key="stat.label"
        :title="stat.label"
        :value="stat.value"
        :suffix="stat.suffix"
        :trend="stat.trend"
        :trend-label="stat.trendLabel"
        :gradient="stat.gradient"
        :loading="loading"
      />
    </section>

    <!-- 主体区域：图表 + 表格 -->
    <section class="main-content">
      <!-- 左侧图表区域 -->
      <div class="charts-panel">
        <ChartCard title="企业行业分布" subtitle="各行业企业数量占比">
          <v-chart :option="industryPieOption" autoresize style="height: 100%" />
        </ChartCard>
        <ChartCard title="企业规模分布" subtitle="按员工人数统计">
          <v-chart :option="scaleBarOption" autoresize style="height: 100%" />
        </ChartCard>
      </div>

      <!-- 右侧表格区域 -->
      <div class="table-panel">
        <!-- 搜索筛选 -->
        <div class="filter-bar">
          <div class="search-box">
            <el-icon :size="16"><Search /></el-icon>
            <input
              v-model="searchQuery"
              type="text"
              placeholder="搜索企业名称、联系人、电话..."
              @keyup.enter="handleSearch"
            />
          </div>
          <div class="filter-controls">
            <el-select v-model="statusFilter" class="status-select">
              <el-option
                v-for="opt in statusOptions"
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
                <th>企业名称</th>
                <th>行业</th>
                <th>规模</th>
                <th>联系人</th>
                <th>电话</th>
                <th>状态</th>
                <th>入驻日期</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="item in enterprises"
                :key="item.id"
                @click="handleAction('查看详情', item)"
                class="table-row--clickable"
              >
                <td>
                  <div class="enterprise-name">
                    <span class="enterprise-icon">
                      <el-icon :size="14"><OfficeBuilding /></el-icon>
                    </span>
                    {{ item.name }}
                  </div>
                </td>
                <td>{{ item.industry }}</td>
                <td>{{ item.scale }}</td>
                <td>{{ item.contact }}</td>
                <td>{{ item.phone }}</td>
                <td>
                  <span class="status-tag" :class="`status-tag--${item.status}`">
                    {{ getStatusLabel(item.status) }}
                  </span>
                </td>
                <td>{{ item.entryDate }}</td>
                <td @click.stop>
                  <div class="action-buttons">
                    <button class="action-btn" title="查看" @click="handleAction('查看', item)">
                      <el-icon :size="14"><View /></el-icon>
                    </button>
                    <button v-if="hasPermission('enterprise:update')" class="action-btn" title="编辑" @click="handleAction('编辑', item)">
                      <el-icon :size="14"><Edit /></el-icon>
                    </button>
                    <button v-if="hasPermission('enterprise:delete')" class="action-btn action-btn--danger" title="删除" @click="handleAction('删除', item)">
                      <el-icon :size="14"><Delete /></el-icon>
                    </button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <!-- 分页 -->
        <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon />
        <div v-loading="loading" class="pagination-bar">
          <span class="pagination-info">共 {{ total }} 条数据</span>
          <div class="pagination">
            <button class="pagination-btn" :disabled="currentPage === 1" @click="goToPage(currentPage - 1)">
              &lt;
            </button>
            <button class="pagination-btn is-active">{{ currentPage }}</button>
            <span class="pagination-summary">/ {{ totalPages }}</span>
            <button class="pagination-btn" :disabled="currentPage === totalPages" @click="goToPage(currentPage + 1)">
              &gt;
            </button>
          </div>
        </div>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增企业' : dialogMode === 'edit' ? '编辑企业' : '企业详情'"
      width="560px"
      destroy-on-close
    >
      <el-form label-width="88px">
        <el-form-item label="企业名称">
          <el-input v-model="enterpriseForm.name" :disabled="dialogMode === 'view'" />
        </el-form-item>
        <el-form-item label="所属行业">
          <el-input v-model="enterpriseForm.industry" :disabled="dialogMode === 'view'" />
        </el-form-item>
        <el-form-item label="企业规模">
          <el-select
            v-model="enterpriseForm.scale"
            style="width: 100%"
            :disabled="dialogMode === 'view'"
            @change="syncScaleValue"
          >
            <el-option
              v-for="item in scaleOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="联系人">
          <el-input v-model="enterpriseForm.contact" :disabled="dialogMode === 'view'" />
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="enterpriseForm.phone" :disabled="dialogMode === 'view'" />
        </el-form-item>
        <el-form-item label="运营状态">
          <el-select v-model="enterpriseForm.status" style="width: 100%" :disabled="dialogMode === 'view'">
            <el-option v-for="item in statusOptions.slice(1)" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="入驻日期">
          <el-date-picker
            v-model="enterpriseForm.entryDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
            :disabled="dialogMode === 'view'"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <div v-if="dialogMode !== 'view'" class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="submitting" @click="submitEnterprise">保存</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.enterprise {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 8px;
  min-height: 0;
  box-sizing: border-box;
}

/* 页面头部 */
.enterprise-header {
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

.enterprise-header__left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.enterprise-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.enterprise-header__actions {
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
  grid-template-columns: 40% 60%;
  gap: 8px;
  flex: 1;
  min-height: 0;
}

/* 图表面板 */
.charts-panel {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-height: 0;
}

.charts-panel > :deep(.chart-card) {
  flex: 1;
  min-height: 0;
}

/* 表格面板 */
.table-panel {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-height: 0;
  background: var(--bg-card);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 12px 14px;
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

.status-select {
  width: 120px;
}

/* 表格 */
.table-container {
  flex: 1;
  min-height: 0;
  overflow: auto;
  border-radius: 8px;
  background: var(--bg-secondary);
  scrollbar-width: thin;
  scrollbar-color: var(--border-hover) transparent;
}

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
}

.table-container::-webkit-scrollbar-thumb:hover {
  background: var(--text-muted);
}

.data-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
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
  background: var(--bg-card);
  border-bottom: 1px solid var(--border);
  position: sticky;
  top: 0;
  z-index: 1;
}

.data-table td {
  color: var(--text-primary);
  border-bottom: 1px solid var(--border);
}

.data-table tr:last-child td {
  border-bottom: none;
}

.table-row--clickable {
  cursor: pointer;
  transition: background 0.15s var(--ease-out);
}

.table-row--clickable:hover td {
  background: var(--accent-soft);
}

.enterprise-name {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 500;
}

.enterprise-icon {
  width: 26px;
  height: 26px;
  border-radius: 6px;
  background: var(--accent-soft);
  color: var(--accent);
  display: flex;
  align-items: center;
  justify-content: center;
}

.status-tag {
  display: inline-block;
  padding: 3px 10px;
  border-radius: 20px;
  font-size: 11px;
  font-weight: 600;
}

.status-tag--active {
  background: var(--success-bg);
  color: var(--success);
}

.status-tag--pending {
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
  width: 26px;
  height: 26px;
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
  flex-shrink: 0;
  padding-top: 8px;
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
  min-width: 30px;
  height: 30px;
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
