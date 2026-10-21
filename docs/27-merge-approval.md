# 27 最终合并审批单

状态：**PR #1已合并main；未批准发布、未部署**。2026-10-21用户明确授权“合并吧”，合并提交为`8705dca70b9ff1e6b231381031561867b01670b9`。下文早期审批、Draft/Ready和暂不合并记录均是历史快照，最新决定见文末；无其他独立人工评审人，不将agent或CI等同人工Approve。

本单以8e10f6a作为审查与审批基线；提交本轮审批资料将产生新的仅文档head，其CI须单独核实。该增量不改变运行代码，也不将旧检查结果或已有制品收据重标为新SHA。

## 初始审批基线快照（8e10f6a）

| 项目 | 已核实的值 / 证据 |
|---|---|
| PR | [#1：候选版本：双端业务、安全边界、界面统一与隔离恢复验收](https://github.com/WRQ0632/medical-valley/pull/1)，保持Draft。 |
| 仓库与候选分支 | `WRQ0632/medical-valley` / `codex/release-candidate-20261020`。 |
| 待审批源码 | `8e10f6aa2ddfa3002518212a8b7a2c7f264f2036`；本轮fetch后本地HEAD与远端候选一致。 |
| 比较基准 | `main@24786f7fea210413d97a3b8c38614d38180fce7b`；候选未落后base，领先52提交，累计412文件。 |
| GitHub检查 | 本轮直接读取PR页面：All checks have passed / 4 successful checks；8e10f6a提交标记4/4，No conflicts with base branch。 |
| 四项检查 | Quality checks / Frontend checks与Backend checks (isolated MySQL 9.7)，分别由push、pull_request触发，全部Success。不是只看push的两项。 |
| 审查结论 | [全新上下文独立agent复核](26-independent-pr-review.md)覆盖起点完整411文件差异及高风险路径；确认的1项P2在6bc2a57修复并经增量复核通过，未留下已证实的代码阻断项。8e10f6a相对6bc2a57仅补录HANDOFF与docs26。 |

412是当前累计文件数；411是独立审查起点的历史范围，不能把两者混成逐行人工审计。独立agent审查不代表独立人工批准。检查状态是本轮观察快照，合并当时必须重新核实。

## 验证证据与适用范围

| 证据 | 能支持的结论 / 限制 |
|---|---|
| 当前PR四项Success | 8e10f6a的push及PR合并测试检查均成功；PR测试提交与分支源码SHA不同，正式候选身份应取push源码及对应收据。 |
| [6bc2a57 push CI #22](https://github.com/WRQ0632/medical-valley/actions/runs/39454949043) | 修复提交的完整后端/Surefire门禁、隔离MySQL、跨实例恢复、HTTP32项、冻结上传及清理成功。不是8e10f6a的run。 |
| docs26本地回归 | 工具41项、前端112项、指定11类无数据库后端64项通过；属于上一轮实测，本轮纯文档未重复运行。 |
| [定向浏览器验收](24-merge-readiness.md) | 两项修复的8场景本地HTTP mock复验，不代表目标环境、真实模型或全部页面验收。 |
| [迁移与恢复记录](21-release-and-rollback.md) | 合成数据隔离验收已完成；不能证明业务库实际结构或业务备份可恢复。 |

本轮网页快照保存在仓库外`merge-approval-20261021/pr-checks.txt`，上一轮截图在`fresh-pr-review-20261021/final-pr-checks.png`。正式审批以当时GitHub状态为准，不依赖临时目录永久存在。

## 交付物身份登记

| 身份 | 固定记录 | 使用规则 |
|---|---|---|
| 本单合并对象 | 完整8e10f6a，见上表 | 本单不自动批准后来新增的提交或变更后的base。 |
| 最新修复交付证据 | 完整`6bc2a57d35aa685c94f3fe4b70f78f0e5b7f95a1`、push CI #22；[后端artifact](https://github.com/WRQ0632/medical-valley/actions/runs/39454949043/artifacts/12280096671)、[前端artifact](https://github.com/WRQ0632/medical-valley/actions/runs/39454949043/artifacts/12280730659)，内部tar.gz大小/SHA及payload摘要见[docs26](26-independent-pr-review.md#真实ci补录)。 | 收据仍是6bc2a57，不能因8e10f6a只改文档就改写为8e10f6a；本轮未重新下载解包这些原件。 |
| 更早固定交付件 | 完整`839de80d69337a20c4e5f2dc21e2e97d7311c7e2`、push CI #16，见[docs25](25-candidate-delivery.md)。 | 只保留历史身份，不能冒充包含最新交付守卫修复的源码。 |
| 正式发布件 | **待选定，未批准发布** | 若选择8e10f6a，应另核对该SHA的push run/artifact/receipt及逐文件摘要；若采用合并后SHA，应对该身份重新构建/验证。不能用PR合并测试SHA、相同文件名或外层ZIP摘要替代。 |

交付件保留30天，摘要14天；需在过期前由负责人转存受控位置并复核摘要，当前未安排转存。前端交付契约是显式空API根地址、同源`/api`代理；JAR/静态包不包含SQL迁移与私密配置。

## 决策门槛

**技术建议：已开放人工评审；合并仍待另行批准。** 目标环境待确认项阻止发布放行，不应被误写成已验证，也不自动阻止单独讨论源码合并。

| 决定 | 必须满足的条件 | 当前状态 |
|---|---|---|
| 转正式评审 | 用户已明确授权将PR转Ready for review；评审人仍需独立审阅。 | 2026-10-21已执行并核实Open / ready for review事件；不表示人工Approve。 |
| 合并main | 用户另行明确授权；当时base/head与本单一致或补审增量；四项检查仍成功、无冲突；负责人确认迁移与交付边界。仓库保护不能代替这次核对。 | 待批准；不执行。 |
| 发布 | 明确发布SHA/件、执行人与窗口；完成[目标环境表](28-target-environment-checklist.md)及[发布回滚清单](21-release-and-rollback.md)的放行条件。 | 未具备；不执行。 |
| 启用AI或状态作业 | 单独授权、对应验收及配置确认；真实模型质量未验收。 | 继续关闭。 |

若base/head、应用、SQL、依赖或交付脚本改变，重新核对增量和受影响验证；若只变审批文档，记录新文档身份和范围，不反复重标已有构建收据。合并成功不等于已选择或已部署发布件。

## 人工决定记录

| 字段 | 记录 |
|---|---|
| 人工评审安排 | 2026-10-21用户明确表示没有其他评审人；无独立人工批准，不将agent复核或作者自查当作独立Approve。 |
| 决定 | PR已转正式评审；2026-10-21用户明确要求暂不合并。作者是否已提交自查评论尚未核实，不记录为已审阅通过。 |
| 批准的完整head与base | 待审批时再次核对并填写。 |
| 当时四项检查 / 增量变化 | 待填写对应证据；本单快照不自动延续。 |
| 目标环境确认负责人 | 本次用户（项目维护者）负责；具体配置、迁移与恢复证据和时间仍待确认。 |
| 发布授权 | 无；不随合并决定自动授予。 |


## 审批资料提交与真实CI（2026-10-21）

经用户明确授权，本轮6份文档已在候选分支提交并推送为`ea9cd8fc6ff960aa86febbf7f17741b5343c85ee`；相对8e10f6a仅涉及HANDOFF、docs21/26/27/28/README，没有应用、SQL、依赖或CI脚本变化。8e10f6a仍是本单既有审查基线，ea9cd8f是提交审批资料的后续文档身份，不表示人工批准已发生。

对应[push CI #26](https://github.com/WRQ0632/medical-valley/actions/runs/39457889176)为Success，2分20秒；前端49秒、后端2分15秒。工具回归、完整后端/Surefire门禁、隔离跨实例恢复、恢复HTTP、冻结上传4份artifact及清理步骤成功。恢复HTTP日志明确`{"passed": 32}`、`owned backend stopped`；3条SpyBean弃用警告和2条runner迁移通知未阻断。该run的制品属于完整ea9cd8f，不能改写为既有8e10f6a/6bc2a57或后续文档SHA；未重新下载解包本run制品。

网页文本/截图证据在仓库外`approval-push-20261021/`。后续收尾仅补录本段及交接；其head的push/pull_request四项检查另以当前PR Checks为准，不将#26改记到收尾SHA。正式合并前仍核对当时完整head/base和新增文档范围；PR继续Draft，不合并main、不部署生产，环境确认表仍待填写。


## 转Ready for review与当前核对（2026-10-21）

用户明确授权后，先fetch核对本地及远端候选均为 **`3e4ccfa6e8f513952e44f0ec1e4a32cb12b8777b`**，main仍为`24786f7fea210413d97a3b8c38614d38180fce7b`。PR直接显示该head的push/pull_request前后端四项检查全部成功、无冲突。相对8e10f6a仅有6份文档变化，不改应用、SQL、依赖或CI脚本。

随后点击Ready for review，网页确认PR由Draft变为**Open**，时间线出现`marked this pull request as ready for review`。这是开放人工评审，不是人工Approve、合并或生产放行。前述Draft状态均为历史快照，以本节和GitHub当前状态为准；正式环境表仍未确认，不选择发布件、不改历史receipt。

转换证据保存在仓库外`ready-for-review-20261021/conversion.txt`与`conversion.png`。本轮提交仅同步PR当前状态、文档和交接；该文档head的真实CI在推送后另核对，不将3e4ccfa检查重标为新SHA。任何后续合并仍须用户明确授权，并重核当时完整head/base、CI及增量；不合并main、不部署生产，不连接业务库/读取业务备份、不调用真实模型。


## 负责人及合并意向补充（2026-10-21）

用户明确确认：没有其他评审人，目标环境由本人负责，暂不合并。相应停止等待独立人工评审人信息，不发送评审请求、不邀请新协作者，不将作者身份或CI通过记录为独立人工Approve。目标环境确认负责人已落实，docs28的技术项仍未验收；没有新增合并、部署、数据库访问或真实模型调用授权。此确认不证明作者已经完成阅读或已提交GitHub评论。


## 最终源码合并记录（2026-10-21）

用户在确认PR #1技术条件后明确授权“合并吧”。当时完整head为`62dbfaab7381f0cc01ebfb3f12f6271ddcf6253a`，base为`24786f7fea210413d97a3b8c38614d38180fce7b`，GitHub显示四项检查成功、无冲突。增量包含已审查并通过专项验收的PR #2报修处理记录/时效与文档，见[记录](29-repair-pr-ci.md)。

GitHub确认PR #1 Merged并关闭，merge commit为`8705dca70b9ff1e6b231381031561867b01670b9`，两个父提交分别为上述base/head；候选和开发分支保留。该main提交[push CI](https://github.com/WRQ0632/medical-valley/actions/runs/39559565874)已Success，前端1分1秒、后端隔离MySQL9.7检查2分24秒。已关闭PR不再要求生成pull_request检查。本次不重标历史artifact/receipt，不选择正式发布件。

授权范围仅源码合并；未部署、未执行迁移、未访问业务库/备份、未调用真实模型API。环境核对、恢复和发布仍待独立放行。此记录覆盖早期“待批准合并”的当前含义，保留其原始历史事实。
