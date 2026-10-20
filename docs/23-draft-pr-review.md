# 23 草稿PR完整差异审查与恢复后HTTP验收

2026-10-20创建[草稿PR #1](https://github.com/WRQ0632/medical-valley/pull/1)，base为`main`，head为`codex/release-candidate-20261020`。保持Draft，不合并、不部署。审查由当前Codex执行，不是独立人员批准或上线许可。

## 范围与方法

fetch核实base为`24786f7fea210413d97a3b8c38614d38180fce7b`，任务开始head为`3fa0e96`，相对base为41提交/399文件，包含此前37项历史提交；未只审查最近4项整理提交。完整路径清单、增加/删除行数与内容摘要见[文件清单](reviews/candidate-files-20261020.json)：清单快照head为`baef336`，包含本轮CI工具和第一处修复，共401文件。随后SSE修复及本文档补录另经定向diff和回归核对，不把清单快照SHA当成最终head。

全范围核对变更清单、构建/依赖、SQL/迁移、文档、测试和模块移动，按风险重点追踪控制器→服务→Mapper及前端请求→状态→页面。UI样式抽取与文案、纯文档变更核对引用和既有验收范围，未重新逐页做浏览器视觉验收。文件模式扫描没有发现私密路径、私钥、疑似live Key/Token；模式扫描不等于完整凭据审计。

| 范围（快照文件数） | 核对重点与证据 |
|---|---|
| 后端运行代码154 | 双认证域/权限、账号核验与归属、登录改密/会话撤销、超级管理员保护、材料与草稿锁序/版本、报修幂等与终态、全量统计、AI关闭/mock/SSE/知识可见性；以现有单元及隔离数据库回归验证，未调用真实模型 |
| 数据库19 | 新装与迁移区别、结构迁移依赖、不自动按名称核验、幂等补列/索引、时间字段保留、24表备份恢复；旧固定USE的历史回填脚本有明确禁止机械重放说明，未执行任何业务库脚本 |
| 前端运行代码105 | 路由/角色与服务端契约、分页及全量统计、字典响应式、双端会话清理、材料认证下载、异步消息及草稿恢复、布局主题；发现并修复下述两项 |
| 后端测试45、前端测试20 | 检查数据库门禁和并发/失败回归，避免将跳过算通过；新增前端测试实际先失败再修复 |
| 验收工具14、构建/CI/开发配置12 | 容器身份/端口、配置覆盖、无真实AI、工具失败/退出/清理、仅上传安全摘要；新增受控HTTP验收及8项工具回归 |
| 文档32 | 迁移/权限/发布回滚说明与实现的对应关系；保留历史验收版本，不把9.6浏览器结果改称9.7浏览器通过 |

## 已复现并修复的问题

### P2：历史申请卡片迟到后混入当前对话

位置：`medical-valley-web/src/composables/useAiChat.ts`的`selectConversation`。循环在调用`await restoreEntry`之前校验generation/身份，但恢复申请卡片还会异步读取办理任务；期间新建或切换对话后，旧任务返回仍追加到当前messages。账号切换也可导致旧状态继续被修改，没有服务端越权证据。

动态证据：`tests/apply-task.test.mjs`新增新建对话、切换其他对话、账号变更3项，修复前3项均失败，出现old-event旧卡片；修复后通过。最小修复是在await返回后、追加消息前再次核对generation和currentIdentity，提交`baef336`。

### P2：企业SSE停用账号响应未触发统一会话失效处理

位置：`medical-valley-web/src/services/ai.ts`的`streamChat`。普通HTTP请求已支持403+`SETTLEMENT_ACCOUNT_DISABLED`，SSE入口只处理401，导致被停用后仅聊天请求失败而旧本地会话仍保留。服务端已拒绝请求，未发现停用账号还能访问数据的证据。

动态证据：`tests/ai-apply-confirm.test.mjs`新增3项，停用码企业SSE分支修复前失败；普通403与管理端分支作为保护用例通过。最小修复保留响应code，仅在企业域的401或专用停用403委托现有会话失效函数；迟到token保护继续由该函数负责。

未将既有已修问题、设计边界、弃用警告或静态假设重复列为新缺陷。上述修复后的最终版本须看对应head的Actions，不能拿修复前运行替代。

## 新增CI恢复后HTTP链路

恢复服务显式只映射`127.0.0.1:13391`。`accept_ci_restored_http.py`核实容器镜像/版本/datadir/UUID（前置准备与恢复脚本）、实际映射和`medical_valley_review_*_restored` schema后，以固定JDBC启动自己拥有的JAR进程；监听`127.0.0.1:18081`，端口占用时拒绝启动。使用仓库外700目录与classpath-only配置，不继承JAVA_TOOL_OPTIONS、Spring覆盖或代理；密码只通过子进程环境传递，AI/mock/作业关闭并使用test profile。health同时检查db=up、ai=disabled，确认子进程仍在运行后才发送合成会话。

HTTP脚本不跟随重定向，actor文件600，覆盖恢复会话/核验归属、草稿字段与版本、草稿/正式材料/知识原件字节、跨账号拒绝、提交任务及会话目录保留、恢复后草稿保存与旧版本拒绝、发号器/审计/公告已读/报修凭证，以及清空合成恢复库会话后401、用恢复密码哈希重新登录、退出后再次401。新增随机密码仅保存到私有actor文件和合成数据库哈希，未写入Git/报告。

无论HTTP成功或异常，finally停止并等待自己启动的后端；必要时kill兜底。私有启动日志600，CI always删除整个演练目录，最终停止服务容器。不会上传SQL、密码、会话、启动日志或原始Surefire XML，仍只上传候选摘要JSON。脚本只删除合成恢复schema的会话，不是生产恢复工具。

## 实测证据与范围

- Python工具`python3 -m unittest discover -s scripts/tests -v`：28项通过，新增8项覆盖错误映射/目标、外部配置污染、端口占用、异常清理/超时kill、readiness和重定向；没有本机数据库连接。
- CI YAML解析及12条run的`bash -n`通过；`git diff --check`通过。
- [真实push CI #4](https://github.com/WRQ0632/medical-valley/actions/runs/39444123541)：`efd18a7`，Success，2分3秒；后端2分0秒，新增恢复HTTP步骤6秒，日志明确`{"passed":32}`和`owned backend stopped`。该提交尚不包含后续两项前端修复。
- 本地两项前端修复后：105项测试通过（0失败/跳过）、含vue-tsc的Vite构建、只读lint均通过。运行日志在仓库外临时目录。包含全部运行代码修复的`335159e`已通过[真实push CI #8](https://github.com/WRQ0632/medical-valley/actions/runs/39445154383)，2分15秒，前端57秒、后端2分11秒；恢复HTTP8秒，日志再次明确32项和owned backend stopped。后端日志232项、0失败/错误/跳过，BUILD SUCCESS；摘要上传、私密文件清理及停容器成功。后续只补录文档，具体head的Actions仍按该提交核对。

真实CI的32项HTTP补齐了MySQL9.7恢复后的应用验收；它不是浏览器全流程、正式业务备份恢复、生产迁移或真实模型质量验收。正式环境/数据库版本、API地址与发布批准仍需另行确认。`@SpyBean`弃用警告和ubuntu-latest升级通知保留为后续维护项。
