<script setup lang="ts">
import { ElIcon } from 'element-plus'
import { Search } from '@element-plus/icons-vue'

defineProps<{
  modelValue: string
  placeholder: string
  ariaLabel?: string
}>()

const emit = defineEmits<{
  'update:modelValue': [value: string]
  enter: []
}>()

function handleInput(event: Event) {
  emit('update:modelValue', (event.target as HTMLInputElement).value)
}
</script>

<template>
  <div class="park-search-box">
    <ElIcon :size="16" aria-hidden="true"><Search /></ElIcon>
    <input
      :value="modelValue"
      type="text"
      :placeholder="placeholder"
      :aria-label="ariaLabel ?? placeholder"
      @input="handleInput"
      @keyup.enter="emit('enter')"
    />
  </div>
</template>

<style scoped>
.park-search-box {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: var(--park-search-padding, 0 12px);
  height: var(--park-search-height, 36px);
  border-radius: 8px;
  background: var(--bg-secondary);
  color: var(--text-muted);
}

.park-search-box input {
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  font-size: var(--park-search-font-size, 13px);
  color: var(--text-primary);
  outline: none;
}

.park-search-box input::placeholder {
  color: var(--text-muted);
}
</style>
