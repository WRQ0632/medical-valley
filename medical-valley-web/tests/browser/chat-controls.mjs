// Visible test controls only; these are never imported by the production app.
const scenario = new URLSearchParams(location.search).get('reviewCase') || sessionStorage.getItem('review-chat-case')
let runtimeErrors = 0
window.addEventListener('message', event => {
  if (event.origin === location.origin && event.data?.kind === 'runtime-error') runtimeErrors++
})
const panel = document.createElement('aside')
panel.setAttribute('aria-label', '隔离复验控制台')
panel.style.cssText = 'position:fixed;bottom:0;left:0;right:0;z-index:99999;background:#182538;color:white;padding:8px;display:flex;gap:12px;align-items:center;font:12px system-ui'
panel.innerHTML = '<strong>本地 HTTP mock</strong><span></span><button>释放迟到响应</button><button>模拟切换新账号</button><output></output>'
panel.querySelector('span').textContent = scenario
const [release, account] = panel.querySelectorAll('button')
release.onclick = async () => { await fetch('/__review-gates?release=' + encodeURIComponent(scenario), { method: 'POST' }); await audit() }
account.onclick = () => {
  localStorage.setItem('settlement-token', 'mock-new-account')
  localStorage.setItem('settlement-user-name', 'mock_new_company')
  localStorage.setItem('settlement-user-company', '新模拟企业')
  localStorage.setItem('settlement-user', JSON.stringify({ account: 'mock_new_company', enterpriseName: '新模拟企业', enterpriseUserId: 2 }))
}
async function audit() {
  const gates = await (await fetch('/__review-gates')).json()
  const keys = ['settlement-token', 'settlement-user-name', 'settlement-user-company', 'settlement-user']
  panel.querySelector('output').textContent = '挂起 ' + (gates[scenario] || 0) + '；企业字段 ' + keys.filter(key => localStorage.getItem(key) !== null).length + '/4；园区会话 ' + (localStorage.getItem('park-token') ? '保留' : '无') + '；账号 ' + (localStorage.getItem('settlement-user-name') || '已清除') + '；运行错误 ' + runtimeErrors + '；页面 ' + location.pathname
}
document.body.append(panel)
setInterval(audit, 500)
await audit()
