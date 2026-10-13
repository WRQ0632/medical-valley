<script setup lang="ts">
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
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
  catch { statusError.value = '索引状态暂不可用' }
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
    ElMessage.warning('请选择不超过 5 MB 的 PDF、DOCX、Markdown 或 TXT 文件')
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
    ElMessage.success('已保存为草稿，请核对解析内容后发布')
    await showPreview(result.id)
  } catch (error) { notifyError(error) }
  finally { saving.value = false }
}
const changeStatus = async (row: KnowledgeDocument, publish: boolean) => {
  try {
    await ElMessageBox.confirm(publish
      ? `发布“${row.title}”后，AI 将可检索其内容。相同标题与可见范围的旧版本会停用。`
      : `停用“${row.title}”后，AI 将不再检索该资料。`, publish ? '发布资料' : '停用资料', {
      confirmButtonText: publish ? '确认发布' : '确认停用', cancelButtonText: '取消', type: 'warning',
    })
    busyId.value = row.id
    const updated = publish ? await publishKnowledge(row.id) : await disableKnowledge(row.id)
    if (preview.value?.document.id === row.id) preview.value.document = updated
    await load()
    await refreshStatus()
    ElMessage.success(publish ? '资料已发布，索引正在更新' : '资料已停用')
  } catch (error) { if (error !== 'cancel' && error !== 'close') notifyError(error) }
  finally { busyId.value = null }
}
const remove = async (row: KnowledgeDocument) => {
  try {
    await ElMessageBox.confirm(`删除“${row.title}”将同时删除原文件和解析内容。`, '删除资料', {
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
  try { await rebuildKnowledge(); await refreshStatus(); ElMessage.success('已开始重建索引') }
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
      <div><h1>知识库管理</h1><p>维护园区制度与办事资料，让 AI 回答有据可查。</p></div>
      <el-button type="primary" @click="openUpload">上传资料</el-button>
    </header>
    <section class="index-status">
      <div>
        <strong>{{ statusError || indexStatus?.message || '正在获取索引状态' }}</strong>
        <span v-if="indexStatus?.state === 'ready'"> · {{ indexStatus.chunkCount }} 个知识片段</span>
        <p>只有已发布资料用于问答。企业可见资料向企业端开放，内部资料仅供管理端使用。</p>
        <p v-if="indexStatus?.state === 'unconfigured'">请先在 <router-link to="/park/ai-setting">AI 设置</router-link> 中配置并启用向量模型。</p>
      </div>
      <el-button :disabled="indexStatus?.state === 'building'" @click="rebuild">重建索引</el-button>
    </section>
    <section class="document-panel">
      <el-table v-loading="loading" :data="documents" empty-text="暂无资料，上传一份园区制度开始使用">
        <el-table-column prop="title" label="标题" min-width="180" />
        <el-table-column prop="category" label="分类" width="110" />
        <el-table-column prop="version" label="版本" width="90" />
        <el-table-column label="可见范围" width="120"><template #default="{ row }">{{ row.visibility === 'public' ? '企业可见' : '仅管理端' }}</template></el-table-column>
        <el-table-column label="状态" width="100"><template #default="{ row }: { row: KnowledgeDocument }"><el-tag :type="row.status === 'published' ? 'success' : 'info'">{{ statusLabel[row.status] }}</el-tag></template></el-table-column>
        <el-table-column prop="chunkCount" label="片段数" width="85" />
        <el-table-column prop="updatedAt" label="更新时间" width="170" />
        <el-table-column label="操作" min-width="290"><template #default="{ row }">
          <el-button link type="primary" @click="showPreview(row.id)">预览</el-button>
          <el-button link @click="openEdit(row)">编辑</el-button>
          <el-button v-if="row.status !== 'published'" link type="success" :disabled="busyId !== null" @click="changeStatus(row, true)">发布</el-button>
          <el-button v-else link type="warning" :disabled="busyId !== null" @click="changeStatus(row, false)">停用</el-button>
          <el-button link @click="download(row)">原文件</el-button>
          <el-button link type="danger" :disabled="busyId !== null" @click="remove(row)">删除</el-button>
        </template></el-table-column>
      </el-table>
      <el-pagination v-model:current-page="page" :total="total" :page-size="20" layout="total, prev, pager, next" @current-change="load" />
    </section>
    <el-dialog v-model="dialog" :title="editingId === null ? '上传知识资料' : '编辑资料信息'" width="560px" destroy-on-close :close-on-click-modal="!saving">
      <el-form label-position="top" @submit.prevent="save">
        <el-form-item v-if="editingId === null" label="文件"><input ref="fileInput" type="file" accept=".pdf,.docx,.md,.txt" :disabled="saving" @change="selectFile" /></el-form-item>
        <p v-if="editingId === null" class="form-hint">最大 5 MB。文本文件请使用 UTF-8；扫描 PDF 暂不支持。上传后可预览解析内容。</p>
        <p v-else class="form-hint">修改信息后将回到草稿。替换正文请上传新版本，预览确认后再发布。</p>
        <el-form-item label="标题"><el-input v-model="form.title" maxlength="128" /></el-form-item>
        <div class="form-row">
          <el-form-item label="分类"><el-input v-model="form.category" maxlength="64" /></el-form-item>
          <el-form-item label="版本"><el-input v-model="form.version" maxlength="32" /></el-form-item>
        </div>
        <el-form-item label="可见范围"><el-radio-group v-model="form.visibility"><el-radio value="public">企业可见</el-radio><el-radio value="internal">仅管理端</el-radio></el-radio-group></el-form-item>
      </el-form>
      <template #footer><el-button :disabled="saving" @click="dialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存并预览</el-button></template>
    </el-dialog>
    <el-dialog v-model="previewVisible" title="解析内容预览" width="min(850px, 92vw)">
      <div v-loading="previewLoading" class="preview-content">
        <template v-if="preview">
          <h2>{{ preview.document.title }}</h2>
          <p class="form-hint">版本 {{ preview.document.version }} · {{ preview.document.filename }} · {{ statusLabel[preview.document.status] }}</p>
          <p class="form-hint">请核对条款和表格中的金额、条件是否完整。长段落切分处会保留少量重叠内容。</p>
          <article v-for="chunk in preview.chunks" :key="chunk.id" class="preview-section"><h3>{{ chunk.location }} · 片段 {{ chunk.ordinal }}</h3><pre>{{ chunk.content }}</pre></article>
        </template>
      </div>
      <template #footer><el-button @click="previewVisible = false">关闭</el-button><el-button v-if="preview && preview.document.status !== 'published'" type="primary" :loading="busyId === preview.document.id" @click="changeStatus(preview.document, true)">确认内容并发布</el-button></template>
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
.preview-content { min-height: 120px; max-height: 65vh; overflow-y: auto; }
.preview-section { border-top: 1px solid var(--border, rgba(226, 232, 240, 0.7)); padding: 12px 0; }
.preview-section h3 { font-size: 14px; }
.preview-section pre { font-family: inherit; white-space: pre-wrap; overflow-wrap: anywhere; font-size: 14px; line-height: 1.8; }
@media (max-width: 650px) { .knowledge-page { padding: 16px; } .page-header, .index-status { align-items: flex-start; flex-direction: column; } }
</style>
