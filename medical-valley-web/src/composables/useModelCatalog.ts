import { ref } from 'vue'
import type { ModelCatalogItem } from '@/services/ai'

/** 地址/密钥变化或关闭弹窗时使旧请求失效，避免串用模型列表。 */
export const useModelCatalog = (fetchModels: () => Promise<ModelCatalogItem[]>) => {
  const models = ref<ModelCatalogItem[]>([])
  const loading = ref(false)
  const error = ref('')
  const loaded = ref(false)
  let sequence = 0
  const invalidate = () => {
    sequence++
    models.value = []
    loading.value = false
    error.value = ''
    loaded.value = false
  }
  const load = async () => {
    const current = ++sequence
    loading.value = true
    error.value = ''
    try {
      const result = await fetchModels()
      if (current !== sequence) return null
      models.value = result
      loaded.value = true
      return result
    } catch (e) {
      if (current === sequence) {
        models.value = []
        error.value = e instanceof Error ? e.message : '模型列表读取失败'
      }
      return null
    } finally {
      if (current === sequence) loading.value = false
    }
  }
  return { models, loading, error, loaded, load, invalidate }
}
