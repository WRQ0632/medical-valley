/**
 * ECharts 组合式函数模块
 * 提供 ECharts 图表库的初始化和主题切换功能
 */
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { LineChart, BarChart, PieChart, GaugeChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { onBeforeUnmount, ref } from 'vue'

/** 是否已注册 ECharts 组件（防止重复注册） */
let isRegistered = false

/**
 * ECharts 组合式函数
 * 初始化 ECharts 组件并监听主题变化
 * @returns isDark - 是否为深色主题的响应式引用
 */
export function useEcharts() {
  // 注册 ECharts 必要的组件（只执行一次）
  if (!isRegistered) {
    use([
      CanvasRenderer,    // Canvas 渲染器
      LineChart,         // 折线图
      BarChart,          // 柱状图
      PieChart,          // 饼图
      GaugeChart,        // 仪表盘图
      GridComponent,     // 网格组件
      TooltipComponent,  // 提示框组件
      LegendComponent,    // 图例组件
    ])
    isRegistered = true
  }

  // 监听深色/浅色主题切换
  const isDark = ref(document.documentElement.dataset.theme === 'dark')
  const observer = new MutationObserver(() => {
    isDark.value = document.documentElement.dataset.theme === 'dark'
  })

  // 监听 HTML 根元素的主题属性变化
  observer.observe(document.documentElement, {
    attributes: true,
    attributeFilter: ['data-theme'],
  })

  // 组件卸载时断开观察者
  onBeforeUnmount(() => {
    observer.disconnect()
  })

  return { isDark }
}
