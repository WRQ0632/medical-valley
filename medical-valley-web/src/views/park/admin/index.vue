<script setup lang="ts">
import { newPasswordError } from '@/utils/passwordPolicy'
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
  ElOption,
  ElPagination,
  ElSelect,
} from 'element-plus'

import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { ref, computed, onMounted } from 'vue'
import VChart from 'vue-echarts'
import {
  UserFilled,
  Plus,
  Download,
  Edit,
  Delete,
  View,
} from '@element-plus/icons-vue'

import { ChartCard, DetailDialog, ParkSearchInput } from '@/components/common'
import { useEcharts } from '@/composables/useEcharts'
import { registerBarPieCharts } from '@/composables/echarts/registerBarPieCharts'
import { getChartTheme } from '@/utils/chartTheme'
import { usePermission } from '@/composables/usePermission'
import { createAdmin, deleteAdmin, getAdminDistribution, getAdminList, updateAdmin, type AdminDistribution, type AdminItem } from '@/services/admin'
import { exportCsv } from '@/utils/exportCsv'
import { confirmAndFetchAllPages } from '@/utils/exportConfirmation'

const { isDark } = useEcharts()
registerBarPieCharts()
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
  { label: '总管理员', value: 'super' },
  { label: '园区管理', value: 'park' },
  { label: '物业管理', value: 'property' },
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
    { label: '账号总数', value: summary.value.total, gradient: 'blue' },
    { label: '总管理员', value: (summary.value.byType['super'] ?? 0), gradient: 'purple' },
    { label: '其他账号', value: summary.value.total - (summary.value.byType.super ?? 0), gradient: 'cyan' },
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
    super: '总管理员',
    park: '园区管理',
    property: '物业管理',
  }
  return map[role]
}

const getStatusLabel = (status: AdminItem['status']) => {
  const map = {
    enabled: '已启用',
    disabled: '已停用',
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
    const filters = {
      keyword: searchQuery.value,
      role: roleFilter.value,
      department: deptFilter.value,
    }
    const all = await confirmAndFetchAllPages(getAdminList, filters, {
      resource: '管理员记录',
      scope: '当前账号列表筛选结果（关键词、角色、部门）',
      sensitiveFields: '账号、姓名、手机号、部门和最近登录',
    })
    if (all === null) return
    exportCsv(
      `账号列表_${new Date().toISOString().slice(0, 10)}.csv`,
      ['账号', '姓名', '角色', '部门', '手机号', '状态', '最近登录'],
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
    ElMessage({ message: '添加账号时必须填写密码', type: 'warning', plain: true })
    return
  }

  if (adminForm.value.password.trim()) {
    const policyError = newPasswordError(adminForm.value.password, adminForm.value.account)
    if (policyError) { ElMessage.warning(policyError); return }
  }
  submitting.value = true
  try {
    const payload = {
      account: adminForm.value.account.trim(),
      password: adminForm.value.password.trim() ? adminForm.value.password : undefined,
      name: adminForm.value.name.trim(),
      role: adminForm.value.role,
      department: adminForm.value.department.trim(),
      phone: adminForm.value.phone.trim(),
      status: adminForm.value.status,
    }
    if (editingId.value === null) {
      await createAdmin(payload)
      ElMessage({ message: '管理员已添加', type: 'success', plain: true })
    } else {
      await updateAdmin(editingId.value, payload)
      ElMessage({ message: '管理员已保存', type: 'success', plain: true })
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

/** 账号详情对话框 */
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
    { label: '最近登录', value: row.lastLogin },
  ]
  detailVisible.value = true
}

const handleAction = async (action: string, row?: AdminItem) => {
  if (action === '添加账号') {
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
      ElMessage({ message: '管理员已删除', type: 'success', plain: true })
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
    super: { label: '总管理员', color: BRAND_COLORS.purple },
    park: { label: '园区管理', color: BRAND_COLORS.blue },
    property: { label: '物业管理', color: BRAND_COLORS.orange },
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

// 部门人数柱状图配置（数据来自统计接口全量聚合）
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
        <h1>管理账号</h1>
        <p>添加账号，设置角色和状态</p>
      </div>
      <div class="admin-header__actions">
        <button class="btn park-button--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出列表' }}
        </button>
        <button v-if="hasPermission('admin:create')" class="btn park-button--primary" @click="handleAction('添加账号')">
          <el-icon :size="14"><Plus /></el-icon>
          添加账号
        </button>
      </div>
    </header>

    <!-- 统计卡片 -->
    <p style="color: var(--text-secondary); font-size: 12px">统计包含全部记录，不受筛选影响</p>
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

    <!-- 主体区域：图表 + 账号列表 -->
    <section class="main-content">
      <!-- 左侧图表区域 -->
      <div class="charts-area">
        <ChartCard v-if="!summaryLoading && !summaryError" title="角色分布" subtitle="各类管理员占比" class="chart-item">
          <v-chart :option="rolePieOption" autoresize style="height: 100%" />
        </ChartCard>
        <ChartCard v-if="!summaryLoading && !summaryError" title="部门人数" subtitle="各部门管理员数量" class="chart-item">
          <v-chart :option="deptBarOption" autoresize style="height: 100%" />
        </ChartCard>
      </div>

      <!-- 右侧账号列表 -->
      <div class="admin-list-panel">
        <div class="panel-header">
          <h3>账号列表</h3>
          <span class="count-badge">{{ total }} 人</span>
        </div>

        <!-- 搜索筛选 -->
        <div class="filter-bar">
          <ParkSearchInput
            v-model="searchQuery"
            class="search-box"
            placeholder="搜索管理员..."
          />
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
              <tr v-if="!loading && !listError && filteredAdmins.length === 0" class="table-empty-row">
                <td colspan="6">暂无匹配的管理员记录，可调整筛选条件后重试</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId === null ? '添加账号' : '编辑账号'"
      width="560px"
      destroy-on-close
     align-center append-to-body>
      <el-form label-position="top">
        <el-form-item label="登录账号" label-position="top">
          <el-input v-model="adminForm.account" maxlength="32" />
        </el-form-item>
        <el-form-item :label="editingId === null ? '登录密码' : '重置密码'" label-position="top">
          <el-input v-model="adminForm.password" type="password" show-password autocomplete="new-password" placeholder="15～128个字符；编辑时留空保留原密码" />
        </el-form-item>
        <el-form-item label="姓名" label-position="top">
          <el-input v-model="adminForm.name" maxlength="32" />
        </el-form-item>
        <el-form-item label="角色" label-position="top">
          <el-select v-model="adminForm.role" class="filter-select">
            <el-option label="总管理员" value="super" />
            <el-option label="园区管理" value="park" />
            <el-option label="物业管理" value="property" />
          </el-select>
        </el-form-item>
        <el-form-item label="部门" label-position="top">
          <el-input v-model="adminForm.department" maxlength="32" />
        </el-form-item>
        <el-form-item label="手机号" label-position="top">
          <el-input v-model="adminForm.phone" maxlength="11" />
        </el-form-item>
        <el-form-item label="状态" label-position="top">
          <el-select v-model="adminForm.status" class="filter-select">
            <el-option label="已启用" value="enabled" />
            <el-option label="已停用" value="disabled" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAdmin">保存</el-button>
      </template>
    </el-dialog>
    <DetailDialog v-model="detailVisible" title="账号详情" :fields="detailFields" />
    <el-alert v-if="summaryError" :title="'暂时无法获取统计：' + summaryError" type="error" :closable="false" show-icon />
    <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon />
    <div v-loading="loading" style="min-height: 36px; margin-top: 16px">
      <el-pagination v-model:current-page="currentPage" :page-size="pageSize" :total="total"
        :disabled="loading" layout="total, prev, pager, next, jumper" />
    </div>
  </div>
</template>

<style scoped src="./index.css"></style>
