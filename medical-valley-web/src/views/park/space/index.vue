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

import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { ref, computed, onMounted, reactive } from 'vue'
import {
  OfficeBuilding,
  Location,
  Plus,
  Download,
  Edit,
  Delete,
  View,
  Close,
} from '@element-plus/icons-vue'
import { createSpace, deleteSpace, getSpaceList, getSpaceBuildingOptions, updateSpace, type SpaceItem, type SpacePayload } from '@/services/space'
import { getDictLabel } from '@/services/dict'
import { exportCsv } from '@/utils/exportCsv'
import { confirmAndFetchAllPages } from '@/utils/exportConfirmation'
import { getEnterpriseList, type EnterpriseItem } from '@/services/enterprise'
import { usePermission } from '@/composables/usePermission'
import { ParkSearchInput } from '@/components/common'

const { hasPermission } = usePermission()

const searchQuery = ref('')
const activeBuilding = ref('')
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
  building: '',
  floor: 1,
  area: 100,
  capacity: 20,
  status: 'available',
  enterpriseId: null,
})

const buildings = ref<string[]>([])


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
    { label: '已预留', value: reserved, color: 'var(--orange)' },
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
    const filters = {
      keyword: searchQuery.value,
      building: activeBuilding.value,
    }
    const all = await confirmAndFetchAllPages(getSpaceList, filters, {
      resource: '场地记录',
      scope: '当前场地列表筛选结果（关键词、楼栋）',
      sensitiveFields: '场地信息和所属企业名称',
    })
    if (all === null) return
    exportCsv(
      `场地列表_${new Date().toISOString().slice(0, 10)}.csv`,
      ['场地编号', '场地名称', '所在位置', '所在楼栋', '楼层', '面积（㎡）', '可可容人数', '状态', '所属企业'],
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

const loadBuildings = async () => {
  try {
    const options = await getSpaceBuildingOptions()
    buildings.value = options
    if (!options.includes(activeBuilding.value)) activeBuilding.value = options[0] ?? ''
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '加载楼栋列表失败', type: 'error', plain: true })
  }
}

const loadSpaces = async () => {
  await loadBuildings()
  await Promise.all([reload(), loadSummary()])
}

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
  spaceForm.building = activeBuilding.value || buildings.value[0] || ''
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
    spaceForm.enterpriseId = row.enterpriseId ?? null
    selectedSpace.value = row
  }
  dialogVisible.value = true
}

const submitSpace = async () => {
  if (!spaceForm.code.trim() || !spaceForm.name.trim() || !spaceForm.location.trim() || !spaceForm.building.trim()) {
    ElMessage({ message: '场地编号、名称、位置和楼栋不能为空', type: 'warning', plain: true })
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
      ElMessage({ message: '场地已添加', type: 'success', plain: true })
    } else if (selectedSpace.value) {
      await updateSpace(selectedSpace.value.id, payload)
      ElMessage({ message: '场地已保存', type: 'success', plain: true })
    }

    activeBuilding.value = spaceForm.building.trim()
    dialogVisible.value = false
    await loadSpaces()
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '场地保存失败', type: 'error', plain: true })
  } finally {
    submitting.value = false
  }
}

const handleAction = async (action: string, row?: SpaceItem) => {
  if (action === '添加场地') {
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
      ElMessage({ message: '场地已删除', type: 'success', plain: true })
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
        <h1>园区场地</h1>
        <p>查看场地，登记使用情况</p>
      </div>
      <div class="header-actions">
        <button class="btn park-button--secondary" :disabled="exporting" @click="handleExport">
          <el-icon :size="14"><Download /></el-icon>
          {{ exporting ? '导出中...' : '导出列表' }}
        </button>
        <button v-if="hasPermission('space:create')" class="btn park-button--primary" @click="handleAction('添加场地')">
          <el-icon :size="14"><Plus /></el-icon>
          添加场地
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
          <span v-if="buildings.length === 0" class="text-muted">暂无楼栋。添加场地时可输入楼栋名称。</span>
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
              <span>已预留</span>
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
          <ParkSearchInput
            v-model="searchQuery"
            class="search-box"
            placeholder="搜索场地名称、编号..."
          />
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
              <span class="detail-label">可容人数</span>
              <span class="detail-value">{{ selectedSpace.capacity }} 人</span>
            </div>
            <div class="detail-row">
              <span class="detail-label">状态</span>
              <span class="status-tag" :class="`status-tag--${selectedSpace.status}`">
                {{ getStatusLabel(selectedSpace.status) }}
              </span>
            </div>
            <div class="detail-row" v-if="selectedSpace.enterprise">
              <span class="detail-label">所属企业</span>
              <span class="detail-value enterprise">
                <el-icon :size="14"><OfficeBuilding /></el-icon>
                {{ selectedSpace.enterprise }}
              </span>
            </div>
          </div>
          <div class="detail-actions">
            <button v-if="hasPermission('space:update')" class="btn park-button--secondary" @click="handleAction('编辑', selectedSpace)">
              <el-icon :size="14"><Edit /></el-icon>
              编辑
            </button>
            <button v-if="hasPermission('space:allocate')" class="btn park-button--primary" @click="handleAction('预约', selectedSpace)">
              预留场地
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
                <th>可容人数</th>
                <th>状态</th>
                <th>所属企业</th>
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
      :title="dialogMode === 'create' ? '添加场地' : '编辑场地'"
      width="560px"
      destroy-on-close
     align-center append-to-body>
      <el-form label-position="top" class="dialog-form-grid">
        <el-form-item label="场地编号" label-position="top">
          <el-input v-model="spaceForm.code" />
        </el-form-item>
        <el-form-item label="场地名称" label-position="top">
          <el-input v-model="spaceForm.name" />
        </el-form-item>
        <el-form-item label="场地位置" label-position="top">
          <el-input v-model="spaceForm.location" />
        </el-form-item>
        <el-form-item label="所在楼栋" label-position="top">
          <el-select v-model="spaceForm.building" filterable allow-create default-first-option placeholder="选择或输入楼栋名称" style="width: 100%">
            <el-option v-for="item in buildings" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item label="楼层" label-position="top">
          <el-input-number :controls="false" v-model="spaceForm.floor" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="面积（㎡）" label-position="top">
          <el-input-number :controls="false" v-model="spaceForm.area" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="可容人数" label-position="top">
          <el-input-number :controls="false" v-model="spaceForm.capacity" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="场地状态" label-position="top">
          <el-select v-model="spaceForm.status" style="width: 100%">
            <el-option label="可用" value="available" />
            <el-option label="已预留" value="reserved" />
            <el-option label="使用中" value="in-use" />
            <el-option label="维护中" value="maintenance" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="spaceForm.status === 'reserved' || spaceForm.status === 'in-use'" label="所属企业" label-position="top">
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
    <el-alert v-if="summaryError" :title="'暂时无法获取统计：' + summaryError" type="error" :closable="false" show-icon />
    <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon />
    <div v-loading="loading" style="min-height: 36px; margin-top: 16px">
      <el-pagination v-model:current-page="currentPage" :page-size="pageSize" :total="total"
        :disabled="loading" layout="total, prev, pager, next, jumper" />
    </div>
  </div>
</template>

<style scoped src="./index.css"></style>
