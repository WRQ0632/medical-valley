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
  ElPagination,
  ElRadio,
  ElRadioGroup,
  ElTable,
  ElTableColumn,
  ElTag,
  ElTooltip,
} from 'element-plus'

import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { QuestionFilled } from '@element-plus/icons-vue'
import {
  deleteKnowledge, disableKnowledge, downloadKnowledge, getIndexStatus, listKnowledge,
  previewKnowledge, publishKnowledge, rebuildKnowledge, updateKnowledge, uploadKnowledge,
  type IndexStatus, type KnowledgeDocument, type KnowledgeMetadata, type KnowledgePreview,
} from '@/services/knowledge'

const documents = ref<KnowledgeDocument[]>([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const saving = ref(false)
const busyId = ref<number | null>(null)
const dialog = ref(false)
const previewVisible = ref(false)
const preview = ref<KnowledgePreview | null>(null)
const previewLoading = ref(false)
const editingId = ref<number | null>(null)
const file = ref<File | null>(null)
const fileInput = ref<HTMLInputElement | null>(null)
const indexStatus = ref<IndexStatus | null>(null)
const statusError = ref('')
const form = reactive<KnowledgeMetadata>({ title: '', category: '园区制度', version: '1.0', visibility: 'public' })
const indexMessage = computed(() => {
  if (statusError.value) return statusError.value
  const status = indexStatus.value
  if (!status) return '正在获取检索状态'
  const labels: Record<string, string> = {
    pending: '等待整理资料', building: '正在整理资料', ready: '检索就绪',
    failed: '检索更新失败，请检查模型连接', unconfigured: '请配置并启用向量模型',
  }
  if (status.state === 'disabled') {
    return status.message.includes('mock') ? '演示模式不整理检索资料' : '助手未启用，不整理检索资料'
  }
  return labels[status.state] ?? status.message
})
let timer: ReturnType<typeof setInterval> | undefined
let statusPending = false

const notifyError = (error: unknown) => {
  ElMessage.error(error instanceof Error ? error.message : '操作失败，请稍后重试')
}
const load = async () => {
  loading.value = true
  try {
    const result = await listKnowledge(page.value)
    documents.value = result.records
    total.value = result.total
  } catch (error) { notifyError(error) }
  finally { loading.value = false }
}
const refreshStatus = async () => {
  if (statusPending) return
  statusPending = true
  try { indexStatus.value = await getIndexStatus(); statusError.value = '' }
  catch { statusError.value = '暂时无法获取检索状态' }
  finally { statusPending = false }
}
const openUpload = () => {
  editingId.value = null
  file.value = null
  Object.assign(form, { title: '', category: '园区制度', version: '1.0', visibility: 'public' })
  dialog.value = true
}
const openEdit = (row: KnowledgeDocument) => {
  editingId.value = row.id
  Object.assign(form, { title: row.title, category: row.category, version: row.version, visibility: row.visibility })
  dialog.value = true
}
const selectFile = (event: Event) => {
  const selected = (event.target as HTMLInputElement).files?.[0]
  file.value = null
  if (!selected) return
  if (!/\.(pdf|docx|md|txt)$/i.test(selected.name) || selected.size === 0 || selected.size > 5 * 1024 * 1024) {
    ElMessage.warning('文件不符合上传要求。管理员请改选 PDF、DOCX、MD 或 TXT 文件（不能为空，且不超过 5 MB）。')
    if (fileInput.value) fileInput.value.value = ''
    return
  }
  file.value = selected
  if (!form.title) form.title = selected.name.replace(/\.[^.]+$/, '')
}
const showPreview = async (id: number) => {
  previewVisible.value = true
  previewLoading.value = true
  preview.value = null
  try { preview.value = await previewKnowledge(id) }
  catch (error) { notifyError(error); previewVisible.value = false }
  finally { previewLoading.value = false }
}
const save = async () => {
  if (!form.title.trim() || !form.category.trim() || !form.version.trim()) {
    ElMessage.warning('请填写标题、分类和版本'); return
  }
  if (editingId.value === null && !file.value) { ElMessage.warning('请选择文件'); return }
  saving.value = true
  try {
    const metadata = { ...form, title: form.title.trim(), category: form.category.trim(), version: form.version.trim() }
    const result = editingId.value === null
      ? await uploadKnowledge(file.value!, metadata)
      : await updateKnowledge(editingId.value, metadata)
    dialog.value = false
    page.value = 1
    await load()
    await refreshStatus()
    ElMessage.success('已存为草稿，请核对内容后发布')
    await showPreview(result.id)
  } catch (error) { notifyError(error) }
  finally { saving.value = false }
}
const changeStatus = async (row: KnowledgeDocument, publish: boolean) => {
  try {
    await ElMessageBox.confirm(publish
      ? `发布“${row.title}”后，助手可查找内容。同名且查看范围相同的旧版将停用。`
      : `停用“${row.title}”后，助手不再查找这份资料。`, publish ? '发布资料' : '停用资料', {
      confirmButtonText: publish ? '确认发布' : '确认停用', cancelButtonText: '取消', type: 'warning',
    })
    busyId.value = row.id
    const updated = publish ? await publishKnowledge(row.id) : await disableKnowledge(row.id)
    if (preview.value?.document.id === row.id) preview.value.document = updated
    await load()
    await refreshStatus()
    ElMessage.success(publish ? '资料已发布，正在更新检索' : '资料已停用')
  } catch (error) { if (error !== 'cancel' && error !== 'close') notifyError(error) }
  finally { busyId.value = null }
}
const remove = async (row: KnowledgeDocument) => {
  try {
    await ElMessageBox.confirm(`删除“${row.title}”？原文件和读取的内容将一并删除。`, '删除资料', {
      confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning',
    })
    busyId.value = row.id
    await deleteKnowledge(row.id)
    if (documents.value.length === 1 && page.value > 1) page.value--
    await load()
    await refreshStatus()
  } catch (error) { if (error !== 'cancel' && error !== 'close') notifyError(error) }
  finally { busyId.value = null }
}
const rebuild = async () => {
  try { await rebuildKnowledge(); await refreshStatus(); ElMessage.success('已开始更新检索') }
  catch (error) { notifyError(error) }
}
const download = async (row: KnowledgeDocument) => {
  try { await downloadKnowledge(row) } catch (error) { notifyError(error) }
}
const statusLabel = { draft: '草稿', published: '已发布', disabled: '已停用' }
onMounted(() => {
  void load()
  void refreshStatus()
  timer = setInterval(() => { void refreshStatus() }, 5000)
})
onUnmounted(() => { if (timer) clearInterval(timer) })
</script>

<template>
  <div class="knowledge-page">
    <header class="page-header">
      <div><h1>助手资料</h1><p>上传资料，供助手查找参考</p></div>
      <el-button type="primary" @click="openUpload">上传资料</el-button>
    </header>
    <section class="index-status">
      <div>
        <strong>{{ indexMessage }}</strong>
        <span v-if="indexStatus?.state === 'ready'"> · {{ indexStatus.chunkCount }} 个资料段落</span>
        <p>仅已发布资料用于问答。管理员发布前请确认查看范围：企业可见资料供两端使用，内部资料仅供管理端使用。</p>
        <p v-if="indexStatus?.state === 'unconfigured'">请先在 <router-link to="/park/ai-setting">助手设置</router-link> 配置并启用向量模型。</p>
        <p v-if="indexStatus?.state === 'disabled' && indexStatus.message.includes('mock')">演示模式下无法检索资料。管理员请关闭演示模式并配置、启用真实模型后再正式使用。</p>
      </div>
      <el-button :disabled="indexStatus?.state === 'building'" @click="rebuild">更新检索</el-button>
    </section>
    <section class="document-panel">
      <el-table v-loading="loading" :data="documents" empty-text="暂无资料，请上传园区制度">
        <el-table-column prop="title" label="标题" min-width="180" />
        <el-table-column prop="category" label="分类" width="110" />
        <el-table-column prop="version" label="版本" width="90" />
        <el-table-column label="谁能查看" width="120"><template #default="{ row }">{{ row.visibility === 'public' ? '企业可见' : '内部使用' }}</template></el-table-column>
        <el-table-column label="状态" width="100"><template #default="{ row }: { row: KnowledgeDocument }"><el-tag :type="row.status === 'published' ? 'success' : 'info'">{{ statusLabel[row.status] }}</el-tag></template></el-table-column>
        <el-table-column prop="chunkCount" label="段落数量" width="85" />
        <el-table-column prop="updatedAt" label="更新时间" width="170" />
        <el-table-column label="操作" min-width="290"><template #default="{ row }">
          <el-button link type="primary" @click="showPreview(row.id)">预览</el-button>
          <el-button link @click="openEdit(row)">编辑</el-button>
          <el-button v-if="row.status !== 'published'" link type="success" :disabled="busyId !== null" @click="changeStatus(row, true)">发布</el-button>
          <el-button v-else link type="warning" :disabled="busyId !== null" @click="changeStatus(row, false)">停用</el-button>
          <el-button link @click="download(row)">下载原文</el-button>
          <el-button link type="danger" :disabled="busyId !== null" @click="remove(row)">删除</el-button>
        </template></el-table-column>
      </el-table>
      <el-pagination v-model:current-page="page" :total="total" :page-size="20" layout="total, prev, pager, next" @current-change="load" />
    </section>
    <el-dialog v-model="dialog" :title="editingId === null ? '上传资料' : '编辑资料'" width="560px" destroy-on-close :close-on-click-modal="!saving" align-center append-to-body>
      <el-form label-position="top" @submit.prevent="save">
        <el-form-item v-if="editingId === null" label="文件" label-position="top"><input ref="fileInput" type="file" accept=".pdf,.docx,.md,.txt" :disabled="saving" @change="selectFile" /></el-form-item>
        <p v-if="editingId === null" class="form-hint">支持 PDF、DOCX、MD、TXT。管理员上传后请核对预览内容再保存。<el-tooltip content="单个文件最大 5 MB；文本请使用 UTF-8，不支持扫描版 PDF。上传后可预览读取的内容。" placement="top"><el-icon tabindex="0" aria-label="上传要求"><QuestionFilled /></el-icon></el-tooltip></p>
        <p v-else class="form-hint">修改后资料将回到草稿。管理员请核对内容再发布，替换正文时上传新版本。</p>
        <el-form-item label="标题" label-position="top"><el-input v-model="form.title" maxlength="128" /></el-form-item>
        <div class="form-row">
          <el-form-item label="分类" label-position="top"><el-input v-model="form.category" maxlength="64" /></el-form-item>
          <el-form-item label="版本" label-position="top"><el-input v-model="form.version" maxlength="32" /></el-form-item>
        </div>
        <el-form-item label="谁能查看" label-position="top"><el-radio-group v-model="form.visibility"><el-radio value="public">企业可见</el-radio><el-radio value="internal">内部使用</el-radio></el-radio-group></el-form-item>
      </el-form>
      <template #footer><el-button :disabled="saving" @click="dialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存预览</el-button></template>
    </el-dialog>
    <el-dialog v-model="previewVisible" title="内容预览" width="min(850px, 92vw)" align-center append-to-body>
      <div v-loading="previewLoading" class="preview-content">
        <template v-if="preview">
          <h2>{{ preview.document.title }}</h2>
          <p class="form-hint">版本 {{ preview.document.version }} · {{ preview.document.filename }} · {{ statusLabel[preview.document.status] }}</p>
          <p class="form-hint">请核对条款、金额和条件是否完整。段落交界处可能有少量重复内容。</p>
          <article v-for="chunk in preview.chunks" :key="chunk.id" class="preview-section"><h3>{{ chunk.location }} · 片段 {{ chunk.ordinal }}</h3><pre>{{ chunk.content }}</pre></article>
        </template>
      </div>
      <template #footer><el-button @click="previewVisible = false">关闭</el-button><el-button v-if="preview && preview.document.status !== 'published'" type="primary" :loading="busyId === preview.document.id" @click="changeStatus(preview.document, true)">确认发布</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.knowledge-page { padding: 28px; color: var(--text-primary, #243047); }
.page-header { display: flex; align-items: center; justify-content: space-between; gap: 20px; margin-bottom: 24px; }
h1 { font-size: 24px; margin: 0 0 8px; }
.page-header p, .index-status p, .form-hint { color: var(--text-secondary, #718096); font-size: 13px; line-height: 1.7; }
.index-status { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 20px; border: 1px solid var(--border, rgba(226, 232, 240, 0.7)); border-radius: 12px; background: var(--bg-card, #fff); margin-bottom: 20px; }
.index-status p { margin: 6px 0 0; }
.document-panel { padding: 16px; border-radius: 12px; background: var(--bg-card, #fff); border: 1px solid var(--border, rgba(226, 232, 240, 0.7)); }
.el-pagination { margin-top: 20px; justify-content: flex-end; }
.form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 18px; }
.preview-content { min-height: 120px; }
.preview-section { border-top: 1px solid var(--border, rgba(226, 232, 240, 0.7)); padding: 12px 0; }
.preview-section h3 { font-size: 14px; }
.preview-section pre { font-family: inherit; white-space: pre-wrap; overflow-wrap: anywhere; font-size: 14px; line-height: 1.8; }
@media (max-width: 650px) { .knowledge-page { padding: 16px; } .page-header, .index-status { align-items: flex-start; flex-direction: column; } }
</style>
