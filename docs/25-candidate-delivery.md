# 25 PR复审与候选交付物

2026-10-20，任务起点`09a97ea44654ba613d75cc18e1f0d6a5019784f8`，base为`24786f7`，[PR #1](https://github.com/WRQ0632/medical-valley/pull/1)保持Draft。本轮重新检查当前代码与回归，属于同一Codex的单独审查轮次；没有第二位人工审查者批准，不将前轮报告或CI通过当作独立安全审计。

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

`package_candidate.py`入口要求实际Git HEAD等于完整SHA且所有已跟踪文件干净。归档前重新比较将要写入的文件字节与清单，不一致则拒绝；重复输出目录拒绝覆盖，失败清除半成品。新增6项回归覆盖真实Git的错SHA/脏源、归档内容与哈希、相同输入的确定性、API缺配置/危险文件、校验后变更和中断清理。清单摘要只覆盖payload文件清单；归档SHA另算，不能混用。

前端显式使用`VITE_API_BASE_URL=''`，请求同源`/api`，`receipt.json`标记`requiresSameOriginApiProxy=true`。目标API未确认，交付件不是可直接放行的正式部署配置：需提供同源反向代理、SPA回退及SSE不缓冲设置。不含本地HTTP mock控制台、测试脚本、源码映射或本地环境配置；后端仍需显式数据源与正确profile，AI/状态作业保持关闭。

PR事件的GITHUB_SHA可能是合并测试提交；最终候选应选push事件、receipt完整SHA等于批准的分支提交，不能拿同名artifact或PR合并测试SHA替换。每次重建都应按具体run/artifact记录校验值，Maven时间戳/工具链变化可能令跨环境重建字节不同；本轮不声称跨环境位级可重现。

## 本地验证与边界

- Python工具38项通过（原28+路径漏检4+归档6），0失败。
- 无数据库的12类后端单元/最小配置测试63项，0失败/错误/跳过；离线`clean verify`打包成功。StatusScheduler测试使用mock Mapper，其日志不是实际数据库状态作业。
- 前端112项、lint、显式同源API构建通过。实际JAR通过加固内容检查，静态JS未检出旧localhost:8080、复验mock/控制台标记。
- CI YAML用Ruby标准库解析，14个run块`bash -n`与Python AST、diff检查通过。

这些本地测试未连接任何数据库、业务备份或真实模型。完整后端数据库门禁、恢复HTTP及最终归档以本轮对应SHA的真实Actions结果补录，不沿用前轮run。候选包不包含SQL迁移；累计迁移依赖与上线/回滚前置仍见[SQL说明](../medical-valley-server/sql/README.md)、[发布回滚清单](21-release-and-rollback.md)与[合并结论](24-merge-readiness.md)。保持Draft，不合并main、不部署生产。
