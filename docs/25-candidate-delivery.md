# 25 PR复审与候选交付物

2026-10-20，任务起点`09a97ea44654ba613d75cc18e1f0d6a5019784f8`，base为`24786f7`，[PR #1](https://github.com/WRQ0632/medical-valley/pull/1)保持Draft。本轮重新检查当前代码与回归，属于同一Codex的单独审查轮次；没有第二位人工审查者批准，不将前轮报告或CI通过当作独立安全审计。

2026-10-21后续独立agent发现并修复源码守卫遗漏未跟踪文件的问题，见[独立复核记录](26-independent-pr-review.md)。本页839de80归档与校验值仍为历史原件，不改写为新提交。

## 复审范围与结论

起点相对base为47提交/408文件。先核对完整变更路径及配置、CI/交付工具，再追踪高风险调用链；样式、模块抽取与历史文档按差异清单和既有回归核对，没有重做所有页面的浏览器验收。应用运行代码未发现新增已证实缺陷；交付检查工具发现下述P2漏检，已修复并补回归。

| 路径 | 本轮核对内容 / 证据 |
|---|---|
| AuthInterceptor、WebConfig、PermissionAspect、AuthUser | 双域路径与会话类型分开，管理端权限由后端集合强制，异步线程上下文清理；AuthInterceptor/Async和权限矩阵单元回归。 |
| AuthService、SettlementAuthService、AdminService、EnterpriseVerificationService | 认证时重读账号状态，登录与改密锁账号，超管变更串行化，核验/撤销按revision及审计；对应服务单元回归，数据库并发仍由CI隔离回归覆盖。 |
| SettlementService、SettlementQueries、ApplyMaterialService/Controller | 可见性使用核验enterprise_id或允许的owner_user_id；材料先校验申请归属，再按申请ID校验材料，管理端apply:view；材料份数与审批共用申请锁。 |
| ApplyTaskService、ApplyTaskMapper、AiConversationService | 草稿按owner_user_id读取，写入按账号→任务锁序与revision门禁，提交复用正式申请入口；历史事件与任务归属均核实，报修卡片展示状态不冒充业务工单状态。 |
| RepairService、SettlementService报修、迁移脚本 | requestId凭证/载荷摘要、expectedRevision与completed终态；当前迁移不固定USE，历史按名称回填脚本仍明确排除。正式库结构未查询、未执行SQL。 |
| 前端HTTP/SSE、useAiChat、Markdown/CSV、材料下载 | 迟到响应保护当前身份，停用专用403与普通403分开；Markdown禁原始HTML，CSV阻断用户字符串公式；认证下载使用请求头，前端112项回归。 |
| 启动配置、workflow、release_manifest、package_candidate | 缺配置拒绝启动，AI/作业门禁，CI容器隔离和恢复HTTP清理；本轮主要修复与实际候选包固定在此。 |

锁序与可见性结论来自代码追踪及相应单元回归，不冒充本机真实数据库并发复现。未调用真实模型；知识可见性核对现有发布/范围检查，不代表真实RAG质量验收。

## P2：候选内容检查存在路径漏检

`release_manifest.py`原先只按整个路径开头和少量后缀判断：会放过`assets/.env.production`、`application-local.yaml`、`application.local.properties`，前端遍历也会漏掉目录符号链接；JAR未拒绝路径逃逸/符号链接条目。原CI只上传摘要，没有发现实际私密文件已被上传的证据，但这些检查不能作为归档前的内容门禁。

新增4个回归方法，修复前7个子断言失败，修复后通过。现在逐路径组件拒绝隐藏/逃逸路径、常见本地配置/密钥/备份/日志，拒绝文件/目录符号链接、特殊文件及重复JAR条目，并保留启动检查器注册验证。检查是明确规则加本轮实际内容核对，不是能识别任意伪装凭据的通用秘密扫描器。

## 候选归档契约

CI在`clean verify`、Surefire门禁和恢复HTTP验收后，将本轮实际受测JAR固定为`candidate-server-delivery`；前端test/lint/build后固定为`candidate-web-delivery`。已有两份摘要artifact保留，新增两份交付artifact，交付件保留30天，摘要14天。过期前需要由维护者转存受控制品库；当前未创建Release、未部署或承诺永久保留。

每份交付artifact包含：

- `candidate-{server,web}.tar.gz`：只含`server/<JAR>`或`web/<逐项验证的静态文件>`及`manifest.json`，不从工作目录宽泛归档。
- `manifest.json`：完整源码SHA、逐文件大小/SHA256与内容清单摘要。
- `receipt.json`与`SHA256SUMS`：归档本身的准确大小/SHA256，供接收后核验。

`package_candidate.py`入口要求实际Git HEAD等于完整SHA且工作树干净；2026-10-21起同时拒绝所有非忽略的未跟踪文件，保留已忽略构建输出。归档前重新比较将要写入的文件字节与清单，不一致则拒绝；重复输出目录拒绝覆盖，失败清除半成品。新增6项回归覆盖真实Git的错SHA/脏源、归档内容与哈希、相同输入的确定性、API缺配置/危险文件、校验后变更和中断清理。清单摘要只覆盖payload文件清单；归档SHA另算，不能混用。

前端显式使用`VITE_API_BASE_URL=''`，请求同源`/api`，`receipt.json`标记`requiresSameOriginApiProxy=true`。目标API未确认，交付件不是可直接放行的正式部署配置：需提供同源反向代理、SPA回退及SSE不缓冲设置。不含本地HTTP mock控制台、测试脚本、源码映射或本地环境配置；后端仍需显式数据源与正确profile，AI/状态作业保持关闭。

PR事件的GITHUB_SHA可能是合并测试提交；最终候选应选push事件、receipt完整SHA等于批准的分支提交，不能拿同名artifact或PR合并测试SHA替换。每次重建都应按具体run/artifact记录校验值，Maven时间戳/工具链变化可能令跨环境重建字节不同；本轮不声称跨环境位级可重现。

## 本地验证与边界

- Python工具38项通过（原28+路径漏检4+归档6），0失败。
- 无数据库的12类后端单元/最小配置测试63项，0失败/错误/跳过；离线`clean verify`打包成功。StatusScheduler测试使用mock Mapper，其日志不是实际数据库状态作业。
- 前端112项、lint、显式同源API构建通过。实际JAR通过加固内容检查，静态JS未检出旧localhost:8080、复验mock/控制台标记。
- CI YAML用Ruby标准库解析，14个run块`bash -n`与Python AST、diff检查通过。

这些本地测试未连接任何数据库、业务备份或真实模型。完整后端数据库门禁、恢复HTTP及最终归档以本轮对应SHA的真实Actions结果补录，不沿用前轮run。候选包不包含SQL迁移；累计迁移依赖与上线/回滚前置仍见[SQL说明](../medical-valley-server/sql/README.md)、[发布回滚清单](21-release-and-rollback.md)与[合并结论](24-merge-readiness.md)。保持Draft，不合并main、不部署生产。

## 已固定的候选与真实CI

候选源码固定为 **`839de80d69337a20c4e5f2dc21e2e97d7311c7e2`**（48提交/411文件）。[push CI #16](https://github.com/WRQ0632/medical-valley/actions/runs/39452091626)为Success，2分14秒；前端45秒、后端2分9秒。工具、完整后端回归/Surefire门禁、跨实例恢复、恢复HTTP、实际归档及上传全部通过；HTTP11秒，日志明确32项和owned backend stopped，私密文件删除/停容器成功。4份artifact实际可见；3条SpyBean弃用警告及2条runner迁移通知未阻断。

| CI原件（固定run） | tar.gz大小（字节） | tar.gz SHA256 |
|---|---:|---|
| [后端交付件](https://github.com/WRQ0632/medical-valley/actions/runs/39452091626/artifacts/12279601939) | 36195958 | `8077d5e90e0bba55fa472fb679e031d08a1583858a26026f1abefad93f27dbde` |
| [前端交付件](https://github.com/WRQ0632/medical-valley/actions/runs/39452091626/artifacts/12279496993) | 618607 | `42dd41a15d6ff4914d613cf7df2b13c28d898753e59bae0aa07f61373ac5601f` |

GitHub下载的是外层ZIP，表中SHA是其中的tar.gz，不能拿ZIP摘要直接对照。接收后先运行`shasum -a 256 -c SHA256SUMS`，再解到新的空目录，核对内部manifest的源码SHA与逐文件SHA；实际JAR哈希在server清单内，不能把归档哈希当JAR哈希。

仓库外另保留`candidate-delivery-20261020/local-839de80/{server,web}`的本机复建件，各自带receipt/清单。后端本机归档SHA为`b7766e6586a8987e5ef71d66659da60ab671a4027e0688cc22887141d8251ab3`，与CI原件不同，不替换CI校验值；本机前端归档与CI的tar.gz SHA一致。本机JAR入口、8份资源逐字节匹配固定候选源码，复建后端只运行63项无数据库测试，完整数据库/恢复HTTP证据属于CI原件。本轮应用源码/依赖配置相对任务起点无变化，新增工具在提交前已按相同字节通过测试。

后续收尾提交只补录文档/交接，原交付件继续指向上述SHA和run，不改写receipt为新head，不用后续同名artifact冒充本次原件。正式配置与迁移未验收，PR继续Draft，不合并、不部署；本轮未连接业务库、读取业务备份或调用真实模型。
