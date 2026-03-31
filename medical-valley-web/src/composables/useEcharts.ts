import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { LineChart, BarChart, PieChart, GaugeChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { onBeforeUnmount, ref } from 'vue'

let isRegistered = false

export function useEcharts() {
  if (!isRegistered) {
    use([
      CanvasRenderer,
      LineChart,
      BarChart,
      PieChart,
      GaugeChart,
      GridComponent,
      TooltipComponent,
      LegendComponent,
    ])
    isRegistered = true
  }

  const isDark = ref(document.documentElement.dataset.theme === 'dark')
  const observer = new MutationObserver(() => {
    isDark.value = document.documentElement.dataset.theme === 'dark'
  })

  observer.observe(document.documentElement, {
    attributes: true,
    attributeFilter: ['data-theme'],
  })

  onBeforeUnmount(() => {
    observer.disconnect()
  })

  return { isDark }
}
