import { onMounted, onUnmounted, ref } from 'vue'

/** 响应式媒体查询：初始值同步取当前状态，随后监听变化 */
export const useMediaQuery = (query: string) => {
  const media = window.matchMedia(query)
  const matches = ref(media.matches)
  const update = () => {
    matches.value = media.matches
  }
  onMounted(() => media.addEventListener('change', update))
  onUnmounted(() => media.removeEventListener('change', update))
  return matches
}
