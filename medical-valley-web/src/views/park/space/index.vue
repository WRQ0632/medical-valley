<script setup lang="ts">
import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { ref, computed, onMounted, reactive } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  OfficeBuilding,
  Location,
  Plus,
  Search,
  Download,
  Edit,
  Delete,
  View,
  Close,
} from '@element-plus/icons-vue'
import { createSpace, deleteSpace, getSpaceList, updateSpace, type SpaceItem, type SpacePayload } from '@/services/space'
import { getDictLabel } from '@/services/dict'
import { exportCsv, fetchAllPages } from '@/utils/exportCsv'
import { getEnterpriseList, type EnterpriseItem } from '@/services/enterprise'
import { usePermission } from '@/composables/usePermission'

const { hasPermission } = usePermission()

const searchQuery = ref('')
const activeBuilding = ref('A栋')
const selectedSpace = ref<SpaceItem | null>(null)
const showDetail = ref(false)
const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const submitting = ref(false)
const enterpriseOptions = ref<EnterpriseItem[]>([])
const spaceForm = reactive<SpacePayload>({
  code: '',
  name: '',
  location: '',
  building: 'A栋',
  floor: 1,
  area: 100,
  capacity: 20,
  status: 'available',
  enterpriseId: null,
})

const buildings = ['A栋', 'B栋', '综合楼']


const { summary, loading: summaryLoading, error: summaryError, reload: loadSummary } = useListSummary('space')
const { records: spaces, total, currentPage, pageSize, loading, error: listError, reload } =
  useServerList<SpaceItem>(getSpaceList, () => ({ keyword: searchQuery.value, building: activeBuilding.value }), 20)

const stats = computed(() => {
  const total = summary.value.total
  const available = (summary.value.byStatus['available'] ?? 0)
  const inUse = (summary.value.byStatus['in-use'] ?? 0)
  const reserved = (summary.value.byStatus['reserved'] ?? 0)
  const usageRate = total === 0 ? 0 : Math.round(((inUse + reserved) / total) * 100)
  return [
    { label: '场地总数', value: total, color: 'var(--accent)' },
    { label: '可用场地', value: available, color: 'var(--success)' },
    { label: '使用率', value: `${usageRate}%`, color: 'var(--warning)' },
    { label: '预订中', value: reserved, color: 'var(--orange)' },
  ]
})

const filteredSpaces = computed(() => spaces.value)

const gridSpaces = computed(() => {
  const buildingSpaces = spaces.value.filter(s => s.building === activeBuilding.value)
  const floors = [...new Set(buildingSpaces.map(s => s.floor))].sort((a, b) => b - a)
  return { spaces: buildingSpaces, floors }
})

const getStatusLabel = (status: SpaceItem['status']) => {
  return getDictLabel('space_status', status)
}

/** 导出当前筛选条件下的全部场地记录为 CSV */
const exporting = ref(false)
const handleExport = async () => {
  if (exporting.value) {
    return
  }
  exporting.value = true
  try {
    const all = await fetchAllPages(getSpaceList, {
      keyword: searchQuery.value,
      building: activeBuilding.value,
    })
    exportCsv(
      `场地列表_${new Date().toISOString().slice(0, 10)}.csv`,
      ['场地编号', '场地名称', '所在位置', '所属楼宇', '楼层', '面积（㎡）', '可容纳人数', '状态', '所属企业'],
      all.map((item) => [
        item.code, item.name, item.location, item.building, item.floor, item.area,
        item.capacity, getStatusLabel(item.status), item.enterprise ?? '',
      ]),
    )
    ElMessage({ message: `已导出 ${all.length} 条场地记录`, type: 'success', plain: true })
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '导出失败', type: 'error', plain: true })
  } finally {
    exporting.value = false
  }
}

const loadSpaces = async () => { await Promise.all([reload(), loadSummary()]) }

let enterpriseRequest = 0
const loadEnterprises = async (keyword = '') => {
  const request = ++enterpriseRequest
  try {
    const data = await getEnterpriseList({ keyword, page: 1, pageSize: 30 })
    if (request !== enterpriseRequest) return
    enterpriseOptions.value = data.records
  } catch (error) {
    console.error(error)
  }
}

const handleSpaceClick = (space: SpaceItem) => {
  selectedSpace.value = space
  showDetail.value = true
}

const closeDetail = () => {
  showDetail.value = false
  selectedSpace.value = null
}

const resetSpaceForm = () => {
  spaceForm.code = ''
  spaceForm.name = ''
  spaceForm.location = ''
  spaceForm.building = activeBuilding.value
  spaceForm.floor = 1
  spaceForm.area = 100
  spaceForm.capacity = 20
  spaceForm.status = 'available'
  spaceForm.enterpriseId = null
}

let dialogRequest = 0
const openSpaceDialog = async (mode: 'create' | 'edit', row?: SpaceItem) => {
  const request = ++dialogRequest
  if (row?.enterprise) await loadEnterprises(row.enterprise)
  if (request !== dialogRequest) return
  dialogMode.value = mode
  if (!row) {
    resetSpaceForm()
  } else {
    spaceForm.code = row.code
    spaceForm.name = row.name
    spaceForm.location = row.location
    spaceForm.building = row.building
    spaceForm.floor = row.floor
    spaceForm.area = row.area
    spaceForm.capacity = row.capacity
    spaceForm.status = row.status
    spaceForm.enterpriseId = enterpriseOptions.value.find((item) => item.name === row.enterprise)?.id ?? null
    selectedSpace.value = row
  }
  dialogVisible.value = true
}

const submitSpace = async () => {
  if (!spaceForm.code.trim() || !spaceForm.name.trim() || !spaceForm.location.trim()) {
    ElMessage({ message: '场地编号、名称和位置不能为空', type: 'warning', plain: true })
    return
  }

  submitting.value = true
  try {
    const payload = {
      ...spaceForm,
      enterpriseId: spaceForm.status === 'reserved' || spaceForm.status === 'in-use' ? spaceForm.enterpriseId : null,
    }

    if (dialogMode.value === 'create') {
      await createSpace(payload)
      ElMessage({ message: '场地创建成功', type: 'success', plain: true })
    } else if (selectedSpace.value) {
      await updateSpace(selectedSpace.value.id, payload)
      ElMessage({ message: '场地更新成功', type: 'success', plain: true })
    }

    dialogVisible.value = false
    await loadSpaces()
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '场地保存失败', type: 'error', plain: true })
  } finally {
    submitting.value = false
  }
}

const handleAction = async (action: string, row?: SpaceItem) => {
  if (action === '新增场地') {
    openSpaceDialog('create')
    return
  }
  if (!row) return
  if (action === '查看') {
    handleSpaceClick(row)
    return
  }
  if (action === '编辑') {
    openSpaceDialog('edit', row)
    return
  }
  if (action === '预约') {
    if (!row) return
    openSpaceDialog('edit', row)
    spaceForm.status = 'reserved'
    return
  }
  if (action === '删除') {
    try {
      await ElMessageBox.confirm(`确认删除场地“${row.code}”吗？`, '删除确认', {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
      })
      await deleteSpace(row.id)
      ElMessage({ message: '场地删除成功', type: 'success', plain: true })
      closeDetail()
      await loadSpaces()
    } catch (error) {
      if (error === 'cancel') return
      ElMessage({ message: error instanceof Error ? error.message : '场地删除失败', type: 'error', plain: true })
    }
  }
}

onMounted(() => {
  resetSpaceForm()
  void loadEnterprises()
  void loadSpaces()
})
</script>

<template>
  <div class="space-page">
    <!-- 页面头部 -->
    <header class="page-header">
      <div class="header-left">
        <h1>场地管理</h1>
        <p>管理园区场地资源，支持场地预约、状态跟踪和分配管理。</p>
      </div>
      <div class="header-actions">
        <button class="btn btn--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出数据' }}
        </button>
        <button v-if="hasPermission('space:create')" class="btn btn--primary" @click="handleAction('新增场地')">
          <el-icon :size="14"><Plus /></el-icon>
          新增场地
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
        :style="{ '--stat-color': stat.color }"
      >
        <div class="stat-card__value">{{ stat.value }}</div>
        <div class="stat-card__label">{{ stat.label }}</div>
      </div>
    </section>

    <!-- 主内容区 -->
    <div class="main-content">
      <!-- 左侧：楼层选择 + 场地网格 -->
      <aside class="left-panel">
        <!-- 楼层选择器 -->
        <div class="building-tabs">
          <button
            v-for="building in buildings"
            :key="building"
            class="building-tab"
            :class="{ 'is-active': activeBuilding === building }"
            @click="activeBuilding = building"
          >
            {{ building }}
          </button>
        </div>

        <!-- 场地网格可视化 -->
        <div class="space-grid-container">
          <div class="floor-section" v-for="floor in gridSpaces.floors" :key="floor">
            <div class="floor-label">{{ floor }}层</div>
            <div class="space-grid">
              <div
                v-for="space in gridSpaces.spaces.filter(s => s.floor === floor)"
                :key="space.id"
                class="space-cell"
                :class="`space-cell--${space.status}`"
                @click="handleSpaceClick(space)"
                :title="`${space.name} - ${getStatusLabel(space.status)}`"
              >
                <span class="space-cell__code">{{ space.code }}</span>
                <span class="space-cell__name">{{ space.name.replace(space.building, '').replace('栋', '') }}</span>
                <span class="space-cell__area">{{ space.area }}m²</span>
              </div>
            </div>
          </div>

          <!-- 图例 -->
          <div class="legend">
            <div class="legend-item">
              <span class="legend-dot legend-dot--available"></span>
              <span>可用</span>
            </div>
            <div class="legend-item">
              <span class="legend-dot legend-dot--reserved"></span>
              <span>预订中</span>
            </div>
            <div class="legend-item">
              <span class="legend-dot legend-dot--in-use"></span>
              <span>使用中</span>
            </div>
            <div class="legend-item">
              <span class="legend-dot legend-dot--maintenance"></span>
              <span>维护中</span>
            </div>
          </div>
        </div>
      </aside>

      <!-- 右侧：场地列表/详情 -->
      <main class="right-panel">
        <!-- 搜索框 -->
        <div class="search-bar">
          <div class="search-box">
            <el-icon :size="16"><Search /></el-icon>
            <input
              v-model="searchQuery"
              type="text"
              placeholder="搜索场地名称、编号..."
            />
          </div>
        </div>

        <!-- 场地详情 -->
        <div v-if="showDetail && selectedSpace" class="space-detail">
          <div class="detail-header">
            <h3>场地详情</h3>
            <button class="close-btn" @click="closeDetail">
              <el-icon :size="16"><Close /></el-icon>
            </button>
          </div>
          <div class="detail-body">
            <div class="detail-row">
              <span class="detail-label">场地编号</span>
              <span class="detail-value code">{{ selectedSpace.code }}</span>
            </div>
            <div class="detail-row">
              <span class="detail-label">场地名称</span>
              <span class="detail-value">{{ selectedSpace.name }}</span>
            </div>
            <div class="detail-row">
              <span class="detail-label">位置</span>
              <span class="detail-value">{{ selectedSpace.location }}</span>
            </div>
            <div class="detail-row">
              <span class="detail-label">面积</span>
              <span class="detail-value">{{ selectedSpace.area }} m²</span>
            </div>
            <div class="detail-row">
              <span class="detail-label">容纳人数</span>
              <span class="detail-value">{{ selectedSpace.capacity }} 人</span>
            </div>
            <div class="detail-row">
              <span class="detail-label">状态</span>
              <span class="status-tag" :class="`status-tag--${selectedSpace.status}`">
                {{ getStatusLabel(selectedSpace.status) }}
              </span>
            </div>
            <div class="detail-row" v-if="selectedSpace.enterprise">
              <span class="detail-label">关联企业</span>
              <span class="detail-value enterprise">
                <el-icon :size="14"><OfficeBuilding /></el-icon>
                {{ selectedSpace.enterprise }}
              </span>
            </div>
          </div>
          <div class="detail-actions">
            <button v-if="hasPermission('space:update')" class="btn btn--secondary" @click="handleAction('编辑', selectedSpace)">
              <el-icon :size="14"><Edit /></el-icon>
              编辑
            </button>
            <button v-if="hasPermission('space:allocate')" class="btn btn--primary" @click="handleAction('预约', selectedSpace)">
              标记预留
            </button>
          </div>
        </div>

        <!-- 场地列表表格 -->
        <div class="table-container">
          <table class="data-table">
            <thead>
              <tr>
                <th>场地编号</th>
                <th>场地名称</th>
                <th>楼层</th>
                <th>面积(m²)</th>
                <th>容纳人数</th>
                <th>状态</th>
                <th>关联企业</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="item in filteredSpaces"
                :key="item.id"
                :class="{ 'is-selected': selectedSpace?.id === item.id }"
                @click="handleSpaceClick(item)"
              >
                <td>
                  <span class="space-code">{{ item.code }}</span>
                </td>
                <td>
                  <div class="space-name">
                    <span class="space-icon">
                      <el-icon :size="14"><Location /></el-icon>
                    </span>
                    {{ item.name }}
                  </div>
                </td>
                <td>{{ item.floor }}层</td>
                <td>{{ item.area }}</td>
                <td>{{ item.capacity }}人</td>
                <td>
                  <span class="status-tag" :class="`status-tag--${item.status}`">
                    {{ getStatusLabel(item.status) }}
                  </span>
                </td>
                <td>
                  <span v-if="item.enterprise" class="enterprise-link">
                    <el-icon :size="12"><OfficeBuilding /></el-icon>
                    {{ item.enterprise }}
                  </span>
                  <span v-else class="text-muted">-</span>
                </td>
                <td @click.stop>
                  <div class="action-buttons">
                    <button class="action-btn" title="查看" @click="handleAction('查看', item)">
                      <el-icon :size="14"><View /></el-icon>
                    </button>
                    <button v-if="hasPermission('space:update')" class="action-btn" title="编辑" @click="handleAction('编辑', item)">
                      <el-icon :size="14"><Edit /></el-icon>
                    </button>
                    <button v-if="hasPermission('space:delete')" class="action-btn action-btn--danger" title="删除" @click="handleAction('删除', item)">
                      <el-icon :size="14"><Delete /></el-icon>
                    </button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </main>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增场地' : '编辑场地'"
      width="560px"
      destroy-on-close
    >
      <el-form label-width="88px">
        <el-form-item label="场地编号">
          <el-input v-model="spaceForm.code" />
        </el-form-item>
        <el-form-item label="场地名称">
          <el-input v-model="spaceForm.name" />
        </el-form-item>
        <el-form-item label="场地位置">
          <el-input v-model="spaceForm.location" />
        </el-form-item>
        <el-form-item label="所属楼栋">
          <el-select v-model="spaceForm.building" style="width: 100%">
            <el-option v-for="item in buildings" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item label="楼层">
          <el-input-number v-model="spaceForm.floor" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="面积">
          <el-input-number v-model="spaceForm.area" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="容纳人数">
          <el-input-number v-model="spaceForm.capacity" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="场地状态">
          <el-select v-model="spaceForm.status" style="width: 100%">
            <el-option label="可用" value="available" />
            <el-option label="预订中" value="reserved" />
            <el-option label="使用中" value="in-use" />
            <el-option label="维护中" value="maintenance" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="spaceForm.status === 'reserved' || spaceForm.status === 'in-use'" label="关联企业">
          <el-select filterable remote :remote-method="loadEnterprises" v-model="spaceForm.enterpriseId" style="width: 100%">
            <el-option v-for="item in enterpriseOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitSpace">保存</el-button>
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
.space-page {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 12px;
  min-height: 0;
  box-sizing: border-box;
}

/* 页面头部 */
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

.header-left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.header-left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.header-actions {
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
  gap: 10px;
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
  font-size: 24px;
  font-weight: 700;
  color: var(--text-primary);
  margin-top: 6px;
}

.stat-card__label {
  font-size: 12px;
  color: var(--text-secondary);
  margin-top: 4px;
}

/* 主内容区 */
.main-content {
  display: flex;
  gap: 12px;
  flex: 1;
  min-height: 0;
}

/* 左侧面板 */
.left-panel {
  width: 340px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

/* 楼层选择器 */
.building-tabs {
  display: flex;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
}

.building-tab {
  flex: 1;
  height: 36px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.building-tab:hover {
  border-color: var(--accent);
  color: var(--accent);
}

.building-tab.is-active {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
}

/* 场地网格容器 */
.space-grid-container {
  flex: 1;
  padding: 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  overflow-y: auto;
}

.floor-section {
  margin-bottom: 16px;
}

.floor-section:last-of-type {
  margin-bottom: 0;
}

.floor-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-secondary);
  margin-bottom: 8px;
}

.space-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(80px, 1fr));
  gap: 8px;
}

.space-cell {
  aspect-ratio: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  padding: 8px;
  border-radius: 10px;
  background: var(--bg-secondary);
  border: 2px solid transparent;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.space-cell:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
}

.space-cell--available {
  border-color: var(--success);
  background: var(--success-bg);
}

.space-cell--reserved {
  border-color: var(--orange);
  background: var(--warning-bg);
}

.space-cell--in-use {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.space-cell--maintenance {
  border-color: var(--text-muted);
  background: var(--bg-secondary);
  opacity: 0.7;
}

.space-cell__code {
  font-size: 9px;
  font-family: monospace;
  color: var(--text-muted);
}

.space-cell__name {
  font-size: 11px;
  font-weight: 600;
  color: var(--text-primary);
  text-align: center;
}

.space-cell__area {
  font-size: 9px;
  color: var(--text-secondary);
}

/* 图例 */
.legend {
  display: flex;
  gap: 16px;
  margin-top: 16px;
  padding-top: 12px;
  border-top: 1px solid var(--border);
  flex-wrap: wrap;
}

.legend-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  color: var(--text-secondary);
}

.legend-dot {
  width: 10px;
  height: 10px;
  border-radius: 3px;
}

.legend-dot--available {
  background: var(--success);
  border: 2px solid var(--success);
}

.legend-dot--reserved {
  background: var(--orange);
  border: 2px solid var(--orange);
}

.legend-dot--in-use {
  background: var(--accent);
  border: 2px solid var(--accent);
}

.legend-dot--maintenance {
  background: var(--bg-secondary);
  border: 2px solid var(--text-muted);
}

/* 右侧面板 */
.right-panel {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

/* 搜索框 */
.search-bar {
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

/* 场地详情 */
.space-detail {
  padding: 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

.detail-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.detail-header h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
}

.close-btn {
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

.close-btn:hover {
  background: var(--bg-secondary);
  color: var(--text-primary);
}

.detail-body {
  display: grid;
  gap: 10px;
}

.detail-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.detail-label {
  width: 70px;
  font-size: 12px;
  color: var(--text-secondary);
  flex-shrink: 0;
}

.detail-value {
  font-size: 13px;
  color: var(--text-primary);
  font-weight: 500;
}

.detail-value.code {
  font-family: monospace;
  padding: 2px 8px;
  background: var(--bg-secondary);
  border-radius: 4px;
}

.detail-value.enterprise {
  display: flex;
  align-items: center;
  gap: 4px;
  color: var(--accent);
}

.detail-actions {
  display: flex;
  gap: 10px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--border);
}

.detail-actions .btn {
  flex: 1;
}

/* 表格 */
.table-container {
  flex: 1;
  min-height: 0;
  overflow: auto;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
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
  padding: 12px 14px;
  text-align: left;
  white-space: nowrap;
}

.data-table th {
  font-weight: 600;
  color: var(--text-secondary);
  font-size: 12px;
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
  background: var(--bg-secondary);
}

.data-table tr.is-selected td {
  background: var(--accent-soft);
}

.space-code {
  font-family: monospace;
  font-size: 12px;
  padding: 2px 6px;
  background: var(--bg-secondary);
  border-radius: 4px;
  color: var(--text-secondary);
}

.space-name {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 500;
}

.space-icon {
  width: 28px;
  height: 28px;
  border-radius: 6px;
  background: var(--accent-soft);
  color: var(--accent);
  display: flex;
  align-items: center;
  justify-content: center;
}

.enterprise-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--accent);
  font-size: 12px;
}

.text-muted {
  color: var(--text-muted);
}

.status-tag {
  display: inline-block;
  padding: 4px 10px;
  border-radius: 20px;
  font-size: 11px;
  font-weight: 600;
}

.status-tag--available {
  background: var(--success-bg);
  color: var(--success);
}

.status-tag--reserved {
  background: var(--warning-bg);
  color: var(--warning);
}

.status-tag--in-use {
  background: var(--accent-soft);
  color: var(--accent);
}

.status-tag--maintenance {
  background: var(--bg-secondary);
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
</style>
