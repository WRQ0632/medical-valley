<script setup lang="ts">
import {
  ElIcon,
} from 'element-plus'

import { computed } from 'vue'
import { Moon, Sunny } from '@element-plus/icons-vue'
import type { ThemeTransitionOrigin, ThemeValue } from '@/composables/useTheme'

const props = defineProps<{
  theme: ThemeValue
}>()

const emit = defineEmits<{
  toggle: [origin: ThemeTransitionOrigin]
}>()

const actionLabel = computed(() => props.theme === 'light' ? '深色模式' : '浅色模式')

const toggleTheme = (event: MouseEvent) => {
  const button = event.currentTarget as HTMLButtonElement
  const bounds = button.getBoundingClientRect()
  emit('toggle', {
    x: bounds.left + bounds.width / 2,
    y: bounds.top + bounds.height / 2,
  })
}
</script>

<template>
  <button
    type="button"
    class="theme-toggle-button"
    :title="actionLabel"
    :aria-label="actionLabel"
    @click="toggleTheme"
  >
    <el-icon :size="17">
      <component :is="theme === 'light' ? Moon : Sunny" />
    </el-icon>
  </button>
</template>

<style scoped>
.theme-toggle-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 32px;
  width: 32px;
  height: 32px;
  padding: 0;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--text-secondary);
  cursor: pointer;
  transition: background-color 0.2s var(--ease-out), color 0.2s var(--ease-out);
}

.theme-toggle-button:hover {
  background: var(--sidebar-hover);
  color: var(--text-primary);
}

.theme-toggle-button:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
</style>
