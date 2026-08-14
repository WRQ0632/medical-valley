<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Edit, Delete, Connection, MagicStick } from '@element-plus/icons-vue'
import {
  createAiConfig,
  deleteAiConfig,
  disableAiConfig,
  enableAiConfig,
  getAiConfigList,
  testAiConfig,
  updateAiConfig,
  type ModelConfigItem,
} from '@/services/ai'

const configs = ref<ModelConfigItem[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const submitting = ref(false)
const testing = ref(false)
const editingId = ref<number | null>(null)
// 启用/停用切换中的配置ID（防止重复点击）
const togglingId = ref<number | null>(null)

const configForm = ref({
  name: '',
  baseUrl: '',
  apiKey: '',
  chatModel: '',
  embeddingModel: '',
})

const loadConfigs = async () => {
  loading.value = true
  try {
    configs.value = await getAiConfigList()
  } catch (error) {
    console.error(error)
    ElMessage({ message: '加载模型配置失败', type: 'error', plain: true })
  } finally {
    loading.value = false
  }
}

const resetForm = () => {
  configForm.value = {
    name: '',
    baseUrl: '',
    apiKey: '',
    chatModel: '',
    embeddingModel: '',
  }
}

const openCreateDialog = () => {
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

const openEditDialog = (row: ModelConfigItem) => {
  editingId.value = row.id
  // apiKey 回显为打码值（含 ****），提交时后端识别为"不修改"
  configForm.value = {
    name: row.name,
    baseUrl: row.baseUrl,
    apiKey: row.apiKey,
    chatModel: row.chatModel,
    embeddingModel: row.embeddingModel,
  }
  dialogVisible.value = true
}

const submitConfig = async () => {
  const form = configForm.value
  if (!form.name.trim() || !form.baseUrl.trim() || !form.chatModel.trim()) {
    ElMessage({ message: '名称、接口地址和对话模型不能为空', type: 'warning', plain: true })
    return
  }
  if (editingId.value === null && !form.apiKey.trim()) {
    ElMessage({ message: '新增配置时必须填写 API Key', type: 'warning', plain: true })
    return
  }

  submitting.value = true
  try {
    const payload = {
      name: form.name.trim(),
      baseUrl: form.baseUrl.trim(),
      // 编辑时留空或保留打码值（含 ****）表示不修改
      apiKey: form.apiKey.trim() || undefined,
      chatModel: form.chatModel.trim(),
      embeddingModel: form.embeddingModel.trim() || undefined,
    }
    if (editingId.value === null) {
      await createAiConfig(payload)
      ElMessage({ message: '配置创建成功', type: 'success', plain: true })
    } else {
      await updateAiConfig(editingId.value, payload)
      ElMessage({ message: '配置更新成功', type: 'success', plain: true })
    }
    dialogVisible.value = false
    await loadConfigs()
  } catch (error) {
    console.error(error)
    ElMessage({ message: error instanceof Error ? error.message : '配置保存失败', type: 'error', plain: true })
  } finally {
    submitting.value = false
  }
}

const handleDelete = async (row: ModelConfigItem) => {
  try {
    await ElMessageBox.confirm(`确认删除配置“${row.name}”吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
    await deleteAiConfig(row.id)
    ElMessage({ message: '配置删除成功', type: 'success', plain: true })
    await loadConfigs()
  } catch (error) {
    if (error === 'cancel' || error === 'close') {
      return
    }
    console.error(error)
    ElMessage({ message: error instanceof Error ? error.message : '配置删除失败', type: 'error', plain: true })
  }
}

/** 启用/停用切换（启用会同时禁用其他配置） */
const handleToggle = async (row: ModelConfigItem, value: string | number | boolean) => {
  const enable = Boolean(value)
  togglingId.value = row.id
  try {
    if (enable) {
      await enableAiConfig(row.id)
      ElMessage({ message: `已启用「${row.name}」`, type: 'success', plain: true })
    } else {
      await disableAiConfig(row.id)
      ElMessage({ message: `已停用「${row.name}」`, type: 'success', plain: true })
    }
    await loadConfigs()
  } catch (error) {
    console.error(error)
    ElMessage({ message: error instanceof Error ? error.message : '状态切换失败', type: 'error', plain: true })
    // 失败时还原开关状态
    row.enabled = !enable
  } finally {
    togglingId.value = null
  }
}

/** 测试连接：用当前对话框中的配置发一次最小请求 */
const handleTest = async () => {
  const form = configForm.value
  if (!form.baseUrl.trim() || !form.chatModel.trim()) {
    ElMessage({ message: '请先填写接口地址和对话模型', type: 'warning', plain: true })
    return
  }
  testing.value = true
  try {
    const result = await testAiConfig({
      id: editingId.value ?? undefined,
      baseUrl: form.baseUrl.trim(),
      apiKey: form.apiKey.trim() || undefined,
      chatModel: form.chatModel.trim(),
    })
    if (result.success) {
      ElMessage({ message: `连接成功，耗时 ${result.latencyMs}ms`, type: 'success', plain: true })
    } else {
      ElMessage({ message: `连接失败（${result.latencyMs}ms）：${result.message}`, type: 'error', plain: true })
    }
  } catch (error) {
    console.error(error)
    ElMessage({ message: error instanceof Error ? error.message : '测试请求失败', type: 'error', plain: true })
  } finally {
    testing.value = false
  }
}

onMounted(() => {
  void loadConfigs()
})
</script>

<template>
  <div class="ai-setting">
    <!-- 页面头部 -->
    <header class="ai-setting-header">
      <div class="ai-setting-header__left">
        <h1>AI 设置</h1>
        <p>配置 OpenAI 兼容的大模型服务，启用后供 AI 助手对话与知识库检索使用。</p>
      </div>
      <div class="ai-setting-header__actions">
        <button class="btn btn--primary" @click="openCreateDialog">
          <el-icon :size="14"><Plus /></el-icon>
          新增配置
        </button>
      </div>
    </header>

    <!-- 配置列表 -->
    <section class="config-panel" v-loading="loading">
      <div class="panel-header">
        <h3>模型配置</h3>
        <span class="count-badge">{{ configs.length }} 个</span>
      </div>

      <div class="table-container">
        <table class="data-table">
          <thead>
            <tr>
              <th>名称</th>
              <th>接口地址</th>
              <th>对话模型</th>
              <th>向量模型</th>
              <th>启用状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in configs" :key="item.id">
              <td>
                <div class="config-name">
                  <span class="config-icon">
                    <el-icon :size="14"><MagicStick /></el-icon>
                  </span>
                  {{ item.name }}
                </div>
              </td>
              <td class="cell-url">{{ item.baseUrl }}</td>
              <td>{{ item.chatModel }}</td>
              <td>{{ item.embeddingModel || '—' }}</td>
              <td>
                <el-switch
                  :model-value="item.enabled"
                  :loading="togglingId === item.id"
                  @change="(value: string | number | boolean) => handleToggle(item, value)"
                />
              </td>
              <td>
                <div class="action-buttons">
                  <button class="action-btn" title="编辑" @click="openEditDialog(item)">
                    <el-icon :size="14"><Edit /></el-icon>
                  </button>
                  <button class="action-btn action-btn--danger" title="删除" @click="handleDelete(item)">
                    <el-icon :size="14"><Delete /></el-icon>
                  </button>
                </div>
              </td>
            </tr>
            <tr v-if="configs.length === 0 && !loading">
              <td colspan="6" class="empty-cell">暂无配置，点击右上角「新增配置」开始</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- 新增/编辑对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="editingId === null ? '新增配置' : '编辑配置'"
      width="560px"
      destroy-on-close
    >
      <el-form label-width="88px">
        <el-form-item label="配置名称">
          <el-input v-model="configForm.name" maxlength="64" placeholder="如：阿里云百炼" />
        </el-form-item>
        <el-form-item label="接口地址">
          <el-input v-model="configForm.baseUrl" maxlength="256" placeholder="如：https://dashscope.aliyuncs.com/compatible-mode/v1" />
        </el-form-item>
        <el-form-item label="API Key">
          <el-input
            v-model="configForm.apiKey"
            type="password"
            show-password
            maxlength="128"
            :placeholder="editingId === null ? '请输入 API Key' : '留空保持不变'"
          />
        </el-form-item>
        <el-form-item label="对话模型">
          <el-input v-model="configForm.chatModel" maxlength="64" placeholder="如：qwen-plus" />
        </el-form-item>
        <el-form-item label="向量模型">
          <el-input v-model="configForm.embeddingModel" maxlength="64" placeholder="如：text-embedding-v4（可空）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :loading="testing" @click="handleTest">
          <el-icon style="margin-right: 4px"><Connection /></el-icon>
          测试连接
        </el-button>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitConfig">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.ai-setting {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 8px;
  min-height: 0;
  box-sizing: border-box;
}

/* 页面头部 */
.ai-setting-header {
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

.ai-setting-header__left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.ai-setting-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.ai-setting-header__actions {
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

.btn--primary {
  border: none;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  box-shadow: 0 3px 10px rgba(59, 130, 246, 0.3);
}

.btn--primary:hover {
  box-shadow: 0 4px 14px rgba(59, 130, 246, 0.4);
}

/* 配置列表面板 */
.config-panel {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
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

.table-container::-webkit-scrollbar-thumb {
  background: var(--border-hover);
  border-radius: 3px;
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

.cell-url {
  max-width: 320px;
  overflow: hidden;
  text-overflow: ellipsis;
}

.empty-cell {
  text-align: center !important;
  color: var(--text-muted) !important;
  padding: 32px 12px !important;
}

.config-name {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 500;
}

.config-icon {
  width: 26px;
  height: 26px;
  border-radius: 6px;
  background: var(--accent-soft);
  color: var(--accent);
  display: flex;
  align-items: center;
  justify-content: center;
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
