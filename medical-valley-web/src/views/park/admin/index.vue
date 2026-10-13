<script setup lang="ts">
import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import VChart from 'vue-echarts'
import {
  UserFilled,
  Plus,
  Search,
  Download,
  Edit,
  Delete,
  View,
} from '@element-plus/icons-vue'

import { ChartCard, DetailDialog } from '@/components/common'
import { useEcharts } from '@/composables/useEcharts'
import { getChartTheme } from '@/utils/chartTheme'
import { usePermission } from '@/composables/usePermission'
import { createAdmin, deleteAdmin, getAdminDistribution, getAdminList, updateAdmin, type AdminDistribution, type AdminItem } from '@/services/admin'
import { exportCsv, fetchAllPages } from '@/utils/exportCsv'

const { isDark } = useEcharts()
// 图表主题色（canvas 无法解析 CSS 变量，需按主题取实色）
const chartTheme = computed(() => getChartTheme(isDark.value))
const { hasPermission } = usePermission()

const searchQuery = ref('')
const roleFilter = ref<string>('all')
const deptFilter = ref<string>('all')
// 分布统计数据（全量聚合，供图表使用，不受列表分页影响）
const distribution = ref<AdminDistribution>({ roles: [], departments: [] })
const dialogVisible = ref(false)
const submitting = ref(false)
const editingId = ref<number | null>(null)
const adminForm = ref({
  account: '',
  password: '',
  name: '',
  role: 'park' as AdminItem['role'],
  department: '园区运营中心',
  phone: '',
  status: 'enabled' as AdminItem['status'],
})

const roleOptions = [
  { label: '全部角色', value: 'all' },
  { label: '超级管理员', value: 'super' },
  { label: '园区管理员', value: 'park' },
  { label: '物业管理员', value: 'property' },
]

const deptOptions = [
  { label: '全部部门', value: 'all' },
  { label: '园区运营中心', value: '园区运营中心' },
  { label: '物业管理处', value: '物业管理处' },
  { label: '安保部', value: '安保部' },
  { label: '财务部', value: '财务部' },
]

const { summary, loading: summaryLoading, error: summaryError, reload: loadSummary } = useListSummary('admin')
const { records: admins, total, currentPage, pageSize, loading, error: listError, reload } =
  useServerList<AdminItem>(getAdminList, () => ({ keyword: searchQuery.value, role: roleFilter.value, department: deptFilter.value }), 20)

const stats = computed(() => {
  return [
    { label: '管理员总数', value: summary.value.total, gradient: 'blue' },
    { label: '超级管理员', value: (summary.value.byType['super'] ?? 0), gradient: 'purple' },
    { label: '普通管理员', value: summary.value.total - (summary.value.byType.super ?? 0), gradient: 'cyan' },
    { label: '今日登录', value: summary.value.todayLoginCount, gradient: 'orange' },
  ]
})

const BRAND_COLORS = {
  blue: '#3b82f6',
  cyan: '#06b6d4',
  purple: '#8b5cf6',
  orange: '#f97316',
}

const filteredAdmins = computed(() => admins.value)

const getRoleLabel = (role: AdminItem['role']) => {
  const map = {
    super: '超级管理员',
    park: '园区管理员',
    property: '物业管理员',
  }
  return map[role]
}

const getStatusLabel = (status: AdminItem['status']) => {
  const map = {
    enabled: '启用',
    disabled: '禁用',
  }
  return map[status]
}

const loadAdmins = async () => { await Promise.all([reload(), loadSummary()]) }

/** 导出当前筛选条件下的全部管理员记录为 CSV */
const exporting = ref(false)
const handleExport = async () => {
  if (exporting.value) {
    return
  }
  exporting.value = true
  try {
    const all = await fetchAllPages(getAdminList, {
      keyword: searchQuery.value,
      role: roleFilter.value,
      department: deptFilter.value,
    })
    exportCsv(
      `管理员列表_${new Date().toISOString().slice(0, 10)}.csv`,
      ['账号', '姓名', '角色', '部门', '手机号', '状态', '最后登录时间'],
      all.map((item) => [
        item.account, item.name, getRoleLabel(item.role), item.department,
        item.phone, getStatusLabel(item.status), item.lastLogin,
      ]),
    )
    ElMessage({ message: `已导出 ${all.length} 条管理员记录`, type: 'success', plain: true })
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '导出失败', type: 'error', plain: true })
  } finally {
    exporting.value = false
  }
}

const resetForm = () => {
  adminForm.value = {
    account: '',
    password: '',
    name: '',
    role: 'park',
    department: '园区运营中心',
    phone: '',
    status: 'enabled',
  }
}

const openCreateDialog = () => {
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

const openEditDialog = (row: AdminItem) => {
  editingId.value = row.id
  adminForm.value = {
    account: row.account,
    password: '',
    name: row.name,
    role: row.role,
    department: row.department,
    phone: row.phone,
    status: row.status,
  }
  dialogVisible.value = true
}

const submitAdmin = async () => {
  if (!adminForm.value.account.trim() || !adminForm.value.name.trim()) {
    ElMessage({ message: '账号和姓名不能为空', type: 'warning', plain: true })
    return
  }
  if (!/^1\d{10}$/.test(adminForm.value.phone)) {
    ElMessage({ message: '手机号格式不正确', type: 'warning', plain: true })
    return
  }
  if (editingId.value === null && !adminForm.value.password.trim()) {
    ElMessage({ message: '新增管理员时必须填写密码', type: 'warning', plain: true })
    return
  }

  submitting.value = true
  try {
    const payload = {
      account: adminForm.value.account.trim(),
      password: adminForm.value.password.trim() || undefined,
      name: adminForm.value.name.trim(),
      role: adminForm.value.role,
      department: adminForm.value.department.trim(),
      phone: adminForm.value.phone.trim(),
      status: adminForm.value.status,
    }
    if (editingId.value === null) {
      await createAdmin(payload)
      ElMessage({ message: '管理员创建成功', type: 'success', plain: true })
    } else {
      await updateAdmin(editingId.value, payload)
      ElMessage({ message: '管理员更新成功', type: 'success', plain: true })
    }
    dialogVisible.value = false
    await loadAdmins()
    await loadDistribution()
  } catch (error) {
    console.error(error)
    ElMessage({ message: error instanceof Error ? error.message : '管理员保存失败', type: 'error', plain: true })
  } finally {
    submitting.value = false
  }
}

/** 管理员详情对话框 */
const detailVisible = ref(false)
const detailFields = ref<{ label: string; value: string | number | undefined }[]>([])
const openDetail = (row: AdminItem) => {
  detailFields.value = [
    { label: '账号', value: row.account },
    { label: '姓名', value: row.name },
    { label: '角色', value: getRoleLabel(row.role) },
    { label: '部门', value: row.department },
    { label: '手机号', value: row.phone },
    { label: '状态', value: getStatusLabel(row.status) },
    { label: '最后登录', value: row.lastLogin },
  ]
  detailVisible.value = true
}

const handleAction = async (action: string, row?: AdminItem) => {
  if (action === '新增管理员') {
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
  if (action === '编辑') {
    openEditDialog(row)
    return
  }
  if (action === '删除') {
    try {
      await ElMessageBox.confirm(`确认删除管理员“${row.name}”吗？`, '删除确认', {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
      })
      await deleteAdmin(row.id)
      ElMessage({ message: '管理员删除成功', type: 'success', plain: true })
      await loadAdmins()
      await loadDistribution()
    } catch (error) {
      if (error === 'cancel' || error === 'close') {
        return
      }
      console.error(error)
      ElMessage({ message: error instanceof Error ? error.message : '管理员删除失败', type: 'error', plain: true })
    }
  }
}

// 角色分布饼图配置（数据来自统计接口全量聚合）
const rolePieOption = computed(() => {
  const roleMeta: Record<string, { label: string; color: string }> = {
    super: { label: '超级管理员', color: BRAND_COLORS.purple },
    park: { label: '园区管理员', color: BRAND_COLORS.blue },
    property: { label: '物业管理员', color: BRAND_COLORS.orange },
  }
  const pieData = distribution.value.roles.map(item => ({
    value: item.count,
    name: roleMeta[item.role]?.label ?? item.role,
    itemStyle: { color: roleMeta[item.role]?.color ?? '#94a3b8' },
  }))

  return {
  backgroundColor: 'transparent',
  tooltip: {
    trigger: 'item',
    backgroundColor: chartTheme.value.tooltipBg,
    borderColor: chartTheme.value.tooltipBorder,
    textStyle: { color: chartTheme.value.tooltipText },
    formatter: '{b}: {c} ({d}%)',
  },
  legend: {
    orient: 'vertical',
    right: '4%',
    top: 'center',
    itemWidth: 10,
    itemHeight: 10,
    itemGap: 10,
    textStyle: { color: chartTheme.value.textSecondary, fontSize: 12 },
  },
  series: [{
    type: 'pie',
    radius: ['42%', '68%'],
    center: ['30%', '50%'],
    avoidLabelOverlap: true,
    itemStyle: {
      borderRadius: 6,
      borderColor: chartTheme.value.cardBg,
      borderWidth: 3,
    },
    label: { show: false },
    emphasis: {
      scale: true,
      scaleSize: 8,
      label: { show: false },
    },
    data: pieData,
  }],
  }
})

// 部门人员分布柱状图配置（数据来自统计接口全量聚合）
const deptBarOption = computed(() => {
  const deptLabels = distribution.value.departments.map(item => item.department)
  const deptValues = distribution.value.departments.map(item => item.count)

  return {
    backgroundColor: 'transparent',
    tooltip: {
      trigger: 'axis',
      backgroundColor: chartTheme.value.tooltipBg,
      borderColor: chartTheme.value.tooltipBorder,
      textStyle: { color: chartTheme.value.tooltipText },
      axisPointer: { type: 'shadow' },
    },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '8%', containLabel: true },
    xAxis: {
      type: 'category',
      data: deptLabels,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: chartTheme.value.textMuted, fontSize: 11 },
    },
    yAxis: {
      type: 'value',
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: chartTheme.value.textMuted, fontSize: 11 },
      splitLine: { lineStyle: { color: chartTheme.value.splitLine } },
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
            { offset: 1, color: '#0891b2' },
          ],
        },
      },
      data: deptValues,
    }],
  }
})

const loadDistribution = async () => {
  try {
    distribution.value = await getAdminDistribution()
  } catch (error) {
    console.error(error)
  }
}

onMounted(() => {
  void loadAdmins()
  void loadDistribution()
})
</script>

<template>
  <div class="admin">
    <!-- 页面头部 -->
    <header class="admin-header">
      <div class="admin-header__left">
        <h1>管理员管理</h1>
        <p>管理园区系统管理员账号，支持新增、编辑和权限配置。</p>
      </div>
      <div class="admin-header__actions">
        <button class="btn btn--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出数据' }}
        </button>
        <button v-if="hasPermission('admin:create')" class="btn btn--primary" @click="handleAction('新增管理员')">
          <el-icon :size="14"><Plus /></el-icon>
          新增管理员
        </button>
      </div>
    </header>

    <!-- 统计卡片 -->
    <p style="color: var(--text-secondary); font-size: 12px">以下统计为全部记录，不随列表筛选或翻页变化</p>
    <section v-if="!summaryLoading && !summaryError" class="stats-row">
      <div
        v-for="stat in stats"
        :key="stat.label"
        class="stat-card"
        :style="{ '--stat-color': BRAND_COLORS[stat.gradient as keyof typeof BRAND_COLORS] }"
      >
        <div class="stat-card__value">{{ stat.value }}</div>
        <div class="stat-card__label">{{ stat.label }}</div>
      </div>
    </section>

    <!-- 主体区域：图表 + 管理员列表 -->
    <section class="main-content">
      <!-- 左侧图表区域 -->
      <div class="charts-area">
        <ChartCard v-if="!summaryLoading && !summaryError" title="角色分布" subtitle="各类管理员占比" class="chart-item">
          <v-chart :option="rolePieOption" autoresize style="height: 100%" />
        </ChartCard>
        <ChartCard v-if="!summaryLoading && !summaryError" title="部门人员分布" subtitle="各部门管理员数量" class="chart-item">
          <v-chart :option="deptBarOption" autoresize style="height: 100%" />
        </ChartCard>
      </div>

      <!-- 右侧管理员列表 -->
      <div class="admin-list-panel">
        <div class="panel-header">
          <h3>管理员列表</h3>
          <span class="count-badge">{{ total }} 人</span>
        </div>

        <!-- 搜索筛选 -->
        <div class="filter-bar">
          <div class="search-box">
            <el-icon :size="16"><Search /></el-icon>
            <input
              v-model="searchQuery"
              type="text"
              placeholder="搜索管理员..."
            />
          </div>
          <div class="filter-controls">
            <el-select v-model="roleFilter" class="filter-select" placeholder="角色">
              <el-option
                v-for="opt in roleOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
            <el-select v-model="deptFilter" class="filter-select" placeholder="部门">
              <el-option
                v-for="opt in deptOptions"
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
                <th>账号</th>
                <th>姓名</th>
                <th>角色</th>
                <th>部门</th>
                <th>状态</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in filteredAdmins" :key="item.id">
                <td>
                  <div class="admin-account">
                    <span class="admin-icon">
                      <el-icon :size="14"><UserFilled /></el-icon>
                    </span>
                    {{ item.account }}
                  </div>
                </td>
                <td>{{ item.name }}</td>
                <td>
                  <span class="role-tag" :class="`role-tag--${item.role}`">
                    {{ getRoleLabel(item.role) }}
                  </span>
                </td>
                <td>{{ item.department }}</td>
                <td>
                  <span class="status-tag" :class="`status-tag--${item.status}`">
                    {{ getStatusLabel(item.status) }}
                  </span>
                </td>
                <td>
                  <div class="action-buttons">
                    <button class="action-btn" title="查看" @click="handleAction('查看', item)">
                      <el-icon :size="14"><View /></el-icon>
                    </button>
                    <button v-if="hasPermission('admin:update')" class="action-btn" title="编辑" @click="handleAction('编辑', item)">
                      <el-icon :size="14"><Edit /></el-icon>
                    </button>
                    <button v-if="hasPermission('admin:delete')" class="action-btn action-btn--danger" title="删除" @click="handleAction('删除', item)">
                      <el-icon :size="14"><Delete /></el-icon>
                    </button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId === null ? '新增管理员' : '编辑管理员'"
      width="560px"
      destroy-on-close
    >
      <el-form label-width="88px">
        <el-form-item label="登录账号">
          <el-input v-model="adminForm.account" maxlength="32" />
        </el-form-item>
        <el-form-item :label="editingId === null ? '登录密码' : '重置密码'">
          <el-input v-model="adminForm.password" type="password" show-password maxlength="32" placeholder="编辑时留空则不修改" />
        </el-form-item>
        <el-form-item label="管理员姓名">
          <el-input v-model="adminForm.name" maxlength="32" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="adminForm.role" class="filter-select">
            <el-option label="超级管理员" value="super" />
            <el-option label="园区管理员" value="park" />
            <el-option label="物业管理员" value="property" />
          </el-select>
        </el-form-item>
        <el-form-item label="部门">
          <el-input v-model="adminForm.department" maxlength="32" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="adminForm.phone" maxlength="11" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="adminForm.status" class="filter-select">
            <el-option label="启用" value="enabled" />
            <el-option label="禁用" value="disabled" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAdmin">保存</el-button>
      </template>
    </el-dialog>
    <DetailDialog v-model="detailVisible" title="管理员详情" :fields="detailFields" />
    <el-alert v-if="summaryError" :title="'全量统计不可用：' + summaryError" type="error" :closable="false" show-icon />
    <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon />
    <div v-loading="loading" style="min-height: 36px; margin-top: 16px">
      <el-pagination v-model:current-page="currentPage" :page-size="pageSize" :total="total"
        :disabled="loading" layout="total, prev, pager, next, jumper" />
    </div>
  </div>
</template>

<style scoped>
.admin {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 8px;
  min-height: 0;
  box-sizing: border-box;
}

/* 页面头部 */
.admin-header {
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

.admin-header__left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.admin-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.admin-header__actions {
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

/* 统计卡片 */
.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  flex-shrink: 0;
}

.stat-card {
  padding: 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  text-align: center;
  position: relative;
  overflow: hidden;
}

.stat-card::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 3px;
  background: var(--stat-color);
}

.stat-card__value {
  font-size: 26px;
  font-weight: 700;
  color: var(--text-primary);
  margin-top: 4px;
}

.stat-card__label {
  font-size: 12px;
  color: var(--text-secondary);
  margin-top: 4px;
}

/* 主体区域 */
.main-content {
  display: grid;
  grid-template-columns: 1fr 1.2fr;
  gap: 8px;
  flex: 1;
  min-height: 0;
}

/* 图表区域 */
.charts-area {
  display: grid;
  grid-template-rows: 1fr 1fr;
  gap: 8px;
  min-height: 0;
}

.chart-item {
  min-height: 0;
}

/* 管理员列表面板 */
.admin-list-panel {
  display: flex;
  flex-direction: column;
  padding: 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  overflow: hidden;
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
  flex-shrink: 0;
}

.panel-header h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
}

.count-badge {
  padding: 4px 10px;
  border-radius: 20px;
  font-size: 11px;
  font-weight: 600;
  background: var(--accent-soft);
  color: var(--accent);
}

/* 筛选栏 */
.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
  flex-shrink: 0;
}

.search-box {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  max-width: 200px;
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
  width: 110px;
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

.data-table tr:hover td {
  background: rgba(59, 130, 246, 0.05);
}

.admin-account {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 500;
}

.admin-icon {
  width: 26px;
  height: 26px;
  border-radius: 6px;
  background: var(--accent-soft);
  color: var(--accent);
  display: flex;
  align-items: center;
  justify-content: center;
}

.role-tag {
  display: inline-flex;
  align-items: center;
  padding: 3px 8px;
  border-radius: 20px;
  font-size: 10px;
  font-weight: 600;
}

.role-tag--super {
  background: var(--danger-bg);
  color: var(--danger);
}

.role-tag--park {
  background: var(--accent-soft);
  color: var(--accent);
}

.role-tag--property {
  background: var(--warning-bg);
  color: var(--warning);
}

.status-tag {
  display: inline-block;
  padding: 3px 8px;
  border-radius: 20px;
  font-size: 10px;
  font-weight: 600;
}

.status-tag--enabled {
  background: var(--success-bg);
  color: var(--success);
}

.status-tag--disabled {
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
</style>
