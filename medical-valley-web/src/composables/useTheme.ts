import { onMounted, ref } from 'vue'

export type ThemeValue = 'light' | 'dark'

export interface ThemeTransitionOrigin {
  x: number
  y: number
}

interface ViewTransitionHandle {
  finished: Promise<void>
  skipTransition?: () => void
}

const transitionClass = 'theme-transitioning'
const transitionProperties = [
  '--theme-transition-x',
  '--theme-transition-y',
  '--theme-transition-radius',
] as const

/** 统一管理布局主题状态、独立持久化键与用户触发的主题转场。 */
export function useTheme(storageKey: string) {
  const theme = ref<ThemeValue>('light')
  const root = document.documentElement
  let transitionSequence = 0
  let activeTransition: ViewTransitionHandle | null = null

  const clearTransitionStyles = () => {
    root.classList.remove(transitionClass)
    for (const property of transitionProperties) {
      root.style.removeProperty(property)
    }
  }

  const applyTheme = (value: ThemeValue) => {
    theme.value = value
    localStorage.setItem(storageKey, value)

    // 转场快照和 ECharts 的主题观察器都依赖这两个根节点状态同步更新。
    root.classList.toggle('dark', value === 'dark')
    root.dataset.theme = value
  }

  const initializeTheme = () => {
    const savedTheme = localStorage.getItem(storageKey)
    const value = savedTheme === 'light' || savedTheme === 'dark'
      ? savedTheme
      : window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'

    // 首次应用主题沿用存储优先、系统偏好兜底的行为，不播放转场。
    applyTheme(value)
  }

  const toggleTheme = (origin?: ThemeTransitionOrigin) => {
    const nextTheme = theme.value === 'light' ? 'dark' : 'light'
    const transitionDocument = document
    const startViewTransition = document.startViewTransition
    const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches

    if (!startViewTransition || reduceMotion || !origin) {
      transitionSequence += 1
      activeTransition?.skipTransition?.()
      activeTransition = null
      clearTransitionStyles()
      applyTheme(nextTheme)
      return
    }

    const sequence = ++transitionSequence
    const viewportWidth = window.innerWidth
    const viewportHeight = window.innerHeight
    const radius = Math.hypot(
      Math.max(origin.x, viewportWidth - origin.x),
      Math.max(origin.y, viewportHeight - origin.y),
    )

    root.style.setProperty('--theme-transition-x', `${origin.x}px`)
    root.style.setProperty('--theme-transition-y', `${origin.y}px`)
    root.style.setProperty('--theme-transition-radius', `${radius}px`)
    root.classList.add(transitionClass)

    try {
      const transition = startViewTransition.call(transitionDocument, () => applyTheme(nextTheme))
      activeTransition = transition
      const cleanup = () => {
        if (sequence !== transitionSequence) return
        activeTransition = null
        clearTransitionStyles()
      }

      void transition.finished.then(cleanup, cleanup)
    } catch {
      if (sequence === transitionSequence) {
        activeTransition = null
        clearTransitionStyles()
        applyTheme(nextTheme)
      }
    }
  }

  onMounted(initializeTheme)

  return { theme, toggleTheme }
}
