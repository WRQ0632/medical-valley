/**
 * ECharts 主题颜色工具
 * ECharts 基于 canvas 渲染，无法解析 CSS 变量，
 * 图表 option 中的颜色需按当前主题取对应的实色值。
 */

export interface ChartThemeColors {
  /** 主要文字（对应 --text-primary） */
  text: string
  /** 次要文字（对应 --text-secondary） */
  textSecondary: string
  /** 弱化文字（对应 --text-muted） */
  textMuted: string
  /** 坐标轴线（对应 --border 实色） */
  axisLine: string
  /** 分割线（对应 --border 实色） */
  splitLine: string
  /** 卡片实色背景（对应 --bg-card 实色，用于饼图描边等） */
  cardBg: string
  /** 提示框背景 */
  tooltipBg: string
  /** 提示框边框 */
  tooltipBorder: string
  /** 提示框文字 */
  tooltipText: string
}

/**
 * 按主题获取图表颜色组
 * @param isDark 是否为深色主题
 */
export function getChartTheme(isDark: boolean): ChartThemeColors {
  return isDark
    ? {
        text: '#f1f5f9',
        textSecondary: '#94a3b8',
        textMuted: '#64748b',
        axisLine: '#334155',
        splitLine: '#334155',
        cardBg: '#111827',
        tooltipBg: 'rgba(30, 41, 59, 0.95)',
        tooltipBorder: '#334155',
        tooltipText: '#f1f5f9',
      }
    : {
        text: '#1e293b',
        textSecondary: '#64748b',
        textMuted: '#94a3b8',
        axisLine: '#e2e8f0',
        splitLine: '#e2e8f0',
        cardBg: '#ffffff',
        tooltipBg: 'rgba(255, 255, 255, 0.95)',
        tooltipBorder: '#e2e8f0',
        tooltipText: '#1e293b',
      }
}
