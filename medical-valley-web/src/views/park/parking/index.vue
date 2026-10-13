<script setup lang="ts">
import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Van,
  Plus,
  Search,
  Download,
  Edit,
  Delete,
} from '@element-plus/icons-vue'
import { getParkingList, type ParkingSpaceItem, createParking, updateParking, deleteParking } from '@/services/parking'
import { usePermission } from '@/composables/usePermission'
import { exportCsv, fetchAllPages } from '@/utils/exportCsv'

const { hasPermission } = usePermission()

const activeArea = ref('A')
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

const areas = ['A', 'B', 'C', 'D']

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
  reserved: '已预约',
}
const exporting = ref(false)
const handleExport = async () => {
  if (exporting.value) {
    return
  }
  exporting.value = true
  try {
    const all = await fetchAllPages(getParkingList, {
      keyword: searchQuery.value,
      area: activeArea.value,
    })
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

const loadParkingSpaces = async () => { await Promise.all([reload(), loadSummary()]) }

const handleSpaceClick = (space: ParkingSpaceItem) => {
  selectedSpace.value = space
  showDetailDialog.value = true
}

const openAddDialog = () => {
  isEditMode.value = false
  editForm.value = {
    spaceNo: '',
    location: '',
    areaCode: activeArea.value,
    plate: '',
    enterpriseId: null,
    ownerName: '',
    status: 'idle',
  }
  showEditDialog.value = true
}

const openEditDialog = (space: ParkingSpaceItem) => {
  isEditMode.value = true
  selectedSpace.value = space
  editForm.value = {
    spaceNo: space.spaceNo,
    location: space.location,
    areaCode: space.spaceNo.charAt(0),
    plate: space.plate === '-' ? '' : space.plate,
    enterpriseId: space.enterpriseId ?? null,
    ownerName: space.ownerName === '-' ? '' : space.ownerName,
    status: space.status,
  }
  showEditDialog.value = true
  showDetailDialog.value = false
}

const handleSubmit = async () => {
  try {
    if (isEditMode.value && selectedSpace.value) {
      await updateParking(selectedSpace.value.id, {
        ...editForm.value,
        plate: editForm.value.plate || undefined,
        // 编辑始终回传当前企业关联，避免后端把缺省值解释为解除关联
        enterpriseId: editForm.value.enterpriseId ?? undefined,
        ownerName: editForm.value.ownerName || undefined,
      })
      ElMessage({ message: '更新成功', type: 'success', plain: true })
    } else {
      await createParking({
        ...editForm.value,
        plate: editForm.value.plate || undefined,
        enterpriseId: editForm.value.enterpriseId ?? undefined,
        ownerName: editForm.value.ownerName || undefined,
      })
      ElMessage({ message: '创建成功', type: 'success', plain: true })
    }
    showEditDialog.value = false
    void loadParkingSpaces()
  } catch (error) {
    console.error(error)
    ElMessage({ message: (error as Error).message || '操作失败', type: 'error', plain: true })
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
  if (action === '新增车位') {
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
</script>

<template>
  <div class="parking">
    <!-- 页面头部 -->
    <header class="parking-header">
      <div class="parking-header__left">
        <h1>车位管理</h1>
        <p>管理园区停车场车位信息，实时监控车位使用状态。</p>
      </div>
      <div class="parking-header__actions">
        <button class="btn btn--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出数据' }}
        </button>
        <button v-if="hasPermission('parking:create')" class="btn btn--primary" @click="handleAction('新增车位')">
          <el-icon :size="14"><Plus /></el-icon>
          新增车位
        </button>
      </div>
    </header>

    <!-- 统计卡片 -->
    <p style="color: var(--text-secondary); font-size: 12px">以下统计为全部记录，不随列表筛选或翻页变化</p>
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
    >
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
          <span class="detail-label">关联企业</span>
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
          <button class="btn btn--secondary" @click="showDetailDialog = false">关闭</button>
          <button v-if="hasPermission('parking:delete')" class="btn btn--danger" @click="handleAction('删除', selectedSpace!)">
            <el-icon :size="14"><Delete /></el-icon>
            删除
          </button>
          <button v-if="hasPermission('parking:update')" class="btn btn--primary" @click="handleAction('编辑', selectedSpace!)">
            <el-icon :size="14"><Edit /></el-icon>
            编辑
          </button>
        </div>
      </template>
    </el-dialog>

    <!-- 编辑弹窗 -->
    <el-dialog
      v-model="showEditDialog"
      :title="isEditMode ? '编辑车位' : '新增车位'"
      width="500px"
    >
      <el-form ref="editFormRef" :model="editForm" label-width="100px">
        <el-form-item label="车位编号" required>
          <el-input v-model="editForm.spaceNo" placeholder="如 A001" />
        </el-form-item>
        <el-form-item label="位置" required>
          <el-input v-model="editForm.location" placeholder="如 A区-1层-001" />
        </el-form-item>
        <el-form-item label="区域" required>
          <el-select v-model="editForm.areaCode">
            <el-option v-for="area in areas" :key="area" :label="`${area}区`" :value="area" />
          </el-select>
        </el-form-item>
        <el-form-item label="车牌号">
          <el-input v-model="editForm.plate" placeholder="如 京A12345" />
        </el-form-item>
        <el-form-item label="车主姓名">
          <el-input v-model="editForm.ownerName" placeholder="车主姓名" />
        </el-form-item>
        <el-form-item label="状态" required>
          <el-select v-model="editForm.status">
            <el-option label="空闲" value="idle" />
            <el-option label="占用" value="occupied" />
            <el-option label="预留" value="reserved" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <button class="btn btn--secondary" @click="showEditDialog = false">取消</button>
        <button class="btn btn--primary" @click="handleSubmit">确定</button>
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
.parking {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 8px;
  min-height: 0;
  box-sizing: border-box;
}

/* 页面头部 */
.parking-header {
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

.parking-header__left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.parking-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.parking-header__actions {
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

.btn--danger {
  border: none;
  background: linear-gradient(135deg, #ef4444 0%, #dc2626 100%);
  color: #fff;
  box-shadow: 0 3px 10px rgba(239, 68, 68, 0.3);
}

.btn--danger:hover {
  box-shadow: 0 4px 14px rgba(239, 68, 68, 0.4);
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
  display: flex;
  align-items: center;
  gap: 12px;
}

.stat-card--blue .stat-card__icon { background: var(--accent-soft); color: var(--accent); }
.stat-card--green .stat-card__icon { background: var(--success-bg); color: var(--success); }
.stat-card--gray .stat-card__icon { background: var(--bg-secondary); color: var(--text-muted); }

.stat-card__icon {
  width: 44px;
  height: 44px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-card__content {
  flex: 1;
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

/* 仪表盘样式 */
.stat-card--gauge {
  flex-direction: column;
  align-items: center;
  padding: 10px;
}

.gauge-wrapper {
  position: relative;
  width: 80px;
  height: 50px;
}

.gauge {
  width: 100%;
  height: 100%;
}

.gauge-bg {
  stroke: var(--bg-secondary);
}

.gauge-fill {
  stroke: var(--success);
  transition: stroke-dasharray 0.5s ease;
}

.gauge-value {
  position: absolute;
  bottom: 0;
  left: 50%;
  transform: translateX(-50%);
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

/* 主体内容区 */
.main-content {
  flex: 1;
  display: grid;
  grid-template-columns: 1fr 320px;
  gap: 8px;
  min-height: 0;
}

/* 车位可视化面板 */
.visualization-panel {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
}

/* 区域标签 */
.area-tabs {
  display: flex;
  gap: 6px;
  margin-bottom: 8px;
}

.area-tab {
  padding: 6px 16px;
  border-radius: 8px;
  border: 1px solid var(--border);
  background: var(--bg-secondary);
  color: var(--text-secondary);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.area-tab:hover {
  border-color: var(--accent);
  color: var(--accent);
}

.area-tab.is-active {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
}

/* 车位网格 */
.parking-grid {
  flex: 1;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  align-content: start;
  overflow-y: auto;
  padding: 4px;
}

.parking-space {
  aspect-ratio: 1.2;
  border-radius: 8px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
  border: 2px solid transparent;
  gap: 2px;
  padding: 6px;
}

.parking-space:hover {
  transform: scale(1.02);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
}

.parking-space--occupied {
  background: var(--success);
  color: #fff;
}

.parking-space--idle {
  background: var(--bg-secondary);
  border-color: var(--border);
  color: var(--text-secondary);
}

.parking-space--reserved {
  background: var(--warning-bg);
  border-color: var(--warning);
  color: var(--warning);
}

.parking-space__no {
  font-size: 13px;
  font-weight: 600;
}

.parking-space__plate {
  font-size: 10px;
  opacity: 0.9;
}

/* 图例 */
.legend {
  display: flex;
  gap: 16px;
  justify-content: center;
  padding-top: 8px;
  border-top: 1px solid var(--border);
}

.legend-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--text-secondary);
}

.legend-dot {
  width: 12px;
  height: 12px;
  border-radius: 3px;
}

.legend-dot--occupied { background: var(--success); }
.legend-dot--idle { background: var(--bg-secondary); border: 1px solid var(--border); }
.legend-dot--reserved { background: var(--warning-bg); border: 1px solid var(--warning); }

/* 右侧车位列表 */
.list-panel {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
}

.list-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.list-header h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
}

.list-count {
  font-size: 12px;
  color: var(--text-secondary);
}

.list-search {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 10px;
  height: 32px;
  border-radius: 6px;
  background: var(--bg-secondary);
  color: var(--text-muted);
}

.list-search input {
  flex: 1;
  border: none;
  background: transparent;
  font-size: 12px;
  color: var(--text-primary);
  outline: none;
}

.list-search input::placeholder {
  color: var(--text-muted);
}

.space-list {
  flex: 1;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.space-item {
  padding: 10px;
  border-radius: 8px;
  background: var(--bg-secondary);
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.space-item:hover {
  background: var(--accent-soft);
}

.space-item.is-selected {
  background: var(--accent-soft);
  outline: 2px solid var(--accent);
}

.space-item__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 4px;
}

.space-item__no {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.space-item__status {
  font-size: 10px;
  padding: 2px 6px;
  border-radius: 4px;
  font-weight: 500;
}

.space-item__status--occupied {
  background: var(--success-bg);
  color: var(--success);
}

.space-item__status--idle {
  background: var(--bg-secondary);
  color: var(--text-muted);
}

.space-item__status--reserved {
  background: var(--warning-bg);
  color: var(--warning);
}

.space-item__info {
  font-size: 12px;
  color: var(--text-primary);
  margin-bottom: 2px;
}

.space-item__time {
  font-size: 11px;
  color: var(--text-muted);
  margin-top: 4px;
}

.text-muted {
  color: var(--text-muted);
}

/* 详情弹窗 */
.detail-content {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.detail-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--border);
}

.detail-row:last-child {
  border-bottom: none;
  padding-bottom: 0;
}

.detail-label {
  font-size: 13px;
  color: var(--text-secondary);
}

.detail-value {
  font-size: 13px;
  color: var(--text-primary);
  font-weight: 500;
}

.detail-actions {
  display: flex;
  gap: 8px;
  justify-content: flex-end;
}
</style>
