# 26 全新上下文独立PR复核

2026-10-21，对[Draft PR #1](https://github.com/WRQ0632/medical-valley/pull/1)派出`fork_turns=none`审查agent。它未继承实现对话，先读项目约束、Git现场和完整差异，独立追踪实现/测试，再核对旧报告。主agent负责复现、修复和文档，审查agent只读，修复后再次独立复核增量。这是独立agent审查，不是独立人工批准或全面安全保证。

## 范围与发现

审查起点`7ea9a115ba46efb0d9e992d4d540cf6918238d37`，已fetch核对base仍为`24786f7fea210413d97a3b8c38614d38180fce7b`，50提交、411文件，未落后base。完整差异清单已核对，重点追踪双域认证、后端权限、企业核验/撤销与归属SQL、申请/材料/草稿、报修幂等/修订与终态、管理员并发保护、事务锁序、迁移依赖和CI/归档身份；另对照聚合Mapper拆分前后SQL。未重做每个页面或逐项动态数据库验收。

确认1项P2：`scripts/package_candidate.py`原来的`git diff-index --quiet HEAD`忽略未跟踪文件。合成Git仓库在已提交基线后新增`src/main/java/UncommittedFeature.java`，状态为`?? src/`，调用真实`require_source(repo, HEAD)`仍成功。Maven/Vite可能编译未提交生产源码，收据却仍标原SHA，破坏源码身份守卫。该复现不证明既有干净Actions checkout的原件受到污染。

最小修复保留HEAD核对，改用`git status --porcelain=v1 --untracked-files=all`检查已跟踪及非忽略的未跟踪变更；输出只用于判断，不记录文件名或内容。新增3项回归覆盖未跟踪Java/Vue（含空格路径）、暂存新增和忽略target/dist。修复前2个未跟踪子断言失败，修复后通过；独立agent复核增量并重跑工具测试通过。

权限、企业归属、并发事务与迁移路径未发现其他达到报告标准的新增缺陷。审查过程中任务时间排序猜测在核对`DATETIME(6)`后撤回，不作为已修问题。应用源码、SQL、依赖和接口无本轮变更。

## 实测与边界

| 验证 | 本轮结果 |
|---|---|
| Python `python3 -m unittest discover -s medical-valley-server/scripts/tests -v` | 修复前新增回归2个子断言失败；修复后41项通过，主agent及独立agent分别执行。 |
| 前端 `npm test` | 审查agent执行112项通过；本轮无前端实现变更，未重复build/lint。 |
| 后端离线指定11类无数据库服务回归 | 审查agent执行64项通过，0失败/错误/跳过，AI和状态作业关闭。 |
| 完整差异与增量 | `git diff --check`通过；base未变化；修复仅交付守卫、回归和文档。 |

后端复演命令（在`medical-valley-server/`，只选无数据库类）：

```sh
APP_AI_ENABLED=false APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false ./mvnw -o -Dtest=AdminServiceTest,AuthServiceTest,SettlementAuthServiceTest,PasswordChangeSessionTest,EnterpriseAccountPasswordServiceTest,ApplyTaskServiceTest,ApplyMaterialServiceTest,RepairWorkflowTest,SettlementApplySubmissionTest,NotificationServiceTest,ParkingAssignmentServiceTest test
```

Surefire报告位于`medical-valley-server/target/surefire-reports/`，后续测试会覆盖；工具红/绿日志分别在`/private/tmp/mv-fresh-review-red.log`和`/private/tmp/mv-fresh-review-tools.log`。

本轮本机未启动数据库/业务应用，未执行迁移、读取业务备份、连接业务库或调用真实模型。锁序和归属结论来自代码/单元测试；不冒充新的数据库并发实测、浏览器全流程或真实模型验收。

## 最终合并结论与交付身份

独立agent发现的P2已修复并复审通过，未留下已证实的代码阻断项；最新提交须通过对应真实CI后方可进入人工合并审批。PR保持Draft，当前不合并main、不部署生产。目标环境配置、实际迁移差异、恢复窗口和真实模型质量仍沿用[发布清单](21-release-and-rollback.md)的未验收边界。

历史固定交付物继续属于`839de80d69337a20c4e5f2dc21e2e97d7311c7e2`与[push CI #16](https://github.com/WRQ0632/medical-valley/actions/runs/39452091626)，准确校验值见[交付记录](25-candidate-delivery.md)。本轮修改交付工具，旧CI不证明新守卫已在Actions通过；新run产生的同名artifact属于新源码SHA，不能替换旧收据或宣称字节相同。本轮无需重写历史原件。

冻结检查只验证运行时Git状态及归档字节；已忽略文件、旧产物来源和构建期间发生后又还原的改动不由该守卫证明。正式候选应从受控干净checkout重新构建，选择push事件的完整SHA，并核对具体run、receipt和文件摘要。最新CI与head结果在下方补录。
