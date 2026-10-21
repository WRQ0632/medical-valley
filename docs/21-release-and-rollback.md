# 21 发布、回滚与备份恢复清单

本清单适用于当前24表版本，2026-10-20已用两个全新MySQL9.6.0实例和合成数据演练。这里准备发布步骤，不代表已批准部署、已执行生产迁移或已确认正式数据库版本。本工作区禁止连接127.0.0.1:3306的medical_valley、读取backups或调用真实模型，编写流程不解除这些限制。

合并身份与人工决定统一见[审批单](27-merge-approval.md)，目标环境填报见[静态核对表](28-target-environment-checklist.md)。本页保留既有演练步骤与历史证据，目标状态不从历史结果推定。

## 发布前必须确认

| 项目 | 通过标准 / 当前情况 |
|---|---|
| 发布身份 | 记录审核后的提交SHA、版本号和发布负责人。当前合并审批对象8e10f6a及其4项检查见[审批单](27-merge-approval.md)，各历史归档仍保留原SHA/run；正式发布SHA、版本号和负责人待确认。 |
| 数据库 | 记录目标主机/端口/schema、实际MySQL版本、备份责任人与恢复目标。本机验证9.6.0，后续Actions隔离验证9.7.2通过；正式目标版本仍未知。 |
| 迁移差异 | 逐项核对目标列/索引/约束和迁移依赖；文件存在不等于已执行。无版本表，不能机械重放所有历史脚本。见[SQL清单](../medical-valley-server/sql/README.md)。 |
| 一致性窗口 | 约定停止写入的时间T0、可接受数据损失和恢复时限；记录写入口、定时/启动作业及其他写入进程是否已停止。逻辑快照期间不得并行DDL。 |
| 发布与回滚件 | 保存当前/候选JAR、前端静态目录、非敏感配置版本及各自SHA256；私密配置单独受控保存，不能打包、上传CI报告或写入Git。 |
| 恢复证据 | 当前schema的独立恢复演练成功；表结构、每表行数与内容摘要、文件原件和关联验证通过，不能只核对18表历史记录或几张表行数。 |
| 配置 | 显式数据源三项、Java21、prod profile、前端API根地址和CORS/SSE代理。AI关闭；作业两个开关独立确认，首次验证时均关闭。 |
| 认证安全 | 无演示密码投入正式使用；核实管理员角色、企业核验归属及会话策略。恢复时额外处理T0后的改密/停用/核验撤销，见下文。 |

上述目标版本、不可变发布身份或可恢复备份尚未具备时，只能完成准备和隔离验收，不能宣称正式可上线。

## 构建与候选件核对

1. 从已审核完整提交的受控干净checkout构建；构建前后核对HEAD、已跟踪变更和非忽略的未跟踪文件。已忽略输出不代表可复用旧产物，应重新生成；冻结守卫不能单独证明旧JAR/dist的构建来源，见[独立复核](26-independent-pr-review.md)。在该源码版本执行前端`npm ci`、`npm test`、`npm run lint`。明确设置构建API地址；同源`/api`代理时可显式设空，代码自行追加`/api`，不要重复加路径，也不要将密钥写入VITE变量。

   ```sh
   cd medical-valley-web
   VITE_API_BASE_URL="${RELEASE_API_BASE?请先配置API根地址，同源代理可显式为空}" npm run build
   ```

   未配置时当前默认localhost:8080，开发构建结果不能直接视作正式静态包。部署保留SPA回退；SSE关闭代理缓冲并设置足够读取超时。

2. 后端在已核实的独立测试库设置`test` profile、AI/mock/jobs关闭、四类数据库门禁true，执行`./mvnw clean verify`，再执行`python3 scripts/check_test_results.py target/surefire-reports`。后者要求7类数据库回归均存在且无任何跳过/失败，不固定总用例数。完整命令及数据库授权边界见[配置文档](07-deployment-and-configuration.md)。
3. 校验JAR包含启动检查器注册和环境配置，不包含`application.local.yml`、`.env`、数据文件或私密配置。记录JAR与静态包摘要及其源码提交，保留旧件；本地配置文件应留在resources和发布归档之外。

本轮后端verify和打包在恢复后的隔离库通过；本轮没有修改前端实现，没有重复运行前端构建，上轮99项与构建/lint为历史已验结果。

## 备份与恢复操作约定

下面是维护人员在另行确认和授权的目标环境执行的步骤，本轮只在合成库实施。不要从当前工作区读取业务备份来复演。

备份前停止外部写入、关闭状态作业/启动收敛、暂停DDL，记录T0、schema清单、MySQL和客户端版本、应用版本与迁移计划。`--single-transaction`面向InnoDB的一致性快照，不能替代对并发DDL或非事务表的处理。当前24表均为InnoDB。

使用匹配目标版本的mysqldump，只备份明确选定的schema，不使用`--all-databases`/`--databases`，避免导入时切回源schema。工作目录和文件权限必须限制，禁止将SQL备份当普通CI artifact上传：

```sh
(
umask 077
set -o noclobber
mysqldump --no-defaults --no-login-paths \
  --host="${TARGET_DB_HOST:?请先核实目标主机}" \
  --port="${TARGET_DB_PORT:?请先核实目标端口}" \
  --user="${TARGET_DB_USER:?请先配置账号}" --password \
  --single-transaction --quick --routines --triggers --hex-blob \
  --set-gtid-purged=OFF --no-tablespaces --skip-add-locks \
  --default-character-set=utf8mb4 "${TARGET_DB_NAME:?请先核实目标schema}" \
  > "${NEW_BACKUP_FILE:?请指定新的受控备份文件，禁止覆盖现有备份}"
)
```

使用新文件名并先确认它不存在，检查备份进程退出成功后才记录SHA256；失败文件不能用于恢复。密码交互输入或由受控配置提供，不放命令参数、日志或文档。备份应具有600权限、目录700。本命令不包含账号授权/系统库；生产账号和权限由独立配置管理恢复。当前项目没有数据库存储过程/自定义触发器/事件，未来增加这些对象时需补定义者权限及对象恢复验证。

GTID启用且已有事务时，mysqldump默认AUTO可能在备份里加入全局GTID状态和关闭会话binlog的语句。本项目逻辑恢复演练使用`--set-gtid-purged=OFF`，不复制源实例GTID；复制拓扑恢复另行设计，不能把OFF当通用复制恢复方案。依据：[MySQL官方mysqldump说明](https://dev.mysql.com/doc/refman/9.7/en/mysqldump.html)。

恢复必须使用全新空schema或全新实例，不能对仍在服务的库直接导入，不执行bootstrap来“恢复”存量数据。先核实恢复目标身份和权限；新schema创建不要用IF NOT EXISTS掩盖重名。导入时明确指定恢复schema，不能让备份中的USE或CREATE DATABASE改变目标：

```sh
mysql --no-defaults --no-login-paths \
  --host="${RESTORE_DB_HOST:?请先核实恢复目标主机}" \
  --port="${RESTORE_DB_PORT:?请先核实恢复目标端口}" \
  --user="${RESTORE_DB_USER:?请配置恢复账号}" --password \
  --default-character-set=utf8mb4 --database="${RESTORE_DB_NAME:?必须是新建的空schema}" \
  < "${VERIFIED_BACKUP_FILE:?必须是已核实来源和SHA256的备份}"
```

验证包括24表结构、索引/外键/生成列、各表行数与全部列内容摘要；正式/草稿材料、知识原件逐字节摘要；企业归属、申请与任务关联、修订号、回复正文、核验审计、已读状态、会话历史、提交凭证及发号器高水位。摘要包含的是实际字段字节，不能仅用行数替代。确认新源应用能够读取和保存恢复后的草稿，旧revision应被拒绝。

## 发布执行与回滚选择

1. 冻结写入并记录T0；完成并验证备份。确认AI关闭、状态作业和启动收敛关闭。业务写入重新开放前，执行缺项迁移并保存执行结果，核对结构；任何一步失败先保持停写，不能忽略SQL错误继续启动。
2. 切换候选JAR和静态目录，启动指向已核实目标的应用；检查health、双端认证域/角色权限、归属隔离、材料下载、草稿冲突、审批/报修/反馈代表性路径。全部通过后按维护安排开放写入；是否启用状态作业需独立确认，不默认启用真实模型。
3. 只有已证明旧应用兼容迁移后结构且未产生不兼容数据时，才能只退应用/静态包。旧版本兼容性本轮未测，不能默认保证。项目没有已验证的down迁移，不通过DROP新增表/列来退版本；优先考虑修复后前进。
4. 如必须恢复数据库，重新冻结全部写入，记录故障点Tf并保存Tf前的新数据/故障证据。恢复T0将回退T0之后的申请、附件、修订、状态和安全变更；必须先决定是否补录、重放或接受丢失，不能静默丢弃。再恢复到新的目标并校验，保留故障库供受控分析，不能覆盖它来省步骤。
5. **恢复后强制重登**：备份可能重新带回备份后已撤销的Token。先在已确认的恢复目标清理`mv_session`（仅对恢复目标执行），确认旧管理/企业Token均401，再开放访问。核对T0后改密、停用与核验撤销等安全事件；这些行也会回退，单纯清会话不能恢复它们，应依据安全记录重放或由负责人重新核验，无法核实时暂不放流。
6. 以已验证兼容版本重新启动，完成同样冒烟后恢复流量；记录实际恢复范围、数据缺口、未启用功能和后续处理人。AI配置即使在备份中也保持全局禁用；向量缓存可重建，但本轮不能通过真实调用重建/验收。

## 可复演的合成验收工具

`scripts/accept_backup_restore.py`不是生产备份工具：不接受已有SQL备份，只在自己新建的review schema加载bootstrap与合成数据，备份到私有目录，恢复到另一实例的新schema，比较源/目标。表数按当前24表断言，每表至少一条合成行；只写安全哈希报告，不输出密码、会话或文件内容。

本机原生配置采用600权限的JSON，分别指定`transport=socket`、`socket`、`datadir`、`port`、`username=root`、显式`password`和`version_prefix`（本轮`9.6.`）；只允许临时目录、同级Socket和非3306端口。启动前核实新实例，工具连接后再次比对版本/端口/datadir/socket，并要求两实例UUID不同。配置值属于各次临时环境，不能复制旧路径作为当前授权。

```sh
python3 medical-valley-server/scripts/accept_backup_restore.py \
  --source-config "${REVIEW_SOURCE_CONFIG:?请配置600权限的临时源实例配置}" \
  --restore-config "${REVIEW_RESTORE_CONFIG:?请配置另一临时实例配置}" \
  --prefix medical_valley_review_backup_run \
  --output-dir "${REVIEW_PRIVATE_OUTPUT:?必须是仓库外700权限目录}"
```

成功后保留合成SQL和`restore-actors.json`（600）供恢复后HTTP验收；只在核实测试后端连接恢复schema后运行`accept_restored_api.py --base-url <本机URL> --restore-config <恢复配置> --schema <review_*_restored> --actors-file <生成文件> --output-dir <私有输出>`。该步骤会保存草稿并删除合成恢复库会话，以演练强制重登；不得用于生产。结束后正常停服务、销毁两个临时实例及SQL/Token/私密配置，只保留无凭据结果JSON。失败重跑也必须新prefix，不复用旧schema。

## CI核对与本轮证据

`.github/workflows/quality.yml`仍使用当前官方存在的[checkout v7](https://github.com/actions/checkout/blob/main/CHANGELOG.md)、[setup-node v7](https://github.com/actions/setup-node)、[setup-java v6](https://github.com/actions/setup-java)与[mysql:9.7](https://hub.docker.com/_/mysql/tags)。Java21与Node24配置保留。核实标签存在不代表其在本项目运行通过。

后端CI现在使用两个一次性服务容器：源映射主机127.0.0.1:13390，恢复容器只映射127.0.0.1:13391供受控后端HTTP验收。先核实容器ID/镜像、MySQL版本/datadir/port与不同UUID，再初始化独立ci schema；备份恢复用容器内与服务匹配的mysql/mysqldump，不依赖runner上未知版本的客户端。容器入口仅接受GitHub Actions提供的显式ID，不能用于本机现有库。密码只通过环境传给客户端，不进入命令参数。

CI当前运行41项Python工具回归（新增源码身份守卫回归及真实CI见[独立复核](26-independent-pr-review.md)）、两实例备份恢复、Maven verify和Surefire门禁，最后always删除私有dump、会话和配置，不上传这些文件或含环境属性的原始XML报告。候选e4b4765的真实Actions已在两个MySQL9.7.2容器通过：备份恢复81项、后端232项无跳过、前端99项及构建/lint均通过，且只保存两份候选摘要，见[运行证据](22-candidate-ci.md)。CI已补受控恢复后端和恢复HTTP脚本，efd18a7真实Actions通过32项（含清空旧会话后重新登录/退出），见[草稿PR审查记录](23-draft-pr-review.md)。恢复HTTP通过后才生成/上传server摘要。当前另在内容门禁后固定实际JAR和显式同源API静态归档，新增2份交付artifact（30天），保留原2份摘要（14天）；仅包含应用payload、清单和校验文件，不含SQL、会话、私密配置或日志。固定源码SHA、具体run/artifact和tar.gz校验值见[候选交付记录](25-candidate-delivery.md)。

| 本机原生演练实测（早于候选CI） | 结果 |
|---|---|
| MySQL9.6.0两个实例，13390→13391，GTID均ON | 不同UUID，源数据未变化 |
| 24表备份/跨实例恢复 | 81项通过，逐表结构/内容/行数及3类原件一致 |
| 恢复后实际后端API | 27项通过，含草稿保存、版本拒绝及旧会话撤销后401 |
| 完整后端`./mvnw -o verify` | 232通过，0失败/错误/跳过，打包通过；新Surefire门禁通过 |
| 工具`python3 -m unittest discover -s scripts/tests -v` | 16项通过，无数据库/模型连接 |
| CI跳过风险复现 | 定向数据库测试10项全跳过，Maven仍exit0；新门禁实际拒绝exit1 |

原生演练补齐了当前24表恢复证据，不覆盖实际业务备份、正式版本、跨MySQL版本升级降级、PITR/binlog追平、复制拓扑、并发DDL、存储过程/事件或正式RPO/RTO。后续MySQL9.7.2/Actions结果见候选记录；正式迁移及上线不在本轮授权范围。安全报告和资源清理状态见根目录HANDOFF。
