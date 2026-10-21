<script setup lang="ts">
import {
  ElButton,
  ElDialog,
} from 'element-plus'

/** 通用详情对话框：label/value 列表展示记录详情，长内容自动换行 */
defineProps<{
  title: string
  fields: { label: string; value: string | number | null | undefined }[]
}>()

const visible = defineModel<boolean>({ required: true })
</script>

<template>
  <el-dialog v-model="visible" :title="title" width="min(560px, 92vw)" align-center append-to-body>
    <dl class="detail-list">
      <div v-for="field in fields" :key="field.label" class="detail-list__row">
        <dt>{{ field.label }}</dt>
        <dd>{{ field.value === null || field.value === undefined || field.value === '' ? '—' : field.value }}</dd>
      </div>
    </dl>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.detail-list {
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.detail-list__row {
  display: flex;
  gap: 14px;
  font-size: 13px;
  line-height: 1.6;
}

.detail-list__row dt {
  width: 84px;
  flex-shrink: 0;
  color: var(--text-muted, #94a3b8);
}

.detail-list__row dd {
  margin: 0;
  color: var(--text-primary, #1e293b);
  word-break: break-word;
  white-space: pre-wrap;
}
</style>
