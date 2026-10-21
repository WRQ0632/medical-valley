/** 保留零分钟与未知样本的区别。 */
export const formatRepairMinutes = (minutes: number | null | undefined, count: number | undefined) =>
  !count || minutes == null || !Number.isFinite(minutes) || minutes < 0
    ? '未记录' : `${Number(minutes.toFixed(1))} 分钟`

/** 序号与身份快照保护详情回调；调用方在关闭/切换工单/卸载时调用cancel。
 * cancel只使旧回调失效，不中断已发出的HTTP请求，也不能代替服务端权限检查。
 */
export function createHistoryLoader<T>(identity: () => string | null) {
  let sequence = 0
  return {
    cancel() { sequence++ },
    async load(fetcher: () => Promise<T>, success: (value: T) => void, failure: (error: unknown) => void, done: () => void) {
      const current = ++sequence
      const account = identity()
      const active = () => current === sequence && identity() === account
      try { const value = await fetcher(); if (active()) success(value) }
      catch (error) { if (active()) failure(error) }
      finally { if (active()) done() }
    },
  }
}
