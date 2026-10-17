<script setup lang="ts">
import {
  ElButton,
  ElDialog,
  ElMessage,
  ElMessageBox,
  ElForm,
  ElFormItem,
  ElIcon,
  ElInput,
  ElOption,
  ElSelect,
  ElSwitch,
} from 'element-plus'

import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useModelCatalog } from '@/composables/useModelCatalog'
import { Plus, Edit, Delete, Connection, MagicStick } from '@element-plus/icons-vue'
import {
  createAiConfig,
  deleteAiConfig,
  disableAiConfig,
  enableAiConfig,
  getAiConfigList,
  getAiModelCatalog,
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

type Provider = 'deepseek' | 'bailian' | 'siliconflow' | 'custom'
const provider = ref<Provider | ''>('')
const providers = [
  { id: 'deepseek', name: 'DeepSeek', baseUrl: 'https://api.deepseek.com' },
  { id: 'bailian', name: '阿里云百炼', baseUrl: '' },
  { id: 'siliconflow', name: '硅基流动', baseUrl: 'https://api.siliconflow.cn/v1' },
  { id: 'custom', name: '自定义服务', baseUrl: '' },
] as const
const originalBaseUrl = ref('')
const showEmbedding = ref(false)
const usesSavedKey = computed(() => editingId.value !== null
  && configForm.value.baseUrl.trim().replace(/\/+$/, '') === originalBaseUrl.value.replace(/\/+$/, ''))
const needsKey = computed(() => !usesSavedKey.value
  && (!configForm.value.apiKey.trim() || configForm.value.apiKey.includes('****')))
const catalog = useModelCatalog(() => getAiModelCatalog({
  id: usesSavedKey.value ? editingId.value ?? undefined : undefined,
  baseUrl: configForm.value.baseUrl.trim(),
  apiKey: configForm.value.apiKey.trim() || undefined,
}))
const { models, loading: modelsLoading, error: modelsError, loaded: modelsLoaded } = catalog
const chatOptions = computed(() => models.value.filter(model => ['chat', 'unknown'].includes(model.kind)))
const embeddingOptions = computed(() => models.value.filter(model => model.kind === 'embedding'))

const loadModels = async (force = false) => {
  if (!dialogVisible.value || !configForm.value.baseUrl.trim() || needsKey.value
    || modelsLoading.value || (!force && modelsLoaded.value)) return
  const result = await catalog.load()
  if (!result || !dialogVisible.value) return
  // 服务商与中转使用相同流程；只自动选择明确声明的对话模型。
  if (!configForm.value.chatModel) {
    configForm.value.chatModel = result.find(model => model.kind === 'chat')?.id ?? ''
  }
}
const handleModelDropdown = (visible: boolean) => { if (visible) void loadModels() }
const selectProvider = (value: Provider) => {
  const previous = providers.find(item => item.id === provider.value)
  const selected = providers.find(item => item.id === value)
  if (!selected) return
  provider.value = value
  if (!configForm.value.name || configForm.value.name === previous?.name) {
    configForm.value.name = value === 'custom' ? '' : selected.name
  }
  configForm.value.baseUrl = selected.baseUrl
  configForm.value.apiKey = ''
  configForm.value.chatModel = ''
  configForm.value.embeddingModel = ''
  showEmbedding.value = false
}

watch(() => [configForm.value.baseUrl, configForm.value.apiKey], () => catalog.invalidate(), { flush: 'sync' })
watch(dialogVisible, value => { if (!value) catalog.invalidate() }, { flush: 'sync' })
onUnmounted(catalog.invalidate)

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
  originalBaseUrl.value = ''
  resetForm()
  provider.value = ''
  showEmbedding.value = false
  catalog.invalidate()
  dialogVisible.value = true
}

const openEditDialog = (row: ModelConfigItem) => {
  editingId.value = row.id
  originalBaseUrl.value = row.baseUrl.trim()
  provider.value = row.baseUrl.includes('api.deepseek.com') ? 'deepseek'
    : row.baseUrl.includes('siliconflow.cn') ? 'siliconflow'
    : row.baseUrl.includes('aliyuncs.com') ? 'bailian' : 'custom'
  showEmbedding.value = Boolean(row.embeddingModel)
  catalog.invalidate()
  // apiKey 回显为打码值（含 ****），提交时后端识别为"不修改"
  configForm.value = {
    name: row.name,
    baseUrl: row.baseUrl,
    apiKey: '',
    chatModel: row.chatModel,
    embeddingModel: row.embeddingModel ?? '',
  }
  dialogVisible.value = true
}

const submitConfig = async () => {
  const form = configForm.value
  if (!form.name.trim() || !form.baseUrl.trim() || !form.chatModel.trim()) {
    ElMessage({ message: '名称、接口地址和对话模型不能为空', type: 'warning', plain: true })
    return
  }
  if (needsKey.value) {
    ElMessage({ message: '请填写当前服务的 API Key', type: 'warning', plain: true })
    return
  }

  if (form.chatModel.trim().length > 64 || form.embeddingModel.trim().length > 64) {
    ElMessage.warning('模型名称不能超过 64 字符')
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
      ElMessage({ message: '配置已添加', type: 'success', plain: true })
    } else {
      await updateAiConfig(editingId.value, payload)
      ElMessage({ message: '配置已保存', type: 'success', plain: true })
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
    ElMessage({ message: '配置已删除', type: 'success', plain: true })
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
  if (needsKey.value) { ElMessage.warning('请填写当前服务的 API Key'); return }
  testing.value = true
  try {
    const result = await testAiConfig({
      id: usesSavedKey.value ? editingId.value ?? undefined : undefined,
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
        <h1>助手设置</h1>
        <p>设置助手使用的模型服务</p>
      </div>
      <div class="ai-setting-header__actions">
        <button class="btn park-button--primary" @click="openCreateDialog">
          <el-icon :size="14"><Plus /></el-icon>
          添加配置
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
              <th>使用状态</th>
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
              <td colspan="6" class="empty-cell">暂无配置，请选择“添加配置”</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      class="model-config-dialog"
      :title="editingId === null ? '添加配置' : '编辑配置'"
      width="600px"
      align-center
      append-to-body
      destroy-on-close
      :close-on-click-modal="!submitting && !testing"
      :close-on-press-escape="!submitting && !testing"
      :show-close="!submitting && !testing"
    >
      <p class="config-intro">连接模型服务，为园区助手提供回答。</p>
      <el-form label-position="top" :disabled="submitting || testing" @submit.prevent="submitConfig">
        <section class="config-section">
          <h3>服务连接</h3>
          <div class="config-identity-row">
          <el-form-item label="服务商" label-position="top">
            <el-select :model-value="provider" placeholder="选择服务商或自定义服务" @change="selectProvider">
              <el-option v-for="item in providers" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
            <p class="field-hint">使用 OpenAI 兼容接口。</p>
          </el-form-item>
          <el-form-item label="配置名称" label-position="top">
            <el-input v-model="configForm.name" maxlength="64" placeholder="给这组配置起个名称" />
          </el-form-item>
          </div>
          <el-form-item label="接口地址" label-position="top">
            <el-input v-model="configForm.baseUrl" maxlength="256" placeholder="https://你的中转地址/v1" @blur="loadModels()" />
            <p class="field-hint">可使用官方接口或自定义中转地址。</p>
          </el-form-item>
          <el-form-item label="API Key" label-position="top">
            <el-input v-model="configForm.apiKey" type="password" show-password maxlength="128" autocomplete="new-password" :placeholder="usesSavedKey ? '留空保留已存密钥' : '填写服务商或中转站的密钥'" @blur="loadModels()" />
            <p class="field-hint">{{ usesSavedKey ? '留空时，读取模型也使用已存密钥' : '密钥仅用于连接所填地址' }}</p>
          </el-form-item>
        </section>
        <section class="config-section">
          <div class="section-heading"><h3>模型选择</h3><el-button link type="primary" :loading="modelsLoading" :disabled="needsKey || !configForm.baseUrl.trim()" @click="loadModels(true)">{{ modelsLoading ? '正在读取' : '刷新模型' }}</el-button></div>
          <el-form-item label="对话模型" label-position="top">
            <el-select v-model="configForm.chatModel" filterable allow-create default-first-option :loading="modelsLoading" placeholder="选择模型，也可输入名称" @visible-change="handleModelDropdown">
              <el-option v-for="model in chatOptions" :key="model.id" :label="model.name === model.id ? model.id : `${model.name} · ${model.id}`" :value="model.id" />
            </el-select>
            <p v-if="modelsError" class="field-hint field-hint--error" role="status">{{ modelsError }}。可手动填写模型名。</p>
            <p v-else class="field-hint" role="status">{{ modelsLoading ? '正在读取服务提供的模型列表' : modelsLoaded ? (chatOptions.length ? '选项来自服务，未列出时可手动输入' : '暂无对话选项，可手动填写模型名') : '填写密钥后，自动读取可用模型' }}</p>
          </el-form-item>
          <button type="button" class="embedding-toggle" :aria-expanded="showEmbedding" :disabled="submitting || testing" @click="showEmbedding = !showEmbedding">{{ showEmbedding ? '−' : '+' }} 向量模型 <span>选填，用于资料检索</span></button>
          <el-form-item v-if="showEmbedding" label="向量模型" class="embedding-field" label-position="top">
            <el-select v-model="configForm.embeddingModel" filterable allow-create default-first-option clearable placeholder="选择或填写向量模型名">
              <el-option v-for="model in embeddingOptions" :key="model.id" :label="model.name" :value="model.id" />
            </el-select>
            <p class="field-hint">仅填写当前服务支持的向量模型。</p>
            <p v-if="!embeddingOptions.length" class="field-hint">服务未注明向量模型，可手动填写。</p>
          </el-form-item>
        </section>
      </el-form>
      <template #footer>
        <div class="config-footer"><el-button :loading="testing" :disabled="submitting || needsKey || !configForm.chatModel.trim()" @click="handleTest"><el-icon><Connection /></el-icon>测试连接</el-button><div><el-button :disabled="submitting || testing" @click="dialogVisible = false">取消</el-button><el-button type="primary" :loading="submitting" :disabled="testing" @click="submitConfig">保存配置</el-button></div></div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>

.config-intro { margin: 0 0 20px; color: var(--text-secondary); font-size: 13px; }
.config-section + .config-section { margin-top: 20px; padding-top: 18px; border-top: 1px solid var(--border); }
.config-section h3 { margin: 0; font-size: 13px; font-weight: 650; color: var(--text-primary); }
.config-identity-row { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-top: 12px; }
.field-hint { width: 100%; margin: 6px 0 0; line-height: 1.5; font-size: 12px; color: var(--text-secondary); }
.field-hint--error { color: var(--danger); }
.section-heading { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.embedding-toggle { display: flex; gap: 8px; align-items: center; padding: 0; border: none; background: transparent; font-size: 13px; color: var(--text-primary); cursor: pointer; }
.embedding-toggle span { color: var(--text-muted); font-size: 12px; }
.embedding-field { margin-top: 14px; }
.config-footer { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
:deep(.el-select) { width: 100%; }
@media (max-width: 480px) { .config-identity-row { grid-template-columns: 1fr; gap: 0; } .config-footer { flex-wrap: wrap; } }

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
  transition: background-color var(--motion-fast) var(--ease-out), border-color var(--motion-fast) var(--ease-out), color var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) var(--ease-out), transform var(--motion-fast) var(--ease-out);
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
  transition: background-color var(--motion-fast) var(--ease-out), color var(--motion-fast) var(--ease-out);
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
