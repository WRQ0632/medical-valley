# 认证失败窗口与新密码策略：PR交付与真实CI

2026-10-22，用户明确授权提交、推送、创建指向main的PR并核对真实MySQL9.7 CI；不合并、不部署，业务库/业务备份及真实模型API禁令持续有效。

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
