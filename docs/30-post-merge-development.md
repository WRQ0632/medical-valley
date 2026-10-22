# 30 合并后本地开发与剩余缺口

最新状态（2026-10-23）：PR #6已按明确授权合并main `e179dad51085d001c40a1cc247f1de8b4a4fd4f9`，合并后[真实CI](https://github.com/WRQ0632/medical-valley/actions/runs/39773948360)前后端两项均Success，包含隔离MySQL9.7与恢复后HTTP验收。认证失败窗口与新密码策略随本次进入main；此前认证计算保护/报修锁序修复随PR #5进入main。本地main确认无独有提交后同步到e179dad，已从该提交建立`codex/post-pr6-local-development`；六份合并后整理文档已单独提交971d4d0并随本分支推送；旧分支保留，不部署。

须改密生命周期与管理端自助改密已按批准方案本地实现，见[验收记录](reviews/20261021-p0-baseline/11-password-lifecycle-validation.md)。功能及恢复验收夹具修复已推送，见[PR #7交付记录](reviews/20261021-p0-baseline/12-password-lifecycle-pr-ci.md)，不合并、不部署；目标库迁移、存量账号名单及开放证据仍待核实。

## 当前剩余项与建议顺序

1. **安全剩余项按边界处置**：认证计算保护、失败窗口及新密码统一规则已实现并合并main，[本轮验收](reviews/20261021-p0-baseline/08-auth-window-password-validation.md)记录真实范围；仍需可信代理证据、须改密目标落地证据及旧输入上限方案，另有NAT/分布式/账号collation/重启和多实例边界。最小窗口不等于这些G3项目已关闭；不自动扩展到部署或风险接受。
2. **验证基线**：后端无库子集覆盖率和前端映射限制已有底稿，不能再列为“从未测量”；完整隔离库覆盖率及可信前端源码映射尚未补齐。先明确工具/范围，不设拍脑袋门槛。见[覆盖率底稿](reviews/20261021-p0-baseline/02-coverage-baseline.md)。
3. **隔离部署演练与离线AI问题集**：可以准备执行方案与合成样本，不依赖真实模型授权；演练前核查当前Docker/替代运行环境、隔离入口和数据源。真实模型调用仍需另行明确授权与预算边界，目标环境部署仍未获准。见[目标环境表](28-target-environment-checklist.md)。
4. **业务扩展继续按需求确认**：联系方式、扫描件OCR、SLA口径、多实例协调保留为需求/条件项，不因清单出现而自动实现。

认证事务外计算保护（7入口、默认并发2、满载429）、会话清理锁序及报修无锁候选+PRIMARY点锁复核已完成并随PR #5合并；报修completed终态、revision和处理记录保持一致，不再当成未修缺陷。各轮证据及限制见[交付记录](reviews/20261021-p0-baseline/06-pr-ci.md)。本节是建议，不代表下一轮功能实现授权。

## 前期开发背景（PR #3/#4阶段）

历史状态：PR #3合并main d2ae0d7后建立codex/local-development-after-pr3，格式提交81a6c2c与助手时效功能随后随PR #4合并main0efaeff。下文原始分支表、数字与阶段计划仅保留当时范围，不当作当前待办。

2026-10-21，按维护者授权更新合并状态、核对本地main后同步，并从最新main新建开发分支。本轮仅做Git身份、源码和文档静态核对；未启动业务应用、数据库或模型，不将静态检查写成新一轮动态验收。下列顺序为开发建议，不是全部功能已获实现授权。

## 原始基线与分支快照（PR #1合并后）

| 项目 | 核对结果 |
|---|---|
| PR #1 | 已合并main并关闭；[PR链接](https://github.com/WRQ0632/medical-valley/pull/1) |
| main合并提交 | `8705dca70b9ff1e6b231381031561867b01670b9`，父提交为原main `24786f7fea210413d97a3b8c38614d38180fce7b`与候选 `62dbfaab7381f0cc01ebfb3f12f6271ddcf6253a` |
| main真实CI | [push run39559565874](https://github.com/WRQ0632/medical-valley/actions/runs/39559565874)前后端均Success；前端1分1秒、后端隔离MySQL9.7检查2分24秒。此为合并当轮实测，本轮只引用，不重复计数 |
| 本地main同步前 | `2e5516ce2fa5d8b5464bb2382a4ee4e9d374a983`；fetch后`git rev-list --left-right --count main...origin/main`为`0 27`，`git merge-base --is-ancestor main origin/main`成功，无本地独有提交 |
| 同步方式 | `git switch main`后`git merge --ff-only origin/main`；未使用reset或force，不丢弃任何独有历史 |
| 新开发分支 | `codex/post-merge-local-development`，从上述main建立；本轮修复与注释文档在此分支分开提交推送，保持main未变 |
| 保留分支 | 候选`codex/release-candidate-20261020@62dbfaa`、报修开发`codex/repair-history-timing@b428acc`均保留；本轮不再修改main或候选 |

本轮保留进入任务时已有的未提交HANDOFF内容，并替换为新任务快照。旧候选、功能源码、main merge SHA及artifact身份分别记录，不将已有收据重标为新SHA。

## 已完成，不能再当作新缺口

- 报修双端处理轨迹、服务端真实接收/首次处理/完成时间与有效样本平均耗时；幂等、旧revision冲突和completed终态；见[报修流程](15-repair-workflow.md)。历史时间未知、直接完成没有首次处理时间属于如实记录。
- 入驻草稿保存/恢复、材料上传/原件下载、用户确认提交和企业隔离已有实现与专项验收；见[业务验收](16-business-acceptance.md)。不把普通流程已有实现误写为“等待Agent实现”。
- 本地main历史不分叉；无需额外rebase、cherry-pick或覆盖提交。

## 剩余功能缺口与建议顺序

| 顺序 / 类型 | 已核对事实与源码依据 | 建议范围与完成标准 |
|---|---|---|
| 1：现有能力贯通（本轮已实现） | [ParkStatsTools.getRepairStats](../medical-valley-server/src/main/java/com/medicalvalley/server/ai/tool/ParkStatsTools.java)复用timing聚合，输出实际响应/完成分钟数与各自有效样本；元数据和管理端提示同步 | repair:view仍先于Service调用，未知/零样本不伪造0；19项工具纯单元回归通过，规则与范围见[报修流程](15-repair-workflow.md)。真实模型使用质量仍未验收 |
| 2：使用支持能力 | [帮助页](../medical-valley-web/src/views/help/index.vue)目前要求用户向园区管理人员获取联系方式，暂无实际园区电话或配置入口 | 园区若需要自助支持，可定义管理员维护联系方式的需求；需真实负责人提供资料，不填虚构电话。不影响现有报修或申请流程，暂不自行建设配置模块 |
| 3：材料识别扩展 | [ApplyMaterialRecognition](../medical-valley-server/src/main/java/com/medicalvalley/server/service/ApplyMaterialRecognition.java)仅本地提取文本PDF并返回企业名候选；非PDF、扫描文本为空等返回manual_required | 扫描件OCR仍未实现，证照真实性也未验收。若确定需要，先选本地方案并使用自造样本验证；不得把文字识别当材料真实性结论，不请求真实模型或上传业务材料 |
| 4：业务统计扩展，需先定口径 | [repairTimingStats SQL](../medical-valley-server/src/main/java/com/medicalvalley/server/mapper/RepairHistoryQueries.java)目前是全量平均响应/完成耗时与样本数；[超时作业](../medical-valley-server/src/main/java/com/medicalvalley/server/job/StatusScheduler.java)按提交时间及配置小时阈值处理 | 工作时段SLA、按类型/时段统计、超时率是可选新需求，尚非已承诺功能。先确认起算、暂停/非工作日和样本口径，再扩展接口；不得用当前平均耗时冒充SLA达标率 |
| 条件项：多实例/规模 | [AiAdmissionLimiter](../medical-valley-server/src/main/java/com/medicalvalley/server/ai/service/AiAdmissionLimiter.java)使用进程内Map/Set；[KnowledgeService](../medical-valley-server/src/main/java/com/medicalvalley/server/ai/service/KnowledgeService.java)使用InMemoryEmbeddingStore及本地buildLock | 多副本前需共享限流/索引协调，规模增大前需测量再选择增量索引或向量存储。单实例本地开发无需立刻引入Redis或新数据库 |
| 受限验收项：真实AI/RAG | 工具、检索与流式接入代码已存在，mock和纯单元测试不证明真实工具选择、命中率、拒答质量或费用 | 继续暂缓真实模型；可先准备合成问题集及离线验收标准。未来真实调用须另有明确授权，不能因本清单自动启用 |

这是定向梳理，不是全库新一轮安全审计，也未发现和动态复现新的权限或事务缺陷；不把已有设计边界列为新增Bug。报修轨迹仅返回最近100条、随工单删除级联的行为已有文档，不自动扩大为永久审计需求。

## 发布与验收待办，不混入本轮功能开发

[目标环境表](28-target-environment-checklist.md)的运行版本、数据源、配置、实际迁移、发布件、业务备份恢复、回滚窗口与目标冒烟仍待确认。新增`migration_repair_history.sql`已列入M04，结构存在与实际执行是两回事。历史25表合成恢复不能证明业务备份可恢复；main CI成功也不代表已部署或选定正式交付件。

当前不部署、不执行迁移、不访问`127.0.0.1:3306/medical_valley`或`backups/`，不调用真实模型。顺序1已完成纯单元回归；仅在后续数据库行为发生变化时按项目门禁准备并核实新临时库。


## 注释与文档一致性核对（2026-10-21）

本轮静态分析覆盖启动配置、双域认证、报修写入/轨迹/统计、聊天持久化、前端请求与列表共享逻辑，并对照入口、架构、API、数据库和SQL说明。修正过时的默认数据源、24表架构图、启动必然收敛、场地使用趋势与合同签订趋势混淆等描述；补充幂等凭证、revision冲突、事务事件、最近100条、零样本及迟到请求边界。没有启动业务应用、访问数据库或模型，也不声称是全库安全审计。

新后端README成为可跟踪入口，原HELP.md仍为本机忽略文件；原有历史验收SHA/数字保留。此前统计参数绑定修复、MockitoSpyBean迁移和泛型清理已单独整理为修复提交e9be15b，本轮注释增量与其区分；IDE重新构建后的页面复验仍待维护者完成。


## 本轮PR交付（2026-10-21）

用户授权在当前开发分支将故障修复和注释文档分开提交、推送并创建指向main的PR，暂不合并、不部署。首个修复提交`e9be15b`仅包含MVC显式路径绑定、编译参数名、MockitoSpyBean迁移、聊天消息泛型清理及两项回归；注释与文档在后续独立提交，不把它们混入首个修复。

提交前本机指定无数据库回归5项通过、0失败/错误/跳过；15个注释文件可执行内容与注释整理前快照一致，42份Markdown文件目标无缺失。正式CI须按最终远端head核对push及PR检查，不能沿用main8705dca或前一个提交的绿色结果。最终PR编号、完整SHA及真实运行结果以PR现场和本次交付回复为准；本地IDE页面及真实模型质量不在此结论内。
