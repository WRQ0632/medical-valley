# 15 报修工作流：提交幂等与乐观锁（2026-10-13）

报修是双端都会写入的工单数据，网络重试、双击、刷新重提都会产生重复单；管理端多人同时处理同一工单会互相覆盖。本轮为报修链路增加幂等提交与乐观锁。

## 提交幂等（防重复建单）

- 客户端提交前生成 UUID `requestId`：同一草稿的失败重试复用同一 ID；编辑内容视为新的提交意图，生成新 ID。前端实现见 `medical-valley-web/src/utils/repairSubmission.ts`（企业端 `createRepairSubmission`、管理端 `createManagedRepairSubmission`）。
- 服务端凭证表 `mv_repair_submission(user_type, user_id, request_id)` 为主键，另存请求内容 SHA-256 `request_hash` 与首个成功响应快照 `response_json`。
- 语义：同账号同 `requestId` 且内容相同 → 返回首个响应快照（不重复建单，即使工单后来被删除也不重建）；同 `requestId` 内容不同 → 409（`ResourceConflictException`）。`requestId` 缺失或非法 → 400。
- 企业端 `POST /api/settlement/repairs/submit`（`user_type=settlement`）与管理端 `POST /api/repairs`（`user_type=park`）使用各自命名空间，互不相同。管理端创建必须经 `createManagedRepair`（要求登录管理员且具备 `repair:create`）。
- 事务：提交与写凭证在同一事务；事务回滚不留工单也不留凭证。提交路径先锁账号行（`FOR UPDATE`）再查凭证；凭证查询也是锁定读，保证并发重试串行化。
- 禁用或已删除账号提交/重放凭证返回 403（`SecurityException`）。

## 乐观锁与终态

- `mv_repair_order.revision` 每次更新 +1；管理端更新工单必须携带 `expectedRevision`，不匹配返回 409。
- `completed` 为终态，不可回退到处理中等其他状态。
- 超时定时任务流转状态同样递增 `revision`，与人工更新互斥生效。

## 迁移

- 新装库：`mysql_bootstrap.sql` 已包含上述表与列，无需额外操作。
- 存量库：先备份并核对目标 schema；仅缺少 `revision` 或凭证表时执行 `sql/migration_repair_workflow.sql`。脚本不含 `USE` 语句，连接时显式指定已核实的隔离目标，例如 `mysql --host="$TARGET_DB_HOST" --port="$TARGET_DB_PORT" --user="$TARGET_DB_USER" --password --database="$TARGET_DB_NAME" < migration_repair_workflow.sql`。这些变量须来自本地安全配置；不要使用未核实的默认连接或在存量库运行 bootstrap。

## 验证

见 [服务端分页与统计](14-server-pagination.md) 验证记录：`RepairSubmissionIntegrationTest` 5 项（需 `REPAIR_DB_TEST=true` 与独立临时库）+ HTTP 冒烟。并发用例提交真实事务，不被外层回滚事务掩盖。
