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

- `mv_repair_order.revision` 每次实际变更 +1（相同内容与当前revision的重复保存不增加版本；旧revision仍返回409）；管理端更新工单必须携带 `expectedRevision`，不匹配返回 409。
- `completed` 为终态，不可回退到处理中等其他状态。
- 超时定时任务流转状态同样递增 `revision`，与人工更新互斥生效。

## 迁移

- 新装库：`mysql_bootstrap.sql` 已包含上述表与列，无需额外操作。
- 存量库：先备份并核对目标 schema；仅缺少 `revision` 或凭证表时执行 `sql/migration_repair_workflow.sql`。脚本不含 `USE` 语句，连接时显式指定已核实的隔离目标，例如 `mysql --host="$TARGET_DB_HOST" --port="$TARGET_DB_PORT" --user="$TARGET_DB_USER" --password --database="$TARGET_DB_NAME" < migration_repair_workflow.sql`。这些变量须来自本地安全配置；不要使用未核实的默认连接或在存量库运行 bootstrap。

## 验证

见 [服务端分页与统计](14-server-pagination.md) 验证记录：`RepairSubmissionIntegrationTest` 5 项（需 `REPAIR_DB_TEST=true` 与独立临时库）+ HTTP 冒烟。并发用例提交真实事务，不被外层回滚事务掩盖。

## 处理记录与真实时效（2026-10-21实现，已随PR #1合并main）

双端详情从 `GET /api/repairs/{id}/history`（管理端 `repair:view`）或 `GET /api/settlement/repairs/{id}/history` 读取当前工单、时间与最近100条处理记录。企业端沿用已核验 `enterprise_id` 或“记录未绑定企业且本人提交”的归属规则，禁止同名企业兜底；会话/账号状态仍须有效。读取在同一事务快照内完成，前端切换工单、关闭弹窗或切换账号后丢弃旧请求结果，读取失败可重试。

- `received_at`：新工单写入时由数据库记录的接收时间，与用户填写的 `submit_time` 分开。申报时间仍不可修改。
- `first_processed_at`：实际首次进入 `processing` 时记录，后续进度、处理人调整或超时后恢复不覆盖已有值。
- `completed_at`：实际进入 `completed` 时记录，完成后的资料更正不覆盖已有值；完成终态仍不可退回。
- 历史列为空，不按创建时间、申报时间或当前状态回填；仅修改旧的处理中/已完成工单资料不制造处理/完成时间。允许直接完成，但不会补造一次未发生的处理中流转。
- `mv_repair_event` 与工单写入同一事务，记录创建、实际更新、系统超时的操作人显示名、前后状态/处理人/进度及修订号；唯一键 `(repair_id,revision)` 防重复。创建请求重放不会增加轨迹；轨迹插入失败须回滚工单状态、时间和版本。缺少身份上下文时不伪造操作人。它用于工单处理展示，删除工单会级联删除轨迹，不替代独立保全的审计档案。
- 超时作业改为通过 `RepairService` 按ID加锁、逐单更新并写轨迹；默认仍关闭。现有超时阈值仍按 `submit_time` 起算，本轮没有改变超时判定规则。

`GET /api/repairs/stats` 保留原六字段，新增 `timing`：`responseSampleCount` / `avgResponseMinutes`、`completionSampleCount` / `avgCompletionMinutes`。响应时效为接收→首次处理，完成耗时为接收→完成；仅计两端时间存在且耗时非负的记录，完成样本还要求当前为completed。平均数单位分钟，使用微秒差计算；零样本平均数在服务层为null，JSON可省略该字段；零分钟是有效值。统计覆盖全量工单，与列表筛选无关，不代表工作时段/SLA达标率或真实维修劳动时长。

存量升级先核对 `migration_repair_workflow.sql` 的修订号等依赖，再按结构缺项执行 `migration_repair_history.sql`。新增三列为 `DATETIME(6) NULL`，新增轨迹表；脚本无固定USE、无数据回填，可重放。部署前先升级结构再运行新代码；回滚代码时保留新增列和轨迹表，避免丢失新数据。当前仅在临时合成库演练，未升级任何业务库。

验证结果见本文件下一节；现有候选版本仍保持原分支，本开发分支未合并、未部署。

## 本轮本地验证

2026-10-21，分支 `codex/repair-history-timing`，从候选 `3c525365f3d9f94b24544a0b2a472896ba3dfe3c` 独立开发：

- 后端 `APP_AI_ENABLED=false APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false SPRING_PROFILES_ACTIVE=test PAGINATION_DB_TEST=true ISOLATION_DB_TEST=true REPAIR_DB_TEST=true APPLY_TASK_DB_TEST=true ./mvnw -o test`（DB配置显式指向已核实的13421临时实例/review schema）：241项通过，0失败/错误/跳过；`check_test_results.py` 确认8类数据库门禁齐全。其中 `RepairHistoryIntegrationTest` 9项覆盖HTTP权限与认证域、同名企业越权/绑定归属与禁用账号、提交重放不重复事件、首次时间不覆盖、旧时间不伪造、直接完成、事件冲突回滚、并发更新、超时与人工完成并发、轨迹限量与删除级联、全量有效样本和零分钟。
- `npm test`：116项通过（新增4项格式化、迟到响应、关闭/切账号、失败重试回归）；`npm run build` / `npm run lint` 通过。
- `python3 -m unittest discover -s medical-valley-server/scripts/tests`：41项通过；`bash -n medical-valley-server/sql/init.sh` 通过。
- `accept_migrations.py`：89项断言通过，涵盖合成旧表/中间结构升级、25表结构对齐、历史时间为空、带新时间与轨迹的重放不丢数据。
- `accept_backup_restore.py`：两个独立临时MySQL9.6.0实例（13421→13422），25表合成数据跨实例恢复84项断言通过，含新增时间/轨迹内容与原件哈希。没有使用业务备份。
- 浏览器为真实Vue界面+隔离内存API：双端详情、旧工单未知时间、管理端样本数与时效、详情错误提示/重试入口通过；异步竞态由前端回归验证。后端真实MySQL接口权限由MockMvc集成回归验证，未将两者等同于真实目标环境浏览器全链路。

测试发现企业端history的只读事务会阻止会话惰性清理，已改为普通事务保留一致快照；新增测试数据在每例结束清理，防止污染其他归属回归。数据库版本是本地9.6.0，不代替候选CI的9.7或正式目标版本验证；本轮未推送/运行云CI、未部署，候选分支保持原提交。临时资源清理状态以HANDOFF为准。

## 真实前后端联调与提交前复核（2026-10-21）

使用全新原生MySQL9.6.0临时实例13423、schema `medical_valley_review_live_repair`；启动前核实版本、端口、datadir及专用socket，只有合成种子与本轮测试账号。后端以干净环境启动，classpath配置、test profile、AI与作业全部关闭，绑定127.0.0.1:18081；真实Vue前端5182通过同源/api代理到此后端，不注入mock身份或mock业务响应。临时CORS参数仅精确允许5182来源，未改项目默认配置。

实际验收：

1. 企业A登录并通过浏览器提交工单101；初始仅创建事件，首次处理/完成时间未记录。
2. 管理员通过浏览器将其更新为处理中（30%）再完成（100%）；企业端刷新后看到创建→处理→完成的3条轨迹与真实时间。管理端样本数由0/0变为1/1；HTTP平均耗时与数据库微秒差计算一致。
3. 两个管理页面同时编辑：另一页面先完成，旧页面保存收到409，工单与轨迹保持成功写入的版本。
4. 此处发现旧页面仅刷新列表/状态汇总、没有刷新时效统计，导致列表已完成但完成样本仍为0。统一刷新列表、汇总与处理统计；统计请求同时增加序号/账号校验与卸载失效保护，避免旧响应覆盖新统计。新增 `repair-refresh.test.mjs` 3项执行页面实际提交/刷新逻辑，覆盖409后全量刷新、迟到响应/卸载、统计失败保留原冲突提示。
5. 修复后再用工单102复验：并发写入先直接完成，旧表单保存409后无需整页刷新就更新完成样本1→2，首次响应仍为1（直接完成不伪造首次处理），数据库与统计一致；刷新页面后结果保持。
6. 同名企业B登录后列表为0，真实history接口读取A工单返回400；企业域Token访问管理接口及匿名访问返回401。管理端与企业A可见的工单101历史内容一致。HTTP补充检查共16项通过，含重放提交不重复事件、409后事件数量不变、历史时间字段缺失时前端显示未记录。

本轮 `npm test` **119项通过**，`npm run build`、`npm run lint`通过；后端未改动上一轮通过的业务实现，本轮 `./mvnw -o -DskipTests package`通过，并使用该产物完成上述真实HTTP/浏览器验收。上一节241项完整后端回归、89项迁移、84项合成恢复为同一后端实现的验证证据，本次没有把它们重复计为新增验证。JSON受全局non_null配置影响可省略未知时间/平均数/事件前值，前端DTO已如实标为可选且按未记录处理。

提交前复核了完整功能差异：管理端权限、企业归属、事务快照与锁序、首次时间保持、事件唯一键/删除级联、幂等重放、迁移重放及25表恢复脚本；修复上述刷新问题后未发现其他阻塞项。本地联调阶段仅提交 `codex/repair-history-timing`；后续已按用户授权推送并创建指向候选的PR #2，真实CI记录见[开发PR与CI](29-repair-pr-ci.md)。2026-10-21按新授权将PR #2合并至候选，合并提交 `3addd12247861334bc35570e09f10834ce7c7767`；原候选 `3c525365f3d9f94b24544a0b2a472896ba3dfe3c` 保留在历史中。随后PR #1另获授权合并main `8705dca`，具体身份和对应真实CI见[PR记录](29-repair-pr-ci.md)。尚未部署；正式MySQL版本和目标环境仍未验收。历史临时服务与凭据已清理，当前现场见HANDOFF。


## 管理端助手的真实时效输出（2026-10-21）

`ParkStatsTools.getRepairStats`继续先校验`repair:view`并仅调用已有`RepairService.getRepairStats`，在原状态数量、进度和完成率后，追加平均响应时间、平均完成耗时及各自有效样本数。复用`timing`聚合结果，不新增SQL、字段、迁移或工具写入，不按总工单数伪造时效样本。

有样本时耗时以分钟保留一位小数，固定小数点格式，不随服务器Locale改变；有效零分钟显示`0.0 分钟`。`timing`缺失、零样本、平均值未知/负数/非有限值显示“未记录”，两个指标分别处理。响应为系统接收至首次处理，完成为接收至完成；不表示工作时段SLA或维修劳动时长。工具描述和管理端系统提示同步说明这些口径；这只约束工具输出和提示，不证明真实模型会正确选择或使用工具。

本轮纯单元回归：旧实现19项测试中7项断言失败；修复后`ParkStatsToolsTest`19项及统计绑定/汇总5项，共24项通过，失败/错误/跳过均0。Service全部Mockito替身，不装配数据源或调用模型；真实隔离CI按最终PR head另核对，不把既有main的CI沿用过来。本机IDE页面及真实AI回答质量仍未重新验收。


## 超时扫描与人工完成的锁序修复（2026-10-22，本地未提交）

原超时查询虽然写了`ORDER BY id FOR UPDATE`，执行计划仍可能先锁`submit_time`次索引，再等待工单PRIMARY。人工保存先锁PRIMARY，再更新提交时间索引（例如原始秒值被分钟格式规范化），两者会形成死锁；ORDER BY输出顺序不能保证实际加锁访问路径。

扫描现在分两步：`overdueRepairIds`使用无锁一致性读发现候选ID并升序排列；随后`lockOverdueRepair(id,hours)`强制PRIMARY点查、`FOR UPDATE`当前读，重新判断pending/processing与超期条件。候选已完成、删除或不再超期则跳过。扫描发现后才变成候选的工单留待下次调度，不能把候选快照当成写入授权。
所有本批工单的timeout、revision+1和事件仍在同一个Service事务中，事件失败整批回滚。人工完成先提交时扫描跳过，不覆盖completed和完成时间；超时先提交时人工旧revision返回409，刷新后可完成。多个扫描都按ID升序点锁，重复扫描不重复递增或写事件。

此次没有新增表、索引或迁移，也没有通过捕获死锁后吞错/重试掩盖锁序。代价是每个候选多一次主键往返；本批仍持锁至提交，大批量吞吐/事务时长未做容量验收，后续若分批须另定义原子性。

新增`RepairTimeoutConcurrencyTest`四项真实MySQL回归：主键持有者人工完成与扫描等待、扫描先提交后的旧revision冲突与刷新完成、两个调度对两工单只各写一次、第二工单事件失败导致整个批次回滚。
第一项通过`performance_schema.data_lock_waits`观察真实PRIMARY等待再执行人工更新，旧SQL动态复现死锁；新SQL同用例通过，无固定sleep猜测时序。测试使用临时实例并需要读取performance_schema锁等待信息，权限不足不能当作通过。
定向18项通过；最终完整`./mvnw -o clean verify`与Surefire防跳过检查均为265项，失败/错误/跳过0，并打包成功。使用MySQL9.6.0全新临时库合成数据（随机回环端口51349），不同于CI9.7；本轮不推送，无新增真实CI、浏览器或生产验收。细节见[本地死锁修复验收](reviews/20261021-p0-baseline/05-repair-deadlock-validation.md)。

后续已拆分为独立提交并推送，PR #5功能head ce2411e 的真实MySQL9.7 push/PR四检查全部成功，后端265项且无跳过；不合并、不部署。明确提交身份和运行链接见[PR交付](reviews/20261021-p0-baseline/06-pr-ci.md)，最终文档head另以PR正文核对记录为准。
