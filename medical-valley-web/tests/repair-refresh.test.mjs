import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
const compile = source => ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ESNext } }).outputText
const utility = await readFile(new URL('../src/utils/repairHistory.ts', import.meta.url), 'utf8')
const { createHistoryLoader } = await import(`data:text/javascript;base64,${Buffer.from(compile(utility)).toString('base64')}`)
const page = await readFile(new URL('../src/views/park/repair/index.vue', import.meta.url), 'utf8')
const actual = page.slice(page.indexOf('const loadRepairs ='), page.indexOf('\n/** 导出'))
  + page.slice(page.indexOf('const timingError ='), page.indexOf('\n/** 本地时区'))
  + page.slice(page.indexOf('const submitRepair ='), page.indexOf('\n/** 报修详情'))
const deferred = () => { let resolve, reject; const promise = new Promise((a,b) => { resolve=a;reject=b }); return { promise, resolve, reject } }
const tick = () => new Promise(resolve => setImmediate(resolve))
class ApiError extends Error { constructor(message,status) { super(message);this.status=status } }
function harness(status=409) {
  const pending=[], messages=[], calls=[]; let dispose
  const ref = value => ({ value })
  const repairStats=ref({ timing:{ completionSampleCount:0, avgCompletionMinutes:null } })
  const input={ ref,createHistoryLoader,localStorage:{getItem:()=> 'admin'},repairStats,
    getRepairStats:()=>{ const request=deferred();pending.push(request);return request.promise },
    reload:async()=>calls.push('list'),loadSummary:async()=>calls.push('summary'),
    onBeforeUnmount:fn=>{dispose=fn},submitting:ref(false),dialogVisible:ref(true),
    repairForm:{content:'合成报修',reporter:'测试',phone:'13800000000'},dialogMode:ref('edit'),currentRepair:ref({id:101}),
    updateRepair:async()=>{throw new ApiError('工单已被修改',status)},createRepair:()=>{},managedSubmission:{},
    ElMessage:value=>messages.push(value),ApiError }
  const setup = new Function('deps',`const {${Object.keys(input).join(',')}}=deps;${compile(actual)};return {submitRepair,loadRepairStats,timingError,timingLoading}`)(input)
  return {...setup,repairStats,pending,messages,calls,dispose:()=>dispose(),submitting:input.submitting,dialogVisible:input.dialogVisible}
}
test('409 refreshes list, totals AND real timing before reporting the conflict',async()=>{
  const h=harness();const submission=h.submitRepair();await tick()
  assert.deepEqual(h.calls,['list','summary']);assert.equal(h.pending.length,1)
  h.pending[0].resolve({timing:{completionSampleCount:1,avgCompletionMinutes:12}});await submission
  assert.equal(h.repairStats.value.timing.completionSampleCount,1)
  assert.equal(h.submitting.value,false);assert.equal(h.dialogVisible.value,true)
  assert.equal(h.messages.at(-1).message,'工单已被修改')
})
test('late timing request cannot overwrite conflict refresh or finish current loading',async()=>{
  const h=harness();const old=h.loadRepairStats();const conflict=h.submitRepair();await tick()
  assert.equal(h.pending.length,2)
  h.pending[0].resolve({timing:{completionSampleCount:0}});await old
  assert.equal(h.timingLoading.value,true)
  h.pending[1].resolve({timing:{completionSampleCount:1}});await conflict
  assert.equal(h.repairStats.value.timing.completionSampleCount,1)
  const disposed=h.loadRepairStats();h.dispose();h.pending[2].resolve({timing:{completionSampleCount:99}});await disposed
  assert.equal(h.repairStats.value.timing.completionSampleCount,1)
})
test('timing refresh failure remains visible without swallowing original conflict',async()=>{
  const h=harness();const conflict=h.submitRepair();await tick()
  h.pending[0].reject(new Error('统计服务失败'));await conflict
  assert.equal(h.timingError.value,true);assert.equal(h.timingLoading.value,false)
  assert.equal(h.messages.at(-1).message,'工单已被修改');assert.equal(h.submitting.value,false)
})
