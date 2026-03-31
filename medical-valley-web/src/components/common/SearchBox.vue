<script setup lang="ts">
import { Search } from '@element-plus/icons-vue'

interface Props {
  modelValue: string
  placeholder?: string
  width?: string
}

withDefaults(defineProps<Props>(), {
  placeholder: '搜索...',
  width: '240px',
})

const emit = defineEmits<{
  'update:modelValue': [value: string]
  'search': []
}>()

const handleInput = (e: Event) => {
  emit('update:modelValue', (e.target as HTMLInputElement).value)
}

const handleKeyup = (e: KeyboardEvent) => {
  if (e.key === 'Enter') {
    emit('search')
  }
}
</script>

<template>
  <div class="search-box" :style="{ width }">
    <el-icon class="search-box__icon" :size="14"><Search /></el-icon>
    <input
      type="text"
      class="search-box__input"
      :value="modelValue"
      :placeholder="placeholder"
      @input="handleInput"
      @keyup="handleKeyup"
    />
  </div>
</template>

<style scoped>
.search-box {
  position: relative;
  display: inline-flex;
  align-items: center;
}

.search-box__icon {
  position: absolute;
  left: 10px;
  color: var(--text-muted);
  pointer-events: none;
}

.search-box__input {
  width: 100%;
  height: 32px;
  padding: 0 12px 0 32px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--bg-secondary);
  color: var(--text-primary);
  font-size: 13px;
  outline: none;
  transition: all 0.2s var(--ease-out);
  box-sizing: border-box;
}

.search-box__input::placeholder {
  color: var(--text-muted);
}

.search-box__input:focus {
  border-color: var(--accent);
  background: var(--bg-card);
  box-shadow: 0 0 0 3px var(--accent-soft);
}
</style>
