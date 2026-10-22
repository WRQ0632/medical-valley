# 报修超时并发死锁本地验收（2026-10-22）

本轮由用户单独授权修复D-15，沿用`codex/local-development-after-pr3`、HEAD `67d10a2`的未提交工作树，完整保留前轮认证与底稿修改；不提交、不推送、不部署。

## 根因与最小修改

原`lockOverdueRepairs`以submit_time范围筛选、输出按ID排序，仍可先取次索引锁再等待PRIMARY；人工更新反向，真实发生死锁。ORDER BY并非锁访问路径保证。
修改仅为`RepairHistoryQueries`与`RepairService.timeoutRepairOrders`：无锁扫描候选ID，按ID升序逐条PRIMARY点锁当前读并复核状态/时间，之后保持原更新、revision递增与事件同事务。已完成/删除/不再超期候选跳过，新出现候选可待下次扫描。无迁移、无死锁吞错或自动重试。
增加逐候选SQL往返；本批仍同一事务持锁至提交，未声称完成容量/大批量验收。

## 回归证据

新增`RepairTimeoutConcurrencyTest`4项，均使用真实独立事务和合成工单；超大阈值仅筛出本测试2000年的工单。

1. 人工事务先取PRIMARY；启动超时扫描；通过performance_schema观察真实PRIMARY等待后，人工更新提交时间次索引并完成。扫描随后应返回0，不改变completed、revision、事件或完成时间。**旧SQL先运行该用例，动态复现死锁失败**，新SQL通过。
2. 超时事务先写状态/revision/事件并持锁；人工提交旧revision，观察真实锁等待再提交超时事务，人工返回版本冲突。刷新后完成，最终revision2、连续3事件，扫描不倒退completed。
3. 两个调度并发处理两工单，总处理数为2，每单只一个timeout事件，revision仅增1。
4. 第二工单下一revision事件唯一键冲突，验证第一工单和第二工单状态/版本及timeout事件全部回滚；移除故障后可正常各处理一次。

- 修复前日志：`/private/tmp/mv-repair-deadlock-before.log`，1项错误，DeadlockLoserDataAccessException（预期的缺陷复现）。
- 修复后定向：`RepairTimeoutConcurrencyTest,RepairHistoryIntegrationTest,RepairSubmissionIntegrationTest`，18项全部通过，零失败/错误/跳过；`/private/tmp/mv-repair-deadlock-after.log`。
- 最终server目录`./mvnw -o clean verify`：**265项，0失败、0错误、0跳过，打包成功**；`check_test_results.py target/surefire-reports`同样265/0/0/0；`/private/tmp/mv-repair-deadlock-full.log`。
- 本目录`repair-deadlock-evidence.json`记录工作树源码/测试指纹，区别于已提交SHA；没有用历史CI替代本轮验证。

完整命令显式设置已核实临时库的DB_URL/DB_USERNAME/DB_PASSWORD，`APP_AI_ENABLED=false APP_AI_MOCK=false APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false SPRING_PROFILES_ACTIVE=test`，四数据库测试门禁均true。
实际实例MySQL9.6.0，随机回环端口51349、目录`/private/tmp/mv-repair-review-56e2vbe0/data`，启动和导入前核实@@datadir/@@port/@@version；只导入仓库bootstrap合成种子，不使用业务备份。需读取performance_schema锁等待信息，不具备权限时不算动态用例通过。

MySQL9.7 CI、前端浏览器和目标环境部署本轮未验证。未触碰业务库、业务备份或真实模型API，未启动状态定时作业；测试仅显式调用服务方法。前轮认证回归包含在最终265项内。
