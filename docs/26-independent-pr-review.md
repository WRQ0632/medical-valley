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

后续已将审批对象固定为8e10f6a，并于2026-10-21核实四项检查成功、Draft和无冲突，详见[最终合并审批单](27-merge-approval.md)；[目标环境表](28-target-environment-checklist.md)仍有待负责人确认项。此补录不改写下方历史run或制品收据。

独立agent发现的P2已修复并复审通过，未留下已证实的代码阻断项；修复提交已通过下列真实CI，技术层面可进入人工合并审批；后续文档提交的head仍须核对对应Checks。PR保持Draft，当前不合并main、不部署生产。目标环境配置、实际迁移差异、恢复窗口和真实模型质量仍沿用[发布清单](21-release-and-rollback.md)的未验收边界。

历史固定交付物继续属于`839de80d69337a20c4e5f2dc21e2e97d7311c7e2`与[push CI #16](https://github.com/WRQ0632/medical-valley/actions/runs/39452091626)，准确校验值见[交付记录](25-candidate-delivery.md)。本轮修改交付工具，旧CI不证明新守卫已在Actions通过；新run产生的同名artifact属于新源码SHA，不能替换旧收据或宣称字节相同。本轮无需重写历史原件。

冻结检查只验证运行时Git状态及归档字节；已忽略文件、旧产物来源和构建期间发生后又还原的改动不由该守卫证明。正式候选应从受控干净checkout重新构建，选择push事件的完整SHA，并核对具体run、receipt和文件摘要。最新CI与head结果在下方补录。


## 真实CI补录

修复提交 **`6bc2a57d35aa685c94f3fe4b70f78f0e5b7f95a1`** 对应[push CI #22](https://github.com/WRQ0632/medical-valley/actions/runs/39454949043)，Success，2分12秒；前端45秒、后端2分7秒。前端测试/lint/build、工具回归、隔离MySQL完整后端/Surefire防跳过门禁、跨实例恢复、恢复HTTP、冻结/上传及私密临时文件/容器清理全部成功。HTTP10秒，实际日志`{"passed": 32}`且`owned backend stopped`。3条SpyBean弃用警告、2条runner迁移通知未阻断。

本run的[后端交付artifact](https://github.com/WRQ0632/medical-valley/actions/runs/39454949043/artifacts/12280096671)与[前端交付artifact](https://github.com/WRQ0632/medical-valley/actions/runs/39454949043/artifacts/12280730659)属于6bc2a57，另外保留2份清单artifact。后端冻结日志明确receipt的`sourceCommit`等于完整6bc2a57、tar.gz大小36195919字节、SHA256为`d2310c86c388b8f10a33fb4d87346fe0219b8e0fb0d1b4f1c8dc86f93d26081c`，payload清单摘要为`8e44e8ce538cf0f9a278939c978f3effd6cafb1c8c76ee2950ab79595656776f`。前端冻结日志同样标完整6bc2a57，tar.gz大小618608字节、SHA256为`47003c640961c65ef4986292e577d92fbaaf17980e3fe144ad0f0743d652cd3f`，payload清单摘要为`68ff1c64d04ebebb7cf8b824215224a19cddfad904fbb3a30057b6b2cf31f324`，显式`webApiBase=""`、`requiresSameOriginApiProxy=true`。这些是日志中内部tar.gz收据，区别于GitHub页面外层ZIP摘要；本轮未重新下载解包新CI原件，不声称完成新的逐文件本机内容审计。

浏览器证据保存在仓库外`fresh-pr-review-20261021/`，包含CI汇总、恢复HTTP和冻结日志。收尾只补录文档/交接，不改应用或交付脚本；6bc2a57的结果不能改写成后续文档head的run。PR继续Draft，未合并/部署。
