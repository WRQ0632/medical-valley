<script setup lang="ts">
defineProps<{
  title?: string
  subtitle?: string
}>()
</script>

<template>
  <section class="page-container">
    <header v-if="title || subtitle || $slots.actions" class="page-container__header">
      <div class="page-container__intro">
        <div class="page-container__title-wrap">
          <h1 v-if="title">{{ title }}</h1>
          <span class="page-container__badge" v-if="title === '系统仪表盘'">
            <span class="page-container__badge-dot"></span>
            实时更新
          </span>
        </div>
        <p v-if="subtitle" class="page-container__subtitle">{{ subtitle }}</p>
      </div>
      <div v-if="$slots.actions" class="page-container__actions">
        <slot name="actions" />
      </div>
    </header>

    <div class="page-container__body">
      <slot />
    </div>
  </section>
</template>

<style scoped>
.page-container {
  display: flex;
  flex-direction: column;
  min-height: 100%;
}

.page-container__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 20px;
  padding: 20px 24px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.7);
  backdrop-filter: blur(16px);
  border: 1px solid rgba(255, 255, 255, 0.6);
  box-shadow:
    0 4px 20px rgba(0, 0, 0, 0.04),
    inset 0 1px 0 rgba(255, 255, 255, 0.8);
}

.page-container__intro {
  flex: 1;
  min-width: 0;
}

.page-container__title-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
}

.page-container__title-wrap h1 {
  margin: 0;
  color: var(--park-text, #1e293b);
  font-size: 24px;
  font-weight: 700;
  line-height: 1.2;
}

.page-container__badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: 999px;
  background: linear-gradient(135deg, rgba(34, 197, 94, 0.1) 0%, rgba(34, 197, 94, 0.05) 100%);
  border: 1px solid rgba(34, 197, 94, 0.2);
  color: #16a34a;
  font-size: 11px;
  font-weight: 600;
}

.page-container__badge-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #22c55e;
  animation: pulse 2s ease-in-out infinite;
}

@keyframes pulse {
  0%, 100% {
    opacity: 1;
    transform: scale(1);
  }
  50% {
    opacity: 0.6;
    transform: scale(0.85);
  }
}

.page-container__subtitle {
  margin: 8px 0 0;
  color: var(--park-text-soft, #64748b);
  font-size: 14px;
  line-height: 1.6;
}

.page-container__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.page-container__body {
  min-width: 0;
}
</style>
