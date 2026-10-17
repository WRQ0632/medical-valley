<script setup lang="ts">
defineProps<{
  title: string
  subtitle?: string
  loading?: boolean
}>()
</script>

<template>
  <div class="chart-card">
    <div class="chart-card__header">
      <div class="chart-card__title-wrap">
        <h3 class="chart-card__title">{{ title }}</h3>
        <p class="chart-card__subtitle" v-if="subtitle">{{ subtitle }}</p>
      </div>
      <slot name="actions"></slot>
    </div>
    <div class="chart-card__body">
      <div class="chart-card__loading" v-if="loading">
        <div class="chart-card__spinner"></div>
      </div>
      <slot v-else></slot>
    </div>
  </div>
</template>

<style scoped>
.chart-card {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding: 16px 18px;
  border-radius: 16px;
  background: var(--bg-card);
  backdrop-filter: blur(20px);
  -webkit-backdrop-filter: blur(20px);
  border: 1px solid var(--border);
  overflow: hidden;
  transition:
    transform var(--motion-fast) var(--ease-out),
    box-shadow var(--motion-fast) var(--ease-out),
    border-color var(--motion-fast) var(--ease-out);
  box-sizing: border-box;
  position: relative;
}

.chart-card::before {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: 16px;
  padding: 1px;
  background: linear-gradient(135deg, rgba(255,255,255,0.15), rgba(255,255,255,0));
  -webkit-mask: linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0);
  mask: linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0);
  -webkit-mask-composite: xor;
  mask-composite: exclude;
  pointer-events: none;
}

.chart-card:hover {
  box-shadow: 0 16px 32px -8px rgba(0, 0, 0, 0.12);
  border-color: var(--border-hover);
  transform: translateY(-2px);
}

.chart-card__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 12px;
  flex-shrink: 0;
}

.chart-card__title {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
  letter-spacing: 0.01em;
}

.chart-card__subtitle {
  margin: 4px 0 0;
  font-size: 11px;
  color: var(--text-muted);
}

.chart-card__body {
  flex: 1;
  min-height: 0;
  position: relative;
  border-radius: 12px;
  overflow: hidden;
}

.chart-card__loading {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--bg-card);
  border-radius: 12px;
}

.chart-card__spinner {
  width: 36px;
  height: 36px;
  border: 3px solid var(--border);
  border-top-color: var(--accent);
  border-radius: 50%;
  animation: spin 0.9s cubic-bezier(0.4, 0, 0.2, 1) infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}
</style>
