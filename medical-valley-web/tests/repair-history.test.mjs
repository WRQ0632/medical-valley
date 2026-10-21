import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
const source = await readFile(new URL('../src/utils/repairHistory.ts', import.meta.url), 'utf8')
const compiled = ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ESNext } }).outputText
const { formatRepairMinutes, createHistoryLoader } = await import(`data:text/javascript;base64,${Buffer.from(compiled).toString('base64')}`)
const deferred = () => { let resolve, reject; const promise = new Promise((a,b) => { resolve=a;reject=b });return { promise,resolve,reject } }
test('timing labels distinguish zero, unavailable, invalid and rounded duration', () => {
  assert.equal(formatRepairMinutes(0,1),'0 分钟')
  assert.equal(formatRepairMinutes(null,0),'未记录')
  assert.equal(formatRepairMinutes(undefined,1),'未记录')
  assert.equal(formatRepairMinutes(20,0),'未记录')
  assert.equal(formatRepairMinutes(-1,1),'未记录')
  assert.equal(formatRepairMinutes(NaN,1),'未记录')
  assert.equal(formatRepairMinutes(12.345,2),'12.3 分钟')
})
test('late success or failure cannot overwrite a newer repair or finish its loading state', async () => {
  const loader=createHistoryLoader(()=>'account');const old=deferred();const newer=deferred();const events=[]
  const a=loader.load(()=>old.promise,x=>events.push(x),()=>events.push('old error'),()=>events.push('old done'))
  const b=loader.load(()=>newer.promise,x=>events.push(x),()=>{},()=>events.push('new done'))
  old.reject(new Error('stale'));await a;assert.deepEqual(events,[])
  newer.resolve('new history');await b;assert.deepEqual(events,['new history','new done'])
})
test('close or account change suppresses in-flight history',async()=>{
  let account='a';const loader=createHistoryLoader(()=>account);const events=[]
  const old=deferred();const a=loader.load(()=>old.promise,x=>events.push(x),()=>events.push('error'),()=>events.push('done'))
  loader.cancel();old.resolve('closed');await a
  const next=deferred();const b=loader.load(()=>next.promise,x=>events.push(x),()=>events.push('error'),()=>events.push('done'))
  account='b';next.resolve('previous account');await b;assert.deepEqual(events,[])
})
test('active failure permits retry without retaining stale content',async()=>{
  const loader=createHistoryLoader(()=>'a');const events=[]
  await loader.load(()=>Promise.reject(new Error('failed')),()=>{},e=>events.push(e.message),()=>events.push('done'))
  await loader.load(()=>Promise.resolve('retried'),x=>events.push(x),()=>{},()=>events.push('done'))
  assert.deepEqual(events,['failed','done','retried','done'])
})
