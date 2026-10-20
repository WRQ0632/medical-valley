/** Auth redirects must not recreate either session that the app just cleared. */
export function seedReviewAuth(storage, pathname, role, theme) {
  if (!['/settlement/login', '/settlement/register', '/park/login', '/login'].includes(pathname)) {
    storage.setItem('park-token', 'mock-park-' + role)
    storage.setItem('park-user-role', role)
    storage.setItem('park-user-name', '模拟' + role)
    storage.setItem('settlement-token', 'mock-settlement')
    storage.setItem('settlement-user-name', 'mock_company')
    storage.setItem('settlement-user-company', '示例医疗企业')
    storage.setItem('settlement-user', JSON.stringify({ account: 'mock_company', enterpriseName: '示例医疗企业', enterpriseUserId: 1 }))
  }
  storage.setItem('park-theme', theme)
  storage.setItem('settlement-theme', theme)
}
