<script setup lang="ts">
import { ref } from 'vue'
import { ElCheckbox, ElIcon, ElInput, ElMessageBox, ElOption, ElSelect, ElTooltip } from 'element-plus'
import { Close, Document, Plus, QuestionFilled } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import { APPLY_INDUSTRIES, APPLY_SCALES } from '@/constants/applyOptions'
import { useAiChat, type ApplyCardState, type ApplyMaterialState } from '@/composables/useAiChat'
import type { AiScope } from '@/services/ai'
import type { ApplyMaterialCategory } from '@/services/settlement'

const props = defineProps<{
  scope: AiScope
  streaming: boolean
  taskBusy: boolean
  taskError: string
}>()

const card = defineModel<ApplyCardState>('card', { required: true })
const chat = useAiChat(props.scope)
const router = useRouter()
const materialCategory = ref<ApplyMaterialCategory>('business_license')
const materialLabels: Record<ApplyMaterialCategory, string> = {
  business_license: '营业执照', legal_id: '法人身份证明', industry_qualification: '行业资质', other: '其他补充材料',
}
const MATERIAL_MAX_SIZE = 5 * 1024 * 1024
const MATERIAL_ACCEPT = '.pdf,.jpg,.jpeg,.png'
const MATERIAL_MIME_TYPES = ['application/pdf', 'image/jpeg', 'image/png']
const MATERIAL_MAX_COUNT = 5

const isBlank = (value?: string) => !value || !value.trim()
const isApplyEditing = (card: ApplyCardState) => card.status === 'editing' && !card.needsTask && !props.taskBusy

const validateMaterial = (card: ApplyCardState, file: File): string => {
  const byMime = MATERIAL_MIME_TYPES.includes(file.type)
  const byExt = /\.(pdf|jpe?g|png)$/i.test(file.name)
  if (!byMime || !byExt) return '「' + file.name + '」格式不支持，仅支持 PDF/JPG/PNG'
  if (file.size > MATERIAL_MAX_SIZE) return '「' + file.name + '」超过 5MB 大小限制'
  if (card.materials.length >= MATERIAL_MAX_COUNT) return '每份申请最多补充 ' + MATERIAL_MAX_COUNT + ' 个材料文件'
  return ''
}

const pickMaterials = async (card: ApplyCardState, event: Event) => {
  const target = event.target as HTMLInputElement
  const files = Array.from(target.files ?? [])
  target.value = ''
  let error = ''
  for (const file of files) {
    const invalid = validateMaterial(card, file)
    if (invalid) {
      error = invalid
      continue
    }
    await chat.addApplyMaterial(card, file, materialCategory.value)
    if (chat.taskError.value) { error = chat.taskError.value; break }
  }
  card.materialError = error || undefined
}

const removeMaterial = (card: ApplyCardState, material: ApplyMaterialState) => {
  void chat.deleteApplyMaterial(card, material)
}

const formatFileSize = (bytes: number) => {
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / 1024 / 1024).toFixed(1) + ' MB'
}

const deleteDraft = async (card: ApplyCardState) => {
  if (props.taskBusy || props.streaming || card.status !== 'editing') return
  try {
    await ElMessageBox.confirm(
      '删除后，申请草稿及已上传的附件将一并移除，无法恢复。确定删除吗？',
      '删除申请草稿',
      { confirmButtonText: '删除草稿', cancelButtonText: '保留草稿', type: 'warning', autofocus: false },
    )
  } catch { return }
  await chat.deleteApply(card)
}

const applySuggestedName = (card: ApplyCardState, name: string) => {
  card.payload.enterpriseName = name
  card.confirmed = false
}
const goApplyRecords = () => { void router.push('/settlement/apply') }
</script>

<template>
              <div class="apply-card" :class="`apply-card--${card.status}`">
                <div class="apply-card__header">
                  <span class="apply-card__icon">
                    <el-icon :size="14"><Document /></el-icon>
                  </span>
                  <strong>{{ card.status === 'submitted' ? '入驻申请' : '入驻申请草稿' }}</strong>
                  <span v-if="card.status === 'submitted'" class="apply-card__badge apply-card__badge--submitted">
                    已提交，申请编号 {{ card.applyNo }}
                  </span>
                  <span v-else-if="card.status === 'cancelled'" class="apply-card__badge apply-card__badge--cancelled">
                    已取消
                  </span>
                  <span v-else-if="card.status === 'submitting'" class="apply-card__badge apply-card__badge--submitting">
                    提交中...
                  </span>
                </div>
                <div class="apply-card__body">
                  <div
                    class="apply-card__field"
                    :class="{ 'apply-card__field--missing': isApplyEditing(card) && isBlank(card.payload.enterpriseName) }"
                  >
                    <label>企业名称</label>
                    <el-input
                      v-model="card.payload.enterpriseName"
                      size="small"
                      placeholder="待补充"
                      :disabled="!isApplyEditing(card)"
                    />
                  </div>
                  <div
                    class="apply-card__field"
                    :class="{ 'apply-card__field--missing': isApplyEditing(card) && isBlank(card.payload.contactName) }"
                  >
                    <label>联系人</label>
                    <el-input
                      v-model="card.payload.contactName"
                      size="small"
                      placeholder="待补充"
                      :disabled="!isApplyEditing(card)"
                    />
                  </div>
                  <div
                    class="apply-card__field"
                    :class="{ 'apply-card__field--missing': isApplyEditing(card) && isBlank(card.payload.contactPhone) }"
                  >
                    <label>联系电话</label>
                    <el-input
                      v-model="card.payload.contactPhone"
                      size="small"
                      placeholder="待补充"
                      :disabled="!isApplyEditing(card)"
                    />
                  </div>
                  <div class="apply-card__field">
                    <label>所属行业</label>
                    <el-select
                      v-model="card.payload.industry"
                      size="small"
                      clearable
                      :disabled="!isApplyEditing(card)"
                    >
                      <el-option v-for="industry in APPLY_INDUSTRIES" :key="industry" :label="industry" :value="industry" />
                    </el-select>
                  </div>
                  <div class="apply-card__field">
                    <label>企业规模</label>
                    <el-select
                      v-model="card.payload.scale"
                      size="small"
                      clearable
                      :disabled="!isApplyEditing(card)"
                    >
                      <el-option v-for="scale in APPLY_SCALES" :key="scale" :label="scale" :value="scale" />
                    </el-select>
                  </div>
                  <div class="apply-card__field">
                    <label>园区地址</label>
                    <el-input
                      v-model="card.payload.address"
                      size="small"
                      placeholder="待补充"
                      :disabled="!isApplyEditing(card)"
                    />
                  </div>
                  <div class="apply-card__field apply-card__field--top">
                    <label>申请说明</label>
                    <el-input
                      v-model="card.payload.description"
                      type="textarea"
                      :rows="2"
                      size="small"
                      placeholder="待补充"
                      :disabled="!isApplyEditing(card)"
                    />
                  </div>
                </div>
                <p v-if="card.status === 'editing'" class="apply-card__materials-tip">{{ card.savedPayload === JSON.stringify(card.payload) ? '草稿已保存' : '有未保存的修改，请保存草稿' }}</p>
                <p v-if="card.needsTask" class="apply-card__materials-tip">这张对话卡片尚未关联办理草稿，可以从卡片信息恢复办理。</p>
                <p class="apply-card__materials-tip">{{ card.status === 'submitted' ? '申请和材料已一并提交，可在申请记录中查看审核结果。' : '草稿与材料保存在当前账号下。修改后请保存草稿，刷新后可继续办理。' }}</p>
                <!-- 材料在正式提交前保存到办理任务 -->
                <div v-if="isApplyEditing(card) || card.materials.length > 0" class="apply-card__materials">
                  <div class="apply-card__materials-head">
                    <p class="apply-card__materials-tip">材料准备（具体要求由园区核验）</p>
                    <el-select v-if="isApplyEditing(card)" v-model="materialCategory" size="small" aria-label="材料类别" style="width: 150px">
                      <el-option v-for="(label, key) in materialLabels" :key="key" :label="label" :value="key" />
                    </el-select>
                    <label v-if="isApplyEditing(card)" class="apply-card__upload">
                      <el-icon :size="13"><Plus /></el-icon>
                      选择文件（{{ card.materials.length }}/{{ MATERIAL_MAX_COUNT }}）
                      <input
                        type="file"
                        class="apply-card__file-input"
                        :accept="MATERIAL_ACCEPT"
                        multiple
                        @change="pickMaterials(card, $event)"
                      />
                    </label>
                  </div>
                  <p class="apply-card__materials-tip">材料清单参考《企业入驻流程指引》。你可自行选择分类上传，材料后续由园区核验。<el-tooltip content="可参考营业执照、法人身份证明和联系人信息；特殊行业请补充相关资质。上传不代表核验通过。" placement="top"><el-icon tabindex="0" aria-label="材料说明"><QuestionFilled /></el-icon></el-tooltip></p>
                  <p v-if="card.materialError" class="apply-card__materials-error">{{ card.materialError }}</p>
                  <div v-for="(material, materialIndex) in card.materials" :key="materialIndex" class="apply-card__material">
                    <div class="apply-card__material-info">
                      <span class="apply-card__material-name">{{ material.file.name }}</span>
                      <span class="apply-card__material-meta">
                        {{ formatFileSize(material.file.size) }}
                        <template v-if="material.stored"> · {{ materialLabels[material.stored.category] }} · 已保存</template>
                        <template v-else-if="material.status === 'uploading'"> · 上传中...</template>
                      </span>
                    </div>
                    <div v-if="material.stored" class="apply-card__recognition">
                      <span>{{ material.stored.recognitionStatus === 'text_extracted' ? '已提取 PDF 文本，需核对原件' : '需人工核对（图片、扫描件或无法提取文本）' }}</span>
                      <button v-if="isApplyEditing(card) && material.stored.category === 'business_license' && material.stored.suggestedEnterpriseName" type="button" class="apply-card__material-action" @click="applySuggestedName(card, material.stored.suggestedEnterpriseName)">
                        采用识别名称：{{ material.stored.suggestedEnterpriseName }}
                      </button>
                    </div>
                    <button v-if="material.stored" type="button" class="apply-card__material-action" :disabled="props.taskBusy" @click="chat.downloadApplyMaterial(card, material)">下载核对</button>
                    <span v-if="material.status === 'error'" class="apply-card__material-error">{{ material.error || '上传失败' }}</span>
                    <button
                      v-if="isApplyEditing(card)"
                      type="button"
                      class="apply-card__material-action apply-card__material-action--remove"
                      title="移除"
                      @click="removeMaterial(card, material)"
                    >
                      <el-icon :size="13"><Close /></el-icon>
                    </button>
                  </div>
                </div>
                <p v-if="card.error" class="apply-card__error">{{ card.error }}</p>
                <el-checkbox v-if="card.status === 'editing' && !card.needsTask" v-model="card.confirmed" :disabled="props.taskBusy">我已核对申请信息及所附材料，确认提交给园区审核</el-checkbox>
                <p v-if="props.taskError" class="apply-card__error">{{ props.taskError }} <button type="button" class="apply-card__material-action" :disabled="props.taskBusy" @click="chat.reloadApply()">重新加载任务</button></p>
                <div v-if="card.status === 'editing' && card.needsTask" class="apply-card__actions">
                  <button type="button" class="apply-card__btn apply-card__btn--primary" :disabled="props.taskBusy || props.streaming" @click="chat.restoreApplyDraft(card)">
                    {{ props.taskBusy ? '恢复中…' : '恢复为办理草稿' }}
                  </button>
                </div>
                <div v-else-if="card.status === 'editing'" class="apply-card__actions">
                  <button type="button" class="apply-card__btn apply-card__btn--danger" :disabled="props.taskBusy || props.streaming" @click="deleteDraft(card)">删除草稿</button>
                  <button type="button" class="apply-card__btn" :disabled="props.taskBusy" @click="chat.saveApply(card)">{{ props.taskBusy ? '处理中…' : '保存草稿' }}</button>
                  <button
                    type="button"
                    class="apply-card__btn apply-card__btn--primary"
                    :disabled="props.taskBusy || !card.confirmed"
                    @click="chat.confirmApply(card)"
                  >
                    确认提交申请及材料
                  </button>
                </div>
                <div v-else-if="card.status === 'submitted'" class="apply-card__actions">
                  <button type="button" class="apply-card__btn apply-card__btn--primary" @click="goApplyRecords">
                    查看申请记录
                  </button>
                </div>
              </div>
</template>
<style scoped src="./ApplyDraftCard.css"></style>
