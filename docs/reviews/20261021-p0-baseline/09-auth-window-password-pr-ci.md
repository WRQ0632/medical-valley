# 认证失败窗口与新密码策略：PR交付与真实CI

> 当前状态：PR #6已在后续明确授权下合并，见本页末尾“后续明确授权合并main”。此前Open/不合并描述为创建阶段现场，不是当前状态；不部署及业务库/真实模型禁令持续。

2026-10-22，创建阶段用户授权提交、推送、创建指向main的PR并核对真实MySQL9.7 CI；当时不合并、不部署。

## 分支与提交身份

- PR：[认证安全：失败窗口与统一新密码策略 #6](https://github.com/WRQ0632/medical-valley/pull/6)，Open / Ready for review，base `main`，head分支`codex/post-pr5-local-development`；未合并。
- 基线：`cecb3c41476d2a853a0a79b3b45dec63e2f49c02`。本轮fetch核对origin/main仍为此提交，提交前`origin/main...HEAD`为0/0。
- 功能提交：`bed3c3f4ff62eb1cd59fcf885fdf444e8e43313d`，`feat(auth): add bounded failure windows and unified new password policy`。包含代码、回归与配套文档，以及此前保留的合并后整理文档。提交前工作区56个相关文件均核对，未包含私密配置或业务样本。
- 本记录及交接随后作为单独文档提交推送；不在文件中硬编码自身提交SHA。最终head身份以`git rev-parse HEAD`、远端分支及PR提交列表核对；文档提交触发的新CI仍须重新核对，不能直接沿用下面功能head的run。

## 功能head的真实Actions证据

下表四项均已实际读取GitHub页面，PR显示`All checks have passed / 4 successful checks`；不是本地报告，也不是PR #5的历史CI。

| 事件 | 工作流run | 前端 | 后端MySQL9.7 |
|---|---|---|---|
| push | [39751533211](https://github.com/WRQ0632/medical-valley/actions/runs/39751533211) | [119733031628](https://github.com/WRQ0632/medical-valley/actions/runs/39751533211/job/119733031628)：Success，41秒 | [119733031911](https://github.com/WRQ0632/medical-valley/actions/runs/39751533211/job/119733031911)：Success，2分5秒 |
| pull_request | [39751832609](https://github.com/WRQ0632/medical-valley/actions/runs/39751832609) | [119734042151](https://github.com/WRQ0632/medical-valley/actions/runs/39751832609/job/119734042151)：Success | [119734042327](https://github.com/WRQ0632/medical-valley/actions/runs/39751832609/job/119734042327)：Success |

push后端已展开实际日志，Maven汇总与数据库门禁脚本输出均为：**tests=288、failures=0、errors=0、skipped=0，BUILD SUCCESS**。对应步骤：工具回归通过；验证独立服务/初始化1秒；跨实例备份恢复15秒；后端完整回归35秒；恢复后独立后端HTTP验收7秒；候选交付物生成/上传、私密演练文件清理和容器停止均完成。PR事件四项检查也已完成；未重复展开其计数日志，不将push日志数字伪称为独立抄取的PR计数。

工作流使用两套`mysql:9.7`临时容器，仅合成review schema；四组DB门禁全部true，test profile，AI、AI mock、两种状态作业开关均false。没有增加部署步骤或放宽门禁。没有发现需修复的CI失败；未为CI通过而调整阈值/跳过测试。

本轮交付前只重新运行核心无库22项，0失败/错误/跳过；本地9.6及前端121项/build/lint的前一阶段证据见[08本地验收](08-auth-window-password-validation.md)，不将其当本轮重新执行。gh未登录、CI连接器未连接，PR创建与CI读取使用Chrome已有GitHub登录；git推送使用既有SSH授权，未导出登录凭据。

## 范围与结论

实现内容及残余边界见[05安全说明](../../05-security-and-permissions.md)、[07已批准方案](07-auth-window-password-proposal.md)与[08本地验收](08-auth-window-password-validation.md)。已有账号锁、管理员互斥锁、旧密码原文校验/升级和会话撤销SQL未改。默认密码须改密、代理来源证据、全部collation等价、NAT/分布式、多实例/重启和旧输入上限继续待G3处置，不由开发代用户接受风险。

功能head具备真实9.7 CI证据，可进入后续评审；这不构成合并或部署授权。最终文档head的push/PR四检查必须在交付时再次全部通过，当前结果以[PR检查页](https://github.com/WRQ0632/medical-valley/pull/6/checks)对应提交为准。暂不合并main、不部署；无新增本地应用/数据库/模型进程，原临时9.6实例已销毁。

## 2026-10-22 后续明确授权合并main

用户另行授权合并PR #6并核对合并后真实MySQL9.7 CI，暂不部署。合并前再次核对PR最终head仍为`8785aec2ac01adcc34e834feffa523b111d36f4f`、四检查通过，无冲突。

- GitHub已确认PR Merged/closed；合并提交`e179dad51085d001c40a1cc247f1de8b4a4fd4f9`。
- 父提交：原main `cecb3c41476d2a853a0a79b3b45dec63e2f49c02`、PR head `8785aec2ac01adcc34e834feffa523b111d36f4f`。fetch后本地核对父链，`git diff 8785aec..origin/main`为空，合并树无额外源码差异。
- 新main的push工作流：[39773948360](https://github.com/WRQ0632/medical-valley/actions/runs/39773948360)，整体Success；不是此前四检查的run。
- 当前本地HEAD仍为8785aec，本地main仍为cecb3c4；origin/main已fetch至e179dad。本轮不重置/切分支、不删除开发分支；合并后入口文档及交接更新留在本地未提交，未自动推送额外文档提交到main。
- 没有部署、本地数据库启动、迁移或真实模型调用；业务库与备份继续禁止访问。

### 合并后新main验收结果

| 对象 | 真实结果 |
|---|---|
| main push run39773948360 / e179dad | 整体Success，只有合并后两项push任务，不是PR四项 |
| [Frontend checks / 119808082316](https://github.com/WRQ0632/medical-valley/actions/runs/39773948360/job/119808082316) | Success，39秒 |
| [Backend checks (isolated MySQL 9.7) / 119808082147](https://github.com/WRQ0632/medical-valley/actions/runs/39773948360/job/119808082147) | Success，2分20秒；实际容器日志可见MySQL9.7.4 |

后端步骤实际读取：隔离服务/临时schema核实1秒，跨实例备份恢复21秒，完整回归及门禁52秒，恢复后HTTP11秒，制品冻结/上传、私密演练文件清理与容器停止完成。未出现需修复的CI失败，未修改测试门禁。该run的测试数字未另行从日志提取，不将功能head的288项重标为本轮逐项抄取的数字；通过结论依据新main对应工作流真实结果。

本轮只在本地更新六份Markdown（HANDOFF、根README、docs/README、docs/28、docs/30及本页），检查内容、相对路径和diff通过；无需重跑本地构建。未提交或推送这些合并后记录，不额外写main，也未变更本地main引用。保持业务库/业务备份/真实模型禁令，未部署。

### 后续本地同步与新开发分支（2026-10-22）

用户另行授权先保留六份文档，再核对并同步本地main到e179dad、建立新开发分支，暂不部署。开始只有六份Markdown修改，无暂存/未跟踪文件；原件、SHA256清单和完整补丁已保存在`/private/tmp/mv-post-pr6-preserve-ejzk9ypx`。

fetch后main...origin/main为`0 3`，main为e179dad祖先且未被其他worktree占用；当前HEAD8785aec与目标e179dad的树一致。使用预期旧SHA校验的update-ref将本地main安全快进，从e179dad创建`codex/post-pr6-local-development`，未reset/stash/覆盖文档、删除历史或旧分支。

切换后HEAD=main=origin/main=`e179dad51085d001c40a1cc247f1de8b4a4fd4f9`，main...origin/main为`0 0`；更新同步说明前五份文档逐字节校验与备份一致，HANDOFF仅先更新任务头后重写本轮快照。随后只在原六份文档内更新分支/同步说明与交接，未新增业务代码改动。上述“本地main尚未同步”保留为合并阶段历史，当前状态以本小节为准。

本轮只检查Git身份、相对链接及diff；纯文档不重跑构建。合并后9.7 CI仍是run39773948360的既有真实证据，不冒称本轮重跑。文档未提交/推送，无部署、数据库或模型调用。
