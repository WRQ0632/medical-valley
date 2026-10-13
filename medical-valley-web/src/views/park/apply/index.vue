<script setup lang="ts">
import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { ref, computed, onMounted, reactive } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Plus,
  Download,
  User,
  Phone,
  Calendar,
  Document,
} from '@element-plus/icons-vue'
import {
  createApply,
  deleteApply,
  getApplyList,
  updateApply,
  type ApplyItem,
  type ApplyPayload,
} from '@/services/apply'
import { usePermission } from '@/composables/usePermission'
import { getDictLabel } from '@/services/dict'
import { exportCsv, fetchAllPages } from '@/utils/exportCsv'

const { hasPermission } = usePermission()

type ApplyStatus = ApplyItem['status']

interface KanbanColumn {
  key: ApplyStatus
  title: string
  color: string
}

const drawerVisible = ref(false)
const currentRecord = ref<ApplyItem | null>(null)
const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const submitting = ref(false)
const applyForm = reactive<ApplyPayload>({
  name: '',
  contact: '',
  phone: '',
  applyDate: '',
  status: 'pending',
  reason: '',
})

// 统计卡片数据
const { summary, loading: summaryLoading, error: summaryError, reload: loadSummary } = useListSummary('apply')
const { records: applyRecords, total, currentPage, pageSize, loading, error: listError, reload } =
  useServerList<ApplyItem>(getApplyList, () => ({  }), 20)

const stats = computed(() => [
  { label: '待审核', value: (summary.value.byStatus['pending'] ?? 0), color: '#f97316' },
  { label: '审核中', value: (summary.value.byStatus['processing'] ?? 0), color: '#3b82f6' },
  { label: '已通过', value: (summary.value.byStatus['approved'] ?? 0), color: '#22c55e' },
  { label: '已拒绝', value: (summary.value.byStatus['rejected'] ?? 0), color: '#ef4444' },
])

// 看板列配置
const kanbanColumns = computed<KanbanColumn[]>(() => [
  { key: 'pending', title: '待审核', color: '#f97316' },
  { key: 'processing', title: '审核中', color: '#3b82f6' },
  { key: 'approved', title: '已通过', color: '#22c55e' },
  { key: 'rejected', title: '已拒绝', color: '#ef4444' },
])

// 按状态分组的记录
const recordsByStatus = computed(() => {
  const grouped: Record<string, ApplyItem[]> = {
    pending: [],
    processing: [],
    approved: [],
    rejected: [],
  }
  applyRecords.value.forEach(record => {
    const group = grouped[record.status]
    if (group) {
      group.push(record)
    }
  })
  return grouped
})

// 获取状态标签
const getStatusLabel = (status: ApplyItem['status']) => {
  return getDictLabel('apply_status', status)
}

// 获取某列的记录
const getRecordsByColumn = (key: ApplyStatus) => {
  return recordsByStatus.value[key] || []
}

// 获取状态对应的颜色
const getStatusColor = (status: ApplyItem['status']) => {
  const map: Record<string, string> = {
    pending: '#f97316',
    processing: '#3b82f6',
    approved: '#22c55e',
    rejected: '#ef4444',
  }
  return map[status]
}

// 查看详情
const handleViewDetail = (record: ApplyItem) => {
  currentRecord.value = record
  drawerVisible.value = true
}

/** 本地时区的今日日期（toISOString 是 UTC，0–8 点会差一天） */
const localToday = () => {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

const resetApplyForm = () => {
  applyForm.name = ''
  applyForm.contact = ''
  applyForm.phone = ''
  applyForm.applyDate = localToday()
  applyForm.status = 'pending'
  applyForm.reason = ''
}

const openApplyDialog = (mode: 'create' | 'edit', record?: ApplyItem) => {
  dialogMode.value = mode
  if (!record) {
    resetApplyForm()
  } else {
    applyForm.name = record.name
    applyForm.contact = record.contact
    applyForm.phone = record.phone
    applyForm.applyDate = record.applyDate
    applyForm.status = record.status
    applyForm.reason = record.reason ?? ''
  }
  dialogVisible.value = true
}

const loadApplies = async () => { await Promise.all([reload(), loadSummary()]) }

// 处理新增
const handleAdd = () => {
  openApplyDialog('create')
}

// 处理导出：导出当前筛选条件下的全部申请记录为 CSV
const exporting = ref(false)
const handleExport = async () => {
  if (exporting.value) {
    return
  }
  exporting.value = true
  try {
    const all = await fetchAllPages(getApplyList, {})
    exportCsv(
      `入驻申请_${new Date().toISOString().slice(0, 10)}.csv`,
      ['申请编号', '企业/申请人名称', '联系人', '联系电话', '申请日期', '状态', '理由或拒绝原因'],
      all.map((item) => [
        item.applyNo, item.name, item.contact, item.phone,
        item.applyDate, getStatusLabel(item.status), item.reason ?? '',
      ]),
    )
    ElMessage({ message: `已导出 ${all.length} 条申请记录`, type: 'success', plain: true })
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '导出失败', type: 'error', plain: true })
  } finally {
    exporting.value = false
  }
}

const submitApply = async () => {
  if (!applyForm.name.trim() || !applyForm.contact.trim()) {
    ElMessage({ message: '企业名称和联系人不能为空', type: 'warning', plain: true })
    return
  }
  if (!/^1\d{10}$/.test(applyForm.phone.trim())) {
    ElMessage({ message: '联系电话格式不正确', type: 'warning', plain: true })
    return
  }

  if (applyForm.status === 'approved' && dialogMode.value === 'edit') {
    try {
      const { value } = await ElMessageBox.prompt('审批通过将开放对应企业业务数据。请记录已核实的企业身份及联系人授权依据（不超过 255 字）。', '企业归属核验', { confirmButtonText: '已核实，审批通过', cancelButtonText: '取消', inputType: 'textarea', inputValidator: (value: string) => value.trim().length > 0 && value.trim().length <= 255 || '请填写 1～255 字核验依据' })
      applyForm.reason = value.trim()
    } catch { return }
  }
  submitting.value = true

  try {
    if (dialogMode.value === 'create') {
      await createApply({ ...applyForm })
      ElMessage({ message: '申请创建成功', type: 'success', plain: true })
    } else if (currentRecord.value) {
      await updateApply(currentRecord.value.id, { ...applyForm })
      ElMessage({ message: '申请更新成功', type: 'success', plain: true })
    }
    dialogVisible.value = false
    await loadApplies()
  } catch (error) {
    ElMessage({
      message: error instanceof Error ? error.message : '申请保存失败',
      type: 'error',
      plain: true,
    })
  } finally {
    submitting.value = false
  }
}

const updateApplyStatus = async (status: ApplyItem['status'], reason = '') => {
  if (!currentRecord.value) return
  if (status === 'approved') {
    try {
      const { value } = await ElMessageBox.prompt('审批通过将开放对应企业业务数据。请记录已核实的企业身份及联系人授权依据（不超过 255 字）。', '企业归属核验', { confirmButtonText: '已核实，审批通过', cancelButtonText: '取消', inputType: 'textarea', inputValidator: (value: string) => value.trim().length > 0 && value.trim().length <= 255 || '请填写 1～255 字核验依据' })
      reason = value.trim()
    } catch { return }
  }
  if (status === 'rejected') {
    try {
      const { value } = await ElMessageBox.prompt('请填写拒绝原因（不超过 255 字），将展示给申请企业。', '拒绝入驻申请', { confirmButtonText: '确认拒绝', cancelButtonText: '取消', inputType: 'textarea', inputValidator: (value: string) => value.trim().length > 0 && value.trim().length <= 255 || '请填写 1～255 字拒绝原因' })
      reason = value.trim()
    } catch { return }
  }

  try {
    await updateApply(currentRecord.value.id, {
      name: currentRecord.value.name,
      contact: currentRecord.value.contact,
      phone: currentRecord.value.phone,
      applyDate: currentRecord.value.applyDate,
      status,
      reason,
    })
    ElMessage({ message: '审核状态已更新', type: 'success', plain: true })
    drawerVisible.value = false
    await loadApplies()
  } catch (error) {
    ElMessage({
      message: error instanceof Error ? error.message : '状态更新失败',
      type: 'error',
      plain: true,
    })
  }
}

const handleEditCurrent = () => {
  if (!currentRecord.value) return
  openApplyDialog('edit', currentRecord.value)
}

const handleDeleteCurrent = async () => {
  if (!currentRecord.value) return

  try {
    await ElMessageBox.confirm(`确认删除申请“${currentRecord.value.applyNo}”吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })

    await deleteApply(currentRecord.value.id)
    ElMessage({ message: '申请删除成功', type: 'success', plain: true })
    drawerVisible.value = false
    await loadApplies()
  } catch (error) {
    if (error === 'cancel') return
    ElMessage({
      message: error instanceof Error ? error.message : '申请删除失败',
      type: 'error',
      plain: true,
    })
  }
}

onMounted(() => {
  resetApplyForm()
  void loadApplies()
})
</script>

<template>
  <div class="apply">
    <!-- 页面头部 -->
    <header class="apply-header">
      <div class="apply-header__left">
        <h1>入驻申请</h1>
        <p>管理园区入驻申请，支持审核状态跟踪和申请流程管理。</p>
      </div>
      <div class="apply-header__actions">
        <button class="btn btn--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出数据' }}
        </button>
        <button v-if="hasPermission('apply:create')" class="btn btn--primary" @click="handleAdd">
          <el-icon :size="14"><Plus /></el-icon>
          新增申请
        </button>
      </div>
    </header>

    <!-- 主体内容区：左侧统计卡片 + 右侧看板 -->
    <div class="apply-content">
      <!-- 左侧统计卡片 -->
      <aside v-if="!summaryLoading && !summaryError" class="stats-panel">
        <div
          v-for="stat in stats"
          :key="stat.label"
          class="stat-card"
          :style="{ '--stat-color': stat.color }"
        >
          <div class="stat-card__bar"></div>
          <div class="stat-card__content">
            <div class="stat-card__value">{{ stat.value }}</div>
            <div class="stat-card__label">{{ stat.label }}</div>
          </div>
        </div>
      </aside>

      <!-- 右侧看板视图 -->
      <main class="kanban-board">
        <div
          v-for="column in kanbanColumns"
          :key="column.key"
          class="kanban-column"
        >
          <div class="kanban-column__header">
            <span class="kanban-column__title">{{ column.title }}</span>
            <span class="kanban-column__count" :style="{ backgroundColor: column.color + '20', color: column.color }">
              本页 {{ getRecordsByColumn(column.key).length }}
            </span>
          </div>
          <div class="kanban-column__body">
            <div
              v-for="record in getRecordsByColumn(column.key)"
              :key="record.id"
              class="kanban-card"
              :style="{ '--card-accent': column.color }"
              @click="handleViewDetail(record)"
            >
              <div class="kanban-card__header">
                <span class="kanban-card__name">{{ record.name }}</span>
                <span class="kanban-card__status" :style="{ color: column.color }">
                  {{ getStatusLabel(record.status) }}
                </span>
              </div>
              <div class="kanban-card__body">
                <div class="kanban-card__row">
                  <el-icon :size="14"><User /></el-icon>
                  <span>{{ record.contact }}</span>
                </div>
                <div class="kanban-card__row">
                  <el-icon :size="14"><Phone /></el-icon>
                  <span>{{ record.phone }}</span>
                </div>
                <div class="kanban-card__row">
                  <el-icon :size="14"><Calendar /></el-icon>
                  <span>{{ record.applyDate }}</span>
                </div>
                <div class="kanban-card__row">
                  <el-icon :size="14"><Document /></el-icon>
                  <span class="apply-no">{{ record.applyNo }}</span>
                </div>
              </div>
            </div>
            <div v-if="getRecordsByColumn(column.key).length === 0" class="kanban-empty">
              暂无数据
            </div>
          </div>
        </div>
      </main>
    </div>

    <!-- 详情抽屉 -->
    <el-drawer
      v-model="drawerVisible"
      :title="currentRecord?.name"
      size="400px"
      :before-close="() => drawerVisible = false"
    >
      <div v-if="currentRecord" class="detail-content">
        <div class="detail-section">
          <h4 class="detail-section__title">基本信息</h4>
          <div class="detail-row">
            <span class="detail-label">申请编号</span>
            <span class="detail-value apply-no">{{ currentRecord.applyNo }}</span>
          </div>
          <div class="detail-row">
            <span class="detail-label">企业名称</span>
            <span class="detail-value">{{ currentRecord.name }}</span>
          </div>
          <div class="detail-row">
            <span class="detail-label">联系人</span>
            <span class="detail-value">{{ currentRecord.contact }}</span>
          </div>
          <div class="detail-row">
            <span class="detail-label">联系电话</span>
            <span class="detail-value">{{ currentRecord.phone }}</span>
          </div>
          <div class="detail-row">
            <span class="detail-label">申请日期</span>
            <span class="detail-value">{{ currentRecord.applyDate }}</span>
          </div>
        </div>
        <div class="detail-section">
          <h4 class="detail-section__title">审核信息</h4>
          <div class="detail-row">
            <span class="detail-label">审核状态</span>
            <span
              class="detail-value status-badge"
              :style="{
                backgroundColor: getStatusColor(currentRecord.status) + '20',
                color: getStatusColor(currentRecord.status)
              }"
            >
              {{ getStatusLabel(currentRecord.status) }}
            </span>
          </div>
          <div v-if="currentRecord.status === 'rejected' && currentRecord.reason" class="detail-row">
            <span class="detail-label">拒绝原因</span>
            <span class="detail-value danger">{{ currentRecord.reason }}</span>
          </div>
        </div>
        <div class="detail-actions">
          <button class="btn btn--secondary" @click="drawerVisible = false">关闭</button>
          <button v-if="hasPermission('apply:update')" class="btn btn--secondary" @click="handleEditCurrent">编辑</button>
          <button v-if="hasPermission('apply:delete')" class="btn btn--danger" @click="handleDeleteCurrent">删除</button>
          <button
            v-if="hasPermission('apply:update') && (currentRecord.status === 'pending' || currentRecord.status === 'processing')"
            class="btn btn--secondary"
            @click="updateApplyStatus('processing')"
          >
            标记审核中
          </button>
          <button
            v-if="hasPermission('apply:update') && currentRecord.status !== 'approved'"
            class="btn btn--primary"
            @click="updateApplyStatus('approved')"
          >
            通过
          </button>
          <button
            v-if="hasPermission('apply:update') && currentRecord.status !== 'rejected'"
            class="btn btn--secondary"
            @click="updateApplyStatus('rejected')"
          >
            拒绝
          </button>
        </div>
      </div>
    </el-drawer>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增申请' : '编辑申请'"
      width="520px"
      destroy-on-close
    >
      <el-form label-width="88px">
        <el-form-item label="企业名称">
          <el-input v-model="applyForm.name" />
        </el-form-item>
        <el-form-item label="联系人">
          <el-input v-model="applyForm.contact" />
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="applyForm.phone" />
        </el-form-item>
        <el-form-item label="申请日期">
          <el-date-picker v-model="applyForm.applyDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="审核状态">
          <el-select v-model="applyForm.status" style="width: 100%">
            <el-option v-for="item in kanbanColumns" :key="item.key" :label="item.title" :value="item.key" />
          </el-select>
        </el-form-item>
        <el-form-item label="拒绝原因">
          <el-input v-model="applyForm.reason" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApply">保存</el-button>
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
.apply {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 12px;
  min-height: 0;
  box-sizing: border-box;
}

/* 页面头部 */
.apply-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

.apply-header__left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.apply-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.apply-header__actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

/* 主体内容区 */
.apply-content {
  display: flex;
  gap: 12px;
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

/* 左侧统计面板 */
.stats-panel {
  width: 180px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.stat-card {
  display: flex;
  background: var(--bg-card);
  border: 1px solid var(--border);
  border-radius: 12px;
  overflow: hidden;
  transition: all 0.2s var(--ease-out);
}

.stat-card:hover {
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  transform: translateY(-2px);
}

.stat-card__bar {
  width: 4px;
  background: var(--stat-color);
  flex-shrink: 0;
}

.stat-card__content {
  padding: 12px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.stat-card__value {
  font-size: 24px;
  font-weight: 700;
  color: var(--text-primary);
  line-height: 1.2;
}

.stat-card__label {
  font-size: 12px;
  color: var(--text-secondary);
  margin-top: 2px;
}

/* 右侧看板 */
.kanban-board {
  flex: 1;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  min-height: 0;
  overflow: hidden;
}

.kanban-column {
  display: flex;
  flex-direction: column;
  background: var(--bg-secondary);
  border-radius: 12px;
  overflow: hidden;
}

.kanban-column__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  background: var(--bg-card);
  border-bottom: 1px solid var(--border);
  flex-shrink: 0;
}

.kanban-column__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.kanban-column__count {
  padding: 2px 8px;
  border-radius: 10px;
  font-size: 11px;
  font-weight: 600;
}

.kanban-column__body {
  flex: 1;
  padding: 10px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

/* 看板卡片 */
.kanban-card {
  background: var(--bg-card);
  border: 1px solid var(--border);
  border-left: 3px solid var(--card-accent);
  border-radius: 10px;
  padding: 12px;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.kanban-card:hover {
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  transform: translateY(-2px);
  border-color: var(--card-accent);
}

.kanban-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.kanban-card__name {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.kanban-card__status {
  font-size: 10px;
  font-weight: 600;
  flex-shrink: 0;
  margin-left: 8px;
}

.kanban-card__body {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.kanban-card__row {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  color: var(--text-secondary);
}

.kanban-card__row .el-icon {
  color: var(--text-muted);
  flex-shrink: 0;
}

.apply-no {
  font-family: monospace;
  font-size: 10px;
}

.kanban-empty {
  text-align: center;
  padding: 24px 0;
  color: var(--text-muted);
  font-size: 12px;
}

/* 详情抽屉 */
.detail-content {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.detail-section {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.detail-section__title {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
  padding-bottom: 8px;
  border-bottom: 1px solid var(--border);
}

.detail-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.detail-label {
  font-size: 12px;
  color: var(--text-secondary);
}

.detail-value {
  font-size: 12px;
  color: var(--text-primary);
  font-weight: 500;
}

.detail-value.danger {
  color: var(--danger);
}

.status-badge {
  padding: 4px 10px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
}

.detail-actions {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--border);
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

.btn--danger {
  border: none;
  background: linear-gradient(135deg, #ef4444 0%, #dc2626 100%);
  color: #fff;
  box-shadow: 0 3px 10px rgba(239, 68, 68, 0.3);
}

.btn--danger:hover {
  box-shadow: 0 4px 14px rgba(239, 68, 68, 0.4);
}
</style>
