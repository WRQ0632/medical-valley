import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'

// 仅取 permissionConfig 常量：usePermission 依赖 vue/pinia，测试通过源码提取配置表本身
const source = await readFile(new URL('../src/composables/usePermission.ts', import.meta.url), 'utf8')
const match = source.match(/export const permissionConfig[^{]*\{([\s\S]*?)\n\}/)
assert.ok(match, 'permissionConfig 定义必须存在')
const entries = Object.fromEntries(
  [...match[1].matchAll(/'([\w:]+)': \[([^\]]*)\]/g)].map(([, key, roles]) => [
    key,
    [...roles.matchAll(/'(\w+)'/g)].map(([, role]) => role),
  ]),
)

// 与后端 AuthUser.permissions()（AuthUserPermissionsTest 快照）保持一致，防止双端再次漂移
const BACKEND_MATRIX = {
  super: 'space:view space:create space:update space:delete space:allocate apply:view apply:create apply:update apply:delete enterprise:view enterprise:create enterprise:update enterprise:delete contract:view contract:create contract:update contract:delete parking:view parking:create parking:update parking:delete parking:assign repair:view repair:create repair:update repair:delete repair:process notice:view notice:create notice:update notice:delete notice:publish feedback:view feedback:create feedback:update feedback:delete feedback:reply admin:view admin:create admin:update admin:delete'.split(' '),
  park: 'space:view space:create space:update space:delete space:allocate apply:view apply:create apply:update apply:delete enterprise:view enterprise:create enterprise:update enterprise:delete contract:view contract:create contract:update contract:delete parking:view parking:create parking:update parking:delete parking:assign repair:view repair:create repair:update repair:delete repair:process notice:view notice:create notice:update notice:delete notice:publish feedback:view feedback:create feedback:update feedback:delete feedback:reply'.split(' '),
  property: 'space:view apply:view enterprise:view contract:view parking:view parking:create parking:update parking:assign repair:view repair:create repair:process notice:view feedback:view feedback:create feedback:reply'.split(' '),
}

test('permission config matches the backend AuthUser matrix for every shared key', () => {
  for (const [key, roles] of Object.entries(entries)) {
    for (const role of ['super', 'park', 'property']) {
      // 前端独有的 approve 语义键在后端按 apply:update 挂载，跳过其矩阵比对
      if (key.endsWith(':approve')) continue
      const backendAllows = BACKEND_MATRIX[role].includes(key)
      const frontendAllows = roles.includes(role)
      assert.equal(frontendAllows, backendAllows, `${key} 角色 ${role} 前后端不一致`)
    }
  }
})

test('previously drifted entries stay aligned', () => {
  for (const key of ['enterprise:delete', 'space:delete', 'contract:delete', 'parking:delete', 'repair:delete', 'notice:delete']) {
    assert.deepEqual(entries[key], ['super', 'park'], `${key} 应为 super+park`)
  }
  for (const key of ['parking:create', 'parking:update', 'parking:assign']) {
    assert.deepEqual(entries[key], ['super', 'park', 'property'], `${key} 应含 property`)
  }
  assert.deepEqual(entries['repair:update'], ['super', 'park'], 'repair:update 不应含 property')
  assert.deepEqual(entries['repair:process'], ['super', 'park', 'property'], 'repair:process 应含全部角色')
  assert.equal(entries['parking:checkin'], undefined, '后端无 parking:checkin 权限，键应移除')
  assert.ok(entries['space:allocate'], 'space:allocate 键应存在（与后端对齐）')
  assert.equal(entries['space:assign'], undefined, 'space:assign 键已更名为 space:allocate')
})
