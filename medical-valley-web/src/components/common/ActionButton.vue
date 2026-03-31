<script setup lang="ts">
interface Props {
  type?: 'primary' | 'default' | 'danger' | 'success'
  size?: 'small' | 'medium' | 'large'
  loading?: boolean
  disabled?: boolean
  icon?: boolean
}

withDefaults(defineProps<Props>(), {
  type: 'default',
  size: 'medium',
  loading: false,
  disabled: false,
  icon: false,
})
</script>

<template>
  <button
    class="action-btn"
    :class="[
      `action-btn--${type}`,
      `action-btn--${size}`,
      { 'is-loading': loading, 'is-icon-only': icon }
    ]"
    :disabled="disabled || loading"
  >
    <span v-if="loading" class="action-btn__spinner"></span>
    <slot v-else />
  </button>
</template>

<style scoped>
.action-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
  white-space: nowrap;
}

.action-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

/* Sizes */
.action-btn--small {
  height: 28px;
  padding: 0 10px;
  font-size: 12px;
}

.action-btn--medium {
  height: 34px;
  padding: 0 14px;
  font-size: 13px;
}

.action-btn--large {
  height: 40px;
  padding: 0 18px;
  font-size: 14px;
}

/* Icon only */
.action-btn.is-icon-only.action-btn--small {
  width: 28px;
  padding: 0;
}

.action-btn.is-icon-only.action-btn--medium {
  width: 34px;
  padding: 0;
}

.action-btn.is-icon-only.action-btn--large {
  width: 40px;
  padding: 0;
}

/* Types */
.action-btn--default {
  background: var(--bg-secondary);
  color: var(--text-secondary);
  border-color: var(--border);
}

.action-btn--default:hover:not(:disabled) {
  border-color: var(--accent);
  color: var(--accent);
  background: var(--accent-soft);
}

.action-btn--primary {
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  border: none;
  box-shadow: 0 3px 10px rgba(59, 130, 246, 0.3);
}

.action-btn--primary:hover:not(:disabled) {
  box-shadow: 0 4px 14px rgba(59, 130, 246, 0.4);
  transform: translateY(-1px);
}

.action-btn--danger {
  background: var(--danger);
  color: #fff;
  border: none;
}

.action-btn--danger:hover:not(:disabled) {
  background: #dc2626;
}

.action-btn--success {
  background: var(--success);
  color: #fff;
  border: none;
}

.action-btn--success:hover:not(:disabled) {
  background: #16a34a;
}

/* Loading */
.action-btn__spinner {
  width: 14px;
  height: 14px;
  border: 2px solid rgba(255, 255, 255, 0.3);
  border-top-color: currentColor;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}
</style>
