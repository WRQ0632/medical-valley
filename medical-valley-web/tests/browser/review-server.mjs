// Real App/router/services against disposable memory fixtures; never proxy a backend.
import { createServer } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath } from 'node:url'
import fs from 'node:fs'
import { mockApi, events } from './mock-api.mjs'
const root = fileURLToPath(new URL('../../', import.meta.url))
const reviewPath = new URL('./review.html', import.meta.url)
const bootstrap = `const p=new URLSearchParams(location.search);const role=p.get('reviewRole')||localStorage.getItem('park-user-role')||'super';const theme=p.get('reviewTheme')||'light';const scenario=p.get('reviewCase')||'normal';
localStorage.setItem('park-token','mock-park-'+role);localStorage.setItem('park-user-role',role);localStorage.setItem('park-user-name','模拟'+role);localStorage.setItem('settlement-token','mock-settlement');localStorage.setItem('settlement-user-name','mock_company');localStorage.setItem('settlement-user-company','示例医疗企业');localStorage.setItem('settlement-user',JSON.stringify({account:'mock_company',enterpriseName:'示例医疗企业',enterpriseUserId:1}));localStorage.setItem('park-theme',theme);localStorage.setItem('settlement-theme',theme);
const realFetch=window.fetch.bind(window);window.fetch=(input,init={})=>{const u=new URL(typeof input==='string'?input:input.url,location.origin);if(u.origin!==location.origin)return Promise.reject(new Error('mock blocks external fetch'));const headers=new Headers(init.headers);headers.set('X-Review-Case',scenario);return realFetch(input,{...init,headers})};
window.addEventListener('error',e=>parent.postMessage({kind:'runtime-error',message:e.message},location.origin));window.addEventListener('unhandledrejection',e=>parent.postMessage({kind:'runtime-error',message:String(e.reason)},location.origin));
await import('/src/main.ts');`
const html = fs
  .readFileSync(root + '/index.html', 'utf8')
  .replace(
    '<script type="module" src="/src/main.ts"></script>',
    `<script type="module">${bootstrap}</script>`,
  )
const server = await createServer({
  root,
  configFile: false,
  plugins: [
    vue(),
    {
      name: 'isolated-review',
      configureServer(s) {
        s.middlewares.use(async (req, res, next) => {
          res.setHeader(
            'Content-Security-Policy',
            "default-src 'self' data: blob:; script-src 'self' 'unsafe-inline' 'unsafe-eval'; style-src 'self' 'unsafe-inline'; connect-src 'self' ws://127.0.0.1:5181; img-src 'self' data: blob:; frame-src 'self'; form-action 'self'",
          )
          if (req.url.startsWith('/api/')) {
            try {
              await mockApi(req, res)
            } catch (e) {
              res.statusCode = 500
              res.end(
                JSON.stringify({ success: false, message: 'mock handler failed', data: null }),
              )
              console.log('MOCK HANDLER ERROR', e.message)
            }
            return
          }
          if (req.url.startsWith('/review')) {
            res.setHeader('Content-Type', 'text/html')
            res.end(fs.readFileSync(reviewPath, 'utf8'))
            return
          }
          if (req.url === '/__review-events') {
            res.setHeader('Content-Type', 'application/json')
            res.end(JSON.stringify(events))
            return
          }
          if (req.headers.accept?.includes('text/html')) {
            res.setHeader('Content-Type', 'text/html')
            res.end(await s.transformIndexHtml(req.url, html))
            return
          }
          next()
        })
      },
    },
  ],
  resolve: { alias: { '@': root + '/src' } },
  define: { 'import.meta.env.VITE_API_BASE_URL': JSON.stringify('http://127.0.0.1:5181') },
  server: { host: '127.0.0.1', port: 5181, strictPort: true },
})
await server.listen()
server.printUrls()
