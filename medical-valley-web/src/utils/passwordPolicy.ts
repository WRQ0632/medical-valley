/** 新密码的即时提示；弱口令清单与最终校验由服务端统一强制。登录/原密码不得调用。 */
export const newPasswordError = (password: string, account?: string): string | null => {
  const length = Array.from(password).length
  if (length < 15 || length > 128) return '新密码长度须为15～128个字符'
  if (password !== password.trim() || password.charCodeAt(0) <= 0x20 || password.charCodeAt(password.length - 1) <= 0x20) return '密码首尾不能包含空白字符'
  if (account && password.toLowerCase() === account.trim().toLowerCase()) return '密码不能与账号相同'
  return null
}
