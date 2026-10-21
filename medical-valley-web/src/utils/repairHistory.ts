/** 保留零分钟与未知样本的区别。 */
export const formatRepairMinutes = (minutes: number | null | undefined, count: number | undefined) =>
  !count || minutes == null || !Number.isFinite(minutes) || minutes < 0
    ? '未记录' : `${Number(minutes.toFixed(1))} 分钟`

/** 弹窗关闭、切换工单或切换账号后，旧响应不能覆盖当前详情。 */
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
