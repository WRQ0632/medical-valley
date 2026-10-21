<script setup lang="ts">
import {
  ElAlert,
  ElButton,
  ElDatePicker,
  ElDialog,
  ElDrawer,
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

import { ref, computed, onMounted, reactive } from 'vue'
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
  downloadApplyMaterialAdmin,
  listApplyMaterialsAdmin,
  type ApplyItem,
  type ApplyMaterialItem,
  type ApplyPayload,
} from '@/services/apply'
import { usePermission } from '@/composables/usePermission'
import { getDictLabel } from '@/services/dict'
import { exportCsv } from '@/utils/exportCsv'
import { confirmAndFetchAllPages } from '@/utils/exportConfirmation'
import { getLocalToday } from '@/utils/date'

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
  void loadMaterials(record.id)
}

// ==================== 申请材料 ====================

const materials = ref<ApplyMaterialItem[]>([])
const materialsLoading = ref(false)
const materialsError = ref('')
const downloadingMaterialId = ref<number | null>(null)
let materialsSequence = 0

/** 进入详情时加载申请材料；失败行内提示，不阻塞详情展示 */
const loadMaterials = async (id: number) => {
  const sequence = ++materialsSequence
  materials.value = []
  materialsError.value = ''
  materialsLoading.value = true
  try {
    const result = await listApplyMaterialsAdmin(id)
    if (sequence === materialsSequence) materials.value = result
  } catch (error) {
    if (sequence === materialsSequence) materialsError.value = error instanceof Error ? error.message : '材料加载失败'
  } finally {
    if (sequence === materialsSequence) materialsLoading.value = false
  }
}

const downloadMaterial = async (material: ApplyMaterialItem) => {
  if (!currentRecord.value || downloadingMaterialId.value !== null) return
  const applyId = currentRecord.value.id
  downloadingMaterialId.value = material.id
  materialsError.value = ''
  try { await downloadApplyMaterialAdmin(applyId, material) }
  catch (error) {
    if (currentRecord.value?.id === applyId) materialsError.value = error instanceof Error ? error.message : '材料下载失败'
  } finally { downloadingMaterialId.value = null }
}

/** 格式化文件大小展示 */
const formatMaterialSize = (bytes: number) => {
  if (bytes < 1024) {
    return `${bytes} B`
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`
  }
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

const resetApplyForm = () => {
  applyForm.name = ''
  applyForm.contact = ''
  applyForm.phone = ''
  applyForm.applyDate = getLocalToday()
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
    const all = await confirmAndFetchAllPages(getApplyList, {}, {
      resource: '入驻申请',
      scope: '全部入驻申请记录',
      sensitiveFields: '企业/申请人名称、联系人、联系电话、申请理由和拒绝原因',
    })
    if (all === null) return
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
      const { value } = await ElMessageBox.prompt('通过后，账号可查看所属企业数据。管理员请核实企业身份及联系人授权，并填写 1～255 字核验依据。', '身份核验', { confirmButtonText: '通过申请', cancelButtonText: '取消', inputType: 'textarea', inputValidator: (value: string) => value.trim().length > 0 && value.trim().length <= 255 || '请填写 1～255 字核验依据' })
      applyForm.reason = value.trim()
    } catch { return }
  }
  submitting.value = true

  try {
    if (dialogMode.value === 'create') {
      await createApply({ ...applyForm })
      ElMessage({ message: '申请已添加', type: 'success', plain: true })
    } else if (currentRecord.value) {
      await updateApply(currentRecord.value.id, { ...applyForm })
      ElMessage({ message: '申请已保存', type: 'success', plain: true })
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
      const { value } = await ElMessageBox.prompt('通过后，账号可查看所属企业数据。管理员请核实企业身份及联系人授权，并填写 1～255 字核验依据。', '身份核验', { confirmButtonText: '通过申请', cancelButtonText: '取消', inputType: 'textarea', inputValidator: (value: string) => value.trim().length > 0 && value.trim().length <= 255 || '请填写 1～255 字核验依据' })
      reason = value.trim()
    } catch { return }
  }
  if (status === 'rejected') {
    try {
      const { value } = await ElMessageBox.prompt('拒绝后，原因将展示给申请企业。管理员请填写 1～255 字拒绝原因。', '拒绝申请', { confirmButtonText: '拒绝申请', cancelButtonText: '取消', inputType: 'textarea', inputValidator: (value: string) => value.trim().length > 0 && value.trim().length <= 255 || '请填写 1～255 字拒绝原因' })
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
    ElMessage({ message: '申请已删除', type: 'success', plain: true })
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
        <p>查看申请，记录审核结果</p>
      </div>
      <div class="apply-header__actions">
        <button class="btn park-button--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出列表' }}
        </button>
        <button v-if="hasPermission('apply:create')" class="btn park-button--primary" @click="handleAdd">
          <el-icon :size="14"><Plus /></el-icon>
          添加申请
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
      append-to-body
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
        <!-- 申请材料：无材料不渲染该区；加载失败行内提示不阻塞详情 -->
        <div v-if="materials.length > 0 || materialsLoading || materialsError" class="detail-section">
          <h4 class="detail-section__title">材料</h4>
          <p v-if="materialsLoading" class="material-hint">材料加载中...</p>
          <p v-if="materialsError" class="material-hint material-hint--error">{{ materialsError }}</p>
          <div v-for="material in materials" :key="material.id" class="detail-row">
            <span class="detail-label material-name" :title="material.fileName">{{ material.fileName }}</span>
            <button
              type="button"
              class="detail-value material-download"
              :disabled="downloadingMaterialId !== null"
              @click="downloadMaterial(material)"
            >
              {{ downloadingMaterialId === material.id ? '下载中…' : `下载（${formatMaterialSize(material.sizeBytes)}）` }}
            </button>
          </div>
        </div>
        <div class="detail-actions">
          <button class="btn park-button--secondary" @click="drawerVisible = false">关闭</button>
          <button v-if="hasPermission('apply:update')" class="btn park-button--secondary" @click="handleEditCurrent">编辑</button>
          <button v-if="hasPermission('apply:delete')" class="btn btn--danger" @click="handleDeleteCurrent">删除</button>
          <button
            v-if="hasPermission('apply:update') && (currentRecord.status === 'pending' || currentRecord.status === 'processing')"
            class="btn park-button--secondary"
            @click="updateApplyStatus('processing')"
          >
            开始审核
          </button>
          <button
            v-if="hasPermission('apply:update') && currentRecord.status !== 'approved'"
            class="btn park-button--primary"
            @click="updateApplyStatus('approved')"
          >
            通过申请
          </button>
          <button
            v-if="hasPermission('apply:update') && currentRecord.status !== 'rejected'"
            class="btn park-button--secondary"
            @click="updateApplyStatus('rejected')"
          >
            拒绝申请
          </button>
        </div>
      </div>
    </el-drawer>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '添加申请' : '编辑申请'"
      width="520px"
      destroy-on-close
     align-center append-to-body>
      <el-form label-position="top" class="dialog-form-grid">
        <el-form-item label="企业名称" label-position="top">
          <el-input v-model="applyForm.name" />
        </el-form-item>
        <el-form-item label="联系人" label-position="top">
          <el-input v-model="applyForm.contact" />
        </el-form-item>
        <el-form-item label="联系电话" label-position="top">
          <el-input v-model="applyForm.phone" />
        </el-form-item>
        <el-form-item label="申请日期" label-position="top">
          <el-date-picker v-model="applyForm.applyDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="审核状态" label-position="top">
          <el-select v-model="applyForm.status" style="width: 100%">
            <el-option v-for="item in kanbanColumns" :key="item.key" :label="item.title" :value="item.key" />
          </el-select>
        </el-form-item>
        <el-form-item label="拒绝原因" label-position="top">
          <el-input v-model="applyForm.reason" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApply">保存</el-button>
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
