<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useMediaQuery } from '@/composables/useMediaQuery'

interface Props {
  title: string
  value: number | string
  suffix?: string
  trend?: number
  trendLabel?: string
  gradient?: 'blue' | 'cyan' | 'purple' | 'orange'
  loading?: boolean
}

const props = withDefaults(defineProps<Props>(), {
  suffix: '',
  trend: 0,
  trendLabel: '',
  gradient: 'blue',
  loading: false,
})

const displayValue = ref(0)
const prefersReducedMotion = useMediaQuery('(prefers-reduced-motion: reduce)')
let animationFrameId: number | null = null

const cancelValueAnimation = () => {
  if (animationFrameId !== null) {
    cancelAnimationFrame(animationFrameId)
    animationFrameId = null
  }
}

const animateValue = (target: number) => {
  cancelValueAnimation()

  if (prefersReducedMotion.value) {
    displayValue.value = target
    return
  }

  const duration = 600
  let startTime: number | null = null
  const startValue = displayValue.value
  const easeOut = (t: number) => 1 - Math.pow(1 - t, 3)

  const tick = (timestamp: number) => {
    startTime ??= timestamp
    const elapsed = timestamp - startTime
    const progress = Math.min(elapsed / duration, 1)
    displayValue.value = Math.round(startValue + (target - startValue) * easeOut(progress))

    if (progress < 1) {
      animationFrameId = requestAnimationFrame(tick)
    } else {
      animationFrameId = null
    }
  }

  animationFrameId = requestAnimationFrame(tick)
}

onMounted(() => {
  if (typeof props.value === 'number') {
    displayValue.value = props.value
  }
})

watch(prefersReducedMotion, (reduced) => {
  if (reduced && typeof props.value === 'number') {
    cancelValueAnimation()
    displayValue.value = props.value
  }
})

watch(
  () => props.value,
  (newVal) => {
    if (typeof newVal === 'number') {
      animateValue(newVal)
    }
  }
)

onBeforeUnmount(cancelValueAnimation)
</script>

<template>
  <div class="stat-card" :class="'stat-card--' + gradient">
    <div class="stat-card__glow"></div>
    <div class="stat-card__content" v-if="!loading">
      <p class="stat-card__title">{{ title }}</p>
      <div class="stat-card__value-row">
        <span class="stat-card__value">{{ displayValue }}</span>
        <span class="stat-card__suffix" v-if="suffix">{{ suffix }}</span>
      </div>
      <div class="stat-card__trend" v-if="trend !== 0" :class="trend > 0 ? 'up' : 'down'">
        <span class="stat-card__trend-icon">
          {{ trend > 0 ? '↑' : '↓' }}
        </span>
        <span class="stat-card__trend-value">
          {{ Math.abs(trend) }}{{ trendLabel }}
        </span>
      </div>
    </div>
    <div class="stat-card__skeleton" v-else>
      <div class="skeleton-line skeleton-title"></div>
      <div class="skeleton-line skeleton-value"></div>
      <div class="skeleton-line skeleton-trend"></div>
    </div>
  </div>
</template>

<style scoped>
.stat-card {
  position: relative;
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
}

.stat-card::before {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: 16px;
  padding: 1px;
  background: linear-gradient(135deg, rgba(255,255,255,0.1), rgba(255,255,255,0));
  -webkit-mask: linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0);
  mask: linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0);
  -webkit-mask-composite: xor;
  mask-composite: exclude;
  pointer-events: none;
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 20px 40px -12px rgba(0, 0, 0, 0.15);
  border-color: var(--border-hover);
}

.stat-card__glow {
  position: absolute;
  top: -40px;
  right: -40px;
  width: 120px;
  height: 120px;
  border-radius: 50%;
  opacity: 0.5;
  filter: blur(40px);
  pointer-events: none;
  transition:
    opacity var(--motion-normal) var(--ease-out),
    transform var(--motion-normal) var(--ease-out);
}

.stat-card:hover .stat-card__glow {
  opacity: 0.8;
  transform: scale(1.2);
}

.stat-card--blue .stat-card__glow { background: radial-gradient(circle, rgba(59, 130, 246, 0.5), transparent 70%); }
.stat-card--cyan .stat-card__glow { background: radial-gradient(circle, rgba(6, 182, 212, 0.5), transparent 70%); }
.stat-card--purple .stat-card__glow { background: radial-gradient(circle, rgba(139, 92, 246, 0.5), transparent 70%); }
.stat-card--orange .stat-card__glow { background: radial-gradient(circle, rgba(249, 115, 22, 0.5), transparent 70%); }

.stat-card__content {
  position: relative;
  z-index: 1;
}

.stat-card__title {
  margin: 0;
  font-size: 12px;
  color: var(--text-secondary);
  font-weight: 500;
  letter-spacing: 0.02em;
}

.stat-card__value-row {
  display: flex;
  align-items: baseline;
  gap: 4px;
  margin-top: 8px;
}

.stat-card__value {
  font-size: 36px;
  font-weight: 800;
  color: var(--text-primary);
  line-height: 1;
  background: linear-gradient(135deg, var(--text-primary) 0%, var(--accent) 100%);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
  letter-spacing: -0.02em;
}

.stat-card__suffix {
  font-size: 14px;
  color: var(--text-muted);
  font-weight: 500;
}

.stat-card__trend {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 10px;
  font-size: 12px;
  padding: 4px 10px;
  border-radius: 20px;
  width: fit-content;
}

.stat-card__trend.up {
  background: var(--success-bg);
}

.stat-card__trend.up .stat-card__trend-icon,
.stat-card__trend.up .stat-card__trend-value {
  color: var(--success);
}

.stat-card__trend.down {
  background: var(--danger-bg);
}

.stat-card__trend.down .stat-card__trend-icon,
.stat-card__trend.down .stat-card__trend-value {
  color: var(--danger);
}

/* 骨架屏 */
.stat-card__skeleton {
  display: flex;
  flex-direction: column;
  gap: 12px;
  position: relative;
  z-index: 1;
}

.skeleton-line {
  background: linear-gradient(90deg, var(--bg-secondary) 25%, var(--bg-card) 50%, var(--bg-secondary) 75%);
  background-size: 200% 100%;
  animation: shimmer 1.8s infinite;
  border-radius: 8px;
}

.skeleton-title { width: 45%; height: 12px; }
.skeleton-value { width: 65%; height: 32px; }
.skeleton-trend { width: 30%; height: 10px; }

@keyframes shimmer {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}
</style>
