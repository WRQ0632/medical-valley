import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import vm from 'node:vm'
import { fileURLToPath } from 'node:url'
import { parse, compileScript, compileTemplate } from '@vue/compiler-sfc'
import { createSSRApp, effectScope } from 'vue'
import { renderToString } from '@vue/server-renderer'
import ts from 'typescript'

const require = createRequire(import.meta.url)
const { ID_INJECTION_KEY, ZINDEX_INJECTION_KEY } = require('element-plus')
const sourceRoot = new URL('../src/', import.meta.url)

// Execute the real SFC setup/template with in-memory API failures; no browser or backend.
function loadView(relative, service) {
  const scope = effectScope()
  const cache = new Map()
  const vue = { ...require('vue'), onMounted() {}, onUnmounted() {} }
  const evaluate = (source, filename) => {
    const module = { exports: {} }
    const compiled = ts.transpileModule(source, {
      compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
    }).outputText
    const resolve = (name) => {
      if (name === 'vue') return vue
      if (name === 'vue-router') return { useRouter: () => ({ push() {} }) }
      if (name === '@/stores/auth') return { useAuthStore: () => ({ userInfo: { role: 'super' } }) }
      if (name.endsWith('.css')) return {}
      if (name.startsWith('@/services/'))
        return new Proxy(service, {
          get: (target, key) => (key in target ? target[key] : async () => []),
        })
      if (name.startsWith('@/')) {
        if (!cache.has(name)) {
          const url = new URL(`${name.slice(2)}.ts`, sourceRoot)
          cache.set(name, evaluate(readFileSync(url, 'utf8'), fileURLToPath(url)))
        }
        return cache.get(name)
      }
      return require(name)
    }
    vm.runInNewContext(
      compiled,
      {
        module,
        exports: module.exports,
        require: resolve,
        console,
        Error,
        setTimeout,
        clearTimeout,
        setInterval,
        clearInterval,
        localStorage: { getItem: () => 'super' },
      },
      { filename },
    )
    return module.exports
  }
  const url = new URL(relative, sourceRoot)
  const { descriptor } = parse(readFileSync(url, 'utf8'), { filename: fileURLToPath(url) })
  const script = compileScript(descriptor, { id: 'load-errors' })
  const component = evaluate(script.content, relative).default
  const state = scope.run(() => component.setup({}, { expose() {} }))
  const template = compileTemplate({
    source: descriptor.template.content,
    filename: relative,
    id: 'load-errors',
    ssr: true,
    ssrCssVars: [],
    compilerOptions: { bindingMetadata: script.bindings },
  })
  assert.equal(template.errors.length, 0)
  const { ssrRender } = evaluate(template.code, `${relative}:template`)
  return {
    state,
    stop: () => scope.stop(),
    render: () => {
      const app = createSSRApp({ ...component, setup: () => state, ssrRender })
      app.component('router-link', { template: '<a><slot /></a>' })
      app.provide(ID_INJECTION_KEY, { prefix: 1, current: 0 })
      app.provide(ZINDEX_INJECTION_KEY, { current: 0 })
      app.directive('loading', { getSSRProps: () => ({}) })
      return renderToString(app)
    },
  }
}

for (const failure of [false, true]) {
  test(`apply materials: stale ${failure ? 'failure' : 'success'} cannot replace another application's attachments`, async (t) => {
    const requests = []
    const fixture = loadView('views/park/apply/index.vue', {
      listApplyMaterialsAdmin: () => new Promise((resolve, reject) => requests.push({ resolve, reject })),
    })
    t.after(fixture.stop)
    fixture.state.currentRecord.value = { id: 1 }
    const old = fixture.state.loadMaterials(1)
    fixture.state.currentRecord.value = { id: 2 }
    const latest = fixture.state.loadMaterials(2)
    requests[1].resolve([{ id: 22, fileName: 'second.pdf' }])
    await latest
    if (failure) requests[0].reject(new Error('旧申请材料失败'))
    else requests[0].resolve([{ id: 11, fileName: 'first.pdf' }])
    await old
    assert.equal(fixture.state.materials.value[0].id, 22)
    assert.equal(fixture.state.materialsError.value, '')
    assert.equal(fixture.state.materialsLoading.value, false)
  })
}

for (const spec of [
  {
    rows: 'documents',
    view: 'knowledge',
    api: 'listKnowledge',
    load: 'load',
    empty: '暂无资料，请上传园区制度',
    paged: true,
  },
  {
    rows: 'configs',
    view: 'ai-setting',
    api: 'getAiConfigList',
    load: 'loadConfigs',
    empty: '暂无模型配置',
    paged: false,
  },
  {
    rows: 'rows',
    view: 'enterprise-accounts',
    api: 'listEnterpriseAccounts',
    load: 'load',
    empty: '暂无匹配的企业账号',
    paged: true,
  },
]) {
  test(`${spec.view}: late responses cannot replace the latest successful list`, async (t) => {
    const requests = []
    const fixture = loadView(`views/park/${spec.view}/index.vue`, {
      [spec.api]: () => new Promise((resolve, reject) => requests.push({ resolve, reject })),
    })
    t.after(fixture.stop)
    const old = fixture.state[spec.load]()
    const latest = fixture.state[spec.load]()
    const rows = [{ id: 42, name: 'latest' }]
    requests[1].resolve(spec.paged ? { records: rows, total: 1 } : rows)
    await latest
    requests[0].reject(new Error('迟到的旧请求错误'))
    await old
    assert.equal(fixture.state[spec.rows].value[0].id, 42)
    assert.equal(fixture.state.listError.value, '')
    assert.equal(fixture.state.loading.value, false)
  })
  test(`${spec.view}: failed load stays visible, never claims empty, and retry recovers`, async (t) => {
    let fail = true
    const fixture = loadView(`views/park/${spec.view}/index.vue`, {
      [spec.api]: async () => {
        if (fail) throw new Error('模拟列表请求失败')
        return spec.paged ? { records: [], total: 0 } : []
      },
    })
    t.after(fixture.stop)
    await fixture.state[spec.load]()
    assert.equal(fixture.state.listError.value, '模拟列表请求失败')
    const failed = await fixture.render()
    assert.ok(failed.includes('模拟列表请求失败'))
    assert.ok(failed.includes('重新加载'))
    assert.ok(
      !failed.includes(spec.empty),
      'failed request must not render a successful empty state',
    )
    fail = false
    await fixture.state[spec.load]()
    assert.equal(fixture.state.listError.value, '')
    const recovered = await fixture.render()
    assert.ok(!recovered.includes('模拟列表请求失败'))
    assert.ok(
      recovered.includes(spec.empty),
      'only a successful empty response renders the empty state',
    )
  })
}
