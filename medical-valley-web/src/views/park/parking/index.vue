<script setup lang="ts">
import {
  ElAlert,
  ElButton,
  ElCheckbox,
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

import { ref, computed, onMounted, watch } from 'vue'
import {
  Van,
  Plus,
  Search,
  Download,
  Edit,
  Delete,
} from '@element-plus/icons-vue'
import {
  getParkingList,
  getParkingAreaOptions,
  updateParkingEnterpriseAssignments,
  type ParkingSpaceItem,
  createParking,
  updateParking,
  deleteParking,
} from '@/services/parking'
import { getEnterpriseList, type EnterpriseItem } from '@/services/enterprise'
import { usePermission } from '@/composables/usePermission'
import { exportCsv } from '@/utils/exportCsv'
import { confirmAndFetchAllPages } from '@/utils/exportConfirmation'

const { hasPermission } = usePermission()

const activeArea = ref('')
const searchQuery = ref('')
const selectedSpace = ref<ParkingSpaceItem | null>(null)
const showDetailDialog = ref(false)
const showEditDialog = ref(false)
const isEditMode = ref(false)
const editForm = ref({
  spaceNo: '',
  location: '',
  areaCode: 'A',
  plate: '',
  enterpriseId: null as number | null,
  ownerName: '',
  status: 'idle',
})
const editFormRef = ref()
const areas = ref<string[]>([])
const selectedParkingIds = ref<number[]>([])
const enterpriseOptions = ref<Pick<EnterpriseItem, 'id' | 'name'>[]>([])
const enterpriseRequestSequence = ref(0)
const batchAssignVisible = ref(false)
const batchAssignEnterpriseId = ref<number>()
const batchAssignSaving = ref(false)

const { summary, loading: summaryLoading, error: summaryError, reload: loadSummary } = useListSummary('parking')
const { records: parkingSpaces, total, currentPage, pageSize, loading, error: listError, reload } =
  useServerList<ParkingSpaceItem>(getParkingList, () => ({ keyword: searchQuery.value, area: activeArea.value }), 20)

const totalSpaces = computed(() => summary.value.total)
const occupiedSpaces = computed(() => (summary.value.byStatus['occupied'] ?? 0))
const idleSpaces = computed(() => (summary.value.byStatus['idle'] ?? 0))
const usageRate = computed(() => (
  totalSpaces.value === 0 ? 0 : Math.round((occupiedSpaces.value / totalSpaces.value) * 100)
))

const areaSpaces = computed(() => parkingSpaces.value)

const filteredAreaSpaces = computed(() => parkingSpaces.value)

/** 导出当前筛选条件下的全部车位记录为 CSV */
const PARKING_STATUS_LABEL: Record<ParkingSpaceItem['status'], string> = {
  occupied: '已占用',
  idle: '空闲',
  reserved: '已预留',
}
const exporting = ref(false)
const handleExport = async () => {
  if (exporting.value) {
    return
  }
  exporting.value = true
  try {
    const filters = {
      keyword: searchQuery.value,
      area: activeArea.value,
    }
    const all = await confirmAndFetchAllPages(getParkingList, filters, {
      resource: '车位记录',
      scope: '当前车位列表筛选结果（关键词、停车区域）',
      sensitiveFields: '车牌号、车主姓名和所属企业',
    })
    if (all === null) return
    exportCsv(
      `车位列表_${new Date().toISOString().slice(0, 10)}.csv`,
      ['车位编号', '位置', '车牌号', '所属企业', '车主姓名', '状态', '进入时间'],
      all.map((item) => [
        item.spaceNo, item.location, item.plate, item.enterprise, item.ownerName,
        PARKING_STATUS_LABEL[item.status] ?? item.status, item.entryTime,
      ]),
    )
    ElMessage({ message: `已导出 ${all.length} 条车位记录`, type: 'success', plain: true })
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '导出失败', type: 'error', plain: true })
  } finally {
    exporting.value = false
  }
}

const loadAreaOptions = async () => {
  try {
    const options = await getParkingAreaOptions()
    areas.value = options
    if (!options.includes(activeArea.value)) activeArea.value = options[0] ?? ''
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '加载停车区域失败', type: 'error', plain: true })
  }
}

const loadParkingSpaces = async () => {
  await loadAreaOptions()
  await Promise.all([reload(), loadSummary()])
}

const loadEnterprises = async (keyword = '', current?: Pick<EnterpriseItem, 'id' | 'name'>) => {
  const sequence = ++enterpriseRequestSequence.value
  try {
    const result = await getEnterpriseList({ keyword, page: 1, pageSize: 30 })
    if (sequence !== enterpriseRequestSequence.value) return
    const options = result.records.map(({ id, name }) => ({ id, name }))
    if (current && !options.some((item) => item.id === current.id)) options.unshift(current)
    enterpriseOptions.value = options
  } catch (error) {
    if (sequence === enterpriseRequestSequence.value) {
      ElMessage({ message: error instanceof Error ? error.message : '加载企业列表失败', type: 'error', plain: true })
    }
  }
}

const handleSpaceClick = (space: ParkingSpaceItem) => {
  selectedSpace.value = space
  showDetailDialog.value = true
}

const openAddDialog = () => {
  isEditMode.value = false
  editForm.value = {
    spaceNo: '',
    location: '',
    areaCode: activeArea.value || areas.value[0] || '',
    plate: '',
    enterpriseId: null,
    ownerName: '',
    status: 'idle',
  }
  void loadEnterprises()
  showEditDialog.value = true
}

const openEditDialog = (space: ParkingSpaceItem) => {
  isEditMode.value = true
  selectedSpace.value = space
  editForm.value = {
    spaceNo: space.spaceNo,
    location: space.location,
    areaCode: space.areaCode,
    plate: space.plate === '-' ? '' : space.plate,
    enterpriseId: space.enterpriseId ?? null,
    ownerName: space.ownerName === '-' ? '' : space.ownerName,
    status: space.status,
  }
  const currentEnterprise = space.enterpriseId && space.enterprise !== '-'
    ? { id: space.enterpriseId, name: space.enterprise }
    : undefined
  if (currentEnterprise) enterpriseOptions.value = [currentEnterprise]
  void loadEnterprises(currentEnterprise?.name ?? '', currentEnterprise)
  showEditDialog.value = true
  showDetailDialog.value = false
}

const handleSubmit = async () => {
  if (!editForm.value.areaCode.trim()) {
    ElMessage({ message: '请选择或输入停车区域', type: 'warning', plain: true })
    return
  }
  try {
    if (isEditMode.value && selectedSpace.value) {
      await updateParking(selectedSpace.value.id, {
        ...editForm.value,
        plate: editForm.value.plate || undefined,
        enterpriseId: editForm.value.enterpriseId,
        ownerName: editForm.value.ownerName || undefined,
      })
      ElMessage({ message: '更新成功', type: 'success', plain: true })
    } else {
      await createParking({
        ...editForm.value,
        plate: editForm.value.plate || undefined,
        enterpriseId: editForm.value.enterpriseId,
        ownerName: editForm.value.ownerName || undefined,
      })
      ElMessage({ message: '创建成功', type: 'success', plain: true })
    }
    activeArea.value = editForm.value.areaCode
    showEditDialog.value = false
    void loadParkingSpaces()
  } catch (error) {
    console.error(error)
    ElMessage({ message: (error as Error).message || '操作失败', type: 'error', plain: true })
  }
}

const toggleParkingSelection = (id: number, checked: boolean) => {
  selectedParkingIds.value = checked
    ? [...new Set([...selectedParkingIds.value, id])]
    : selectedParkingIds.value.filter((selectedId) => selectedId !== id)
}

const openBatchAssignDialog = () => {
  if (selectedParkingIds.value.length === 0) return
  batchAssignEnterpriseId.value = undefined
  void loadEnterprises()
  batchAssignVisible.value = true
}

const submitBatchAssignment = async () => {
  if (batchAssignSaving.value || batchAssignEnterpriseId.value === undefined) {
    ElMessage({ message: '请选择企业，或选择解除关联', type: 'warning', plain: true })
    return
  }
  batchAssignSaving.value = true
  try {
    await updateParkingEnterpriseAssignments({
      ids: [...selectedParkingIds.value],
      enterpriseId: batchAssignEnterpriseId.value === 0 ? null : batchAssignEnterpriseId.value,
    })
    ElMessage({ message: `已更新 ${selectedParkingIds.value.length} 个车位`, type: 'success', plain: true })
    selectedParkingIds.value = []
    batchAssignVisible.value = false
    await loadParkingSpaces()
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '批量分配失败', type: 'error', plain: true })
  } finally {
    batchAssignSaving.value = false
  }
}

const handleDelete = async (space: ParkingSpaceItem) => {
  try {
    await ElMessageBox.confirm(`确认删除车位“${space.spaceNo}”吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })

    await deleteParking(space.id)
    ElMessage({ message: '删除成功', type: 'success', plain: true })
    showDetailDialog.value = false
    void loadParkingSpaces()
  } catch (error) {
    if (error === 'cancel') {
      return
    }
    console.error(error)
    ElMessage({ message: (error as Error).message || '删除失败', type: 'error', plain: true })
  }
}

const handleAction = (action: string, row?: ParkingSpaceItem) => {
  if (action === '添加车位') {
    openAddDialog()
  } else if (action === '编辑' && row) {
    openEditDialog(row)
  } else if (action === '删除' && row) {
    void handleDelete(row)
  } else if (row) {
    ElMessage({ message: `${action} - ${row.spaceNo}`, type: 'info', plain: true })
  } else {
    ElMessage({ message: action, type: 'info', plain: true })
  }
}

onMounted(() => {
  void loadParkingSpaces()
})

watch([activeArea, searchQuery], () => {
  selectedParkingIds.value = []
})
</script>

<template>
  <div class="parking">
    <!-- 页面头部 -->
    <header class="parking-header">
      <div class="parking-header__left">
        <h1>车位管理</h1>
        <p>查看车位，登记车辆信息</p>
      </div>
      <div class="parking-header__actions">
        <button class="btn park-button--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出列表' }}
        </button>
        <button
          v-if="hasPermission('parking:assign')"
          class="btn park-button--secondary"
          :disabled="selectedParkingIds.length === 0"
          @click="openBatchAssignDialog"
        >
          批量关联<span v-if="selectedParkingIds.length">（{{ selectedParkingIds.length }}）</span>
        </button>
        <button v-if="hasPermission('parking:create')" class="btn park-button--primary" @click="handleAction('添加车位')">
          <el-icon :size="14"><Plus /></el-icon>
          添加车位
        </button>
      </div>
    </header>

    <!-- 统计卡片 -->
    <p style="color: var(--text-secondary); font-size: 12px">统计包含全部记录，不受筛选影响</p>
    <section v-if="!summaryLoading && !summaryError" class="stats-row">
      <div class="stat-card stat-card--blue">
        <div class="stat-card__icon">
          <el-icon :size="20"><Van /></el-icon>
        </div>
        <div class="stat-card__content">
          <div class="stat-card__value">{{ totalSpaces }}</div>
          <div class="stat-card__label">总车位</div>
        </div>
      </div>

      <div class="stat-card stat-card--green">
        <div class="stat-card__icon">
          <el-icon :size="20"><Van /></el-icon>
        </div>
        <div class="stat-card__content">
          <div class="stat-card__value">{{ occupiedSpaces }}</div>
          <div class="stat-card__label">已占用</div>
        </div>
      </div>

      <div class="stat-card stat-card--gray">
        <div class="stat-card__icon">
          <el-icon :size="20"><Van /></el-icon>
        </div>
        <div class="stat-card__content">
          <div class="stat-card__value">{{ idleSpaces }}</div>
          <div class="stat-card__label">空余车位</div>
        </div>
      </div>

      <div class="stat-card stat-card--gauge">
        <div class="gauge-wrapper">
          <svg class="gauge" viewBox="0 0 100 60">
            <path class="gauge-bg" d="M10 55 A 40 40 0 0 1 90 55" fill="none" stroke-width="8" stroke-linecap="round"/>
            <path class="gauge-fill" d="M10 55 A 40 40 0 0 1 90 55" fill="none" stroke-width="8" stroke-linecap="round"
              :stroke-dasharray="`${usageRate * 1.26} 126`"/>
          </svg>
          <div class="gauge-value">{{ usageRate }}%</div>
        </div>
        <div class="stat-card__label">使用率</div>
      </div>
    </section>

    <!-- 主体内容区 -->
    <section class="main-content">
      <!-- 左侧车位可视化 -->
      <div class="visualization-panel">
        <!-- 区域标签 -->
        <div class="area-tabs">
          <button
            v-for="area in areas"
            :key="area"
            class="area-tab"
            :class="{ 'is-active': activeArea === area }"
            @click="activeArea = area"
          >
            {{ area }}区
          </button>
        </div>

        <!-- 车位网格 -->
        <div class="parking-grid">
          <div
            v-for="space in areaSpaces"
            :key="space.id"
            class="parking-space"
            :class="`parking-space--${space.status}`"
            @click="handleSpaceClick(space)"
          >
            <span class="parking-space__no">{{ space.spaceNo }}</span>
            <span v-if="space.status === 'occupied'" class="parking-space__plate">{{ space.plate }}</span>
          </div>
        </div>

        <!-- 图例 -->
        <div class="legend">
          <div class="legend-item">
            <span class="legend-dot legend-dot--occupied"></span>
            <span>占用</span>
          </div>
          <div class="legend-item">
            <span class="legend-dot legend-dot--idle"></span>
            <span>空闲</span>
          </div>
          <div class="legend-item">
            <span class="legend-dot legend-dot--reserved"></span>
            <span>预留</span>
          </div>
        </div>
      </div>

      <!-- 右侧车位列表 -->
      <div class="list-panel">
        <div class="list-header">
          <h3>{{ activeArea }}区车位列表</h3>
          <span class="list-count">共 {{ total }} 个车位（当前页 {{ filteredAreaSpaces.length }} 个）</span>
        </div>

        <div class="list-search">
          <el-icon :size="14"><Search /></el-icon>
          <input
            v-model="searchQuery"
            type="text"
            placeholder="搜索车牌号、车主..."
          />
        </div>

        <div class="space-list">
          <div
            v-for="space in filteredAreaSpaces"
            :key="space.id"
            class="space-item"
            :class="{ 'is-selected': selectedSpace?.id === space.id }"
            @click="handleSpaceClick(space)"
          >
            <div class="space-item__header">
              <span class="space-item__no">{{ space.spaceNo }}</span>
              <span class="space-item__status" :class="`space-item__status--${space.status}`">
                {{ space.status === 'occupied' ? '占用' : space.status === 'idle' ? '空闲' : '预留' }}
              </span>
              <el-checkbox
                v-if="hasPermission('parking:assign')"
                :model-value="selectedParkingIds.includes(space.id)"
                aria-label="选择车位用于批量关联"
                @click.stop
                @change="checked => toggleParkingSelection(space.id, checked === true)"
              />
            </div>
            <div class="space-item__info">
              <span v-if="space.plate !== '-'">{{ space.plate }}</span>
              <span v-else class="text-muted">--</span>
            </div>
            <div class="space-item__info">
              <span v-if="space.ownerName !== '-'">{{ space.ownerName }}</span>
              <span v-else class="text-muted">--</span>
            </div>
            <div class="space-item__time" v-if="space.entryTime !== '-'">
              {{ space.entryTime }}
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- 详情弹窗 -->
    <el-dialog
      v-model="showDetailDialog"
      :title="selectedSpace?.spaceNo + ' 车位详情'"
      width="400px"
      class="detail-dialog"
     align-center append-to-body>
      <div class="detail-content" v-if="selectedSpace">
        <div class="detail-row">
          <span class="detail-label">车位编号</span>
          <span class="detail-value">{{ selectedSpace.spaceNo }}</span>
        </div>
        <div class="detail-row">
          <span class="detail-label">位置</span>
          <span class="detail-value">{{ selectedSpace.location }}</span>
        </div>
        <div class="detail-row">
          <span class="detail-label">车牌号</span>
          <span class="detail-value" :class="{ 'text-muted': selectedSpace.plate === '-' }">
            {{ selectedSpace.plate }}
          </span>
        </div>
        <div class="detail-row">
          <span class="detail-label">所属企业</span>
          <span class="detail-value" :class="{ 'text-muted': selectedSpace.enterprise === '-' }">
            {{ selectedSpace.enterprise }}
          </span>
        </div>
        <div class="detail-row">
          <span class="detail-label">车主姓名</span>
          <span class="detail-value" :class="{ 'text-muted': selectedSpace.ownerName === '-' }">
            {{ selectedSpace.ownerName }}
          </span>
        </div>
        <div class="detail-row">
          <span class="detail-label">入场时间</span>
          <span class="detail-value" :class="{ 'text-muted': selectedSpace.entryTime === '-' }">
            {{ selectedSpace.entryTime }}
          </span>
        </div>
      </div>
      <template #footer>
        <div class="detail-actions">
          <button class="btn park-button--secondary" @click="showDetailDialog = false">关闭</button>
          <button v-if="hasPermission('parking:delete')" class="btn btn--danger" @click="handleAction('删除', selectedSpace!)">
            <el-icon :size="14"><Delete /></el-icon>
            删除
          </button>
          <button v-if="hasPermission('parking:update')" class="btn park-button--primary" @click="handleAction('编辑', selectedSpace!)">
            <el-icon :size="14"><Edit /></el-icon>
            编辑
          </button>
        </div>
      </template>
    </el-dialog>

    <!-- 编辑弹窗 -->
    <el-dialog
      v-model="showEditDialog"
      :title="isEditMode ? '编辑车位' : '添加车位'"
      width="500px"
     align-center append-to-body>
      <el-form ref="editFormRef" :model="editForm" label-position="top">
        <el-form-item label="车位编号" required label-position="top">
          <el-input v-model="editForm.spaceNo" placeholder="如 A001" />
        </el-form-item>
        <el-form-item label="位置" required label-position="top">
          <el-input v-model="editForm.location" placeholder="如 A区-1层-001" />
        </el-form-item>
        <el-form-item label="区域" required label-position="top">
          <el-select v-model="editForm.areaCode" filterable allow-create default-first-option placeholder="选择或输入区域编码">
            <el-option v-for="area in areas" :key="area" :label="`${area}区`" :value="area" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="hasPermission('parking:assign')" label="所属企业" label-position="top">
          <el-select
            v-model="editForm.enterpriseId"
            filterable
            remote
            clearable
            :remote-method="loadEnterprises"
            placeholder="搜索企业；留空表示未关联"
            style="width: 100%"
          >
            <el-option v-for="enterprise in enterpriseOptions" :key="enterprise.id" :label="enterprise.name" :value="enterprise.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="车牌号" label-position="top">
          <el-input v-model="editForm.plate" placeholder="如 京A12345" />
        </el-form-item>
        <el-form-item label="车主姓名" label-position="top">
          <el-input v-model="editForm.ownerName" placeholder="车主姓名" />
        </el-form-item>
        <el-form-item label="状态" required label-position="top">
          <el-select v-model="editForm.status">
            <el-option label="空闲" value="idle" />
            <el-option label="占用" value="occupied" />
            <el-option label="预留" value="reserved" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <button class="btn park-button--secondary" @click="showEditDialog = false">取消</button>
        <button class="btn park-button--primary" @click="handleSubmit">保存车位</button>
      </template>
    </el-dialog>
    <el-dialog v-model="batchAssignVisible" title="批量关联" width="460px" align-center append-to-body>
      <p>已选择 {{ selectedParkingIds.length }} 个车位。管理员请设置所属企业，或选择“解除关联”。</p>
      <el-select
        v-model="batchAssignEnterpriseId"
        filterable
        remote
        :remote-method="loadEnterprises"
        placeholder="搜索并选择企业"
        style="width: 100%"
      >
        <el-option label="解除关联" :value="0" />
        <el-option v-for="enterprise in enterpriseOptions" :key="enterprise.id" :label="enterprise.name" :value="enterprise.id" />
      </el-select>
      <template #footer>
        <el-button :disabled="batchAssignSaving" @click="batchAssignVisible = false">取消</el-button>
        <el-button type="primary" :loading="batchAssignSaving" @click="submitBatchAssignment">保存关联</el-button>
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
