/** 返回浏览器本地时区的今日日期，格式为 YYYY-MM-DD。 */
export function getLocalToday(): string {
  const now = new Date()
  const pad = (value: number) => String(value).padStart(2, '0')

  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}
