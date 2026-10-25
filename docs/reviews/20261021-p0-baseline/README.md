# P0 基线核查底稿（2026-10-21）

本目录是 P0 阶段（风险与基线核查）的三份产物及本共享说明。**只形成证据与处置建议，不含任何修复。**

## 核查基线

| 项 | 值 |
|---|---|
| 核查 SHA | `67d10a240a077bcd375a293582ade047c2f94fbe`（分支 `codex/local-development-after-pr3` HEAD） |
| 与 main 关系 | `main` = `origin/main` = `0efaeffffc1c15bf857d0b9fdee0e96a2c28328e`；`git diff HEAD main` 为空（内容一致，提交身份不同）；`git rev-list --left-right --count main...origin/main` = `0 0` |
| 工作区状态 | 仅 `HANDOFF.md` 未提交（交接记录，按既定规则注明后继续）；无源码未提交修改，结论可归属于上述 SHA |
| 工具链 | Java 21.0.10；Node v24.13.1；**本机无 Docker**（`docker: command not found`） |
| 远端 | `git fetch origin` 已执行，main 指向与交接记录一致 |

## 本轮写入范围

`medical-valley-server/target/`（构建与 JaCoCo 产物）、本目录四份底稿、`HANDOFF.md`、`/tmp/mv-cov-probe/`（覆盖率机制探针）。未改业务源码与受版本控制的构建配置；未连接任何数据库；未调用真实模型；未推送。

## 产物清单

| 文件 | 内容 |
|---|---|
| `01-auth-callchain-threatmodel.md` | 固定 SHA 下的认证调用链与威胁模型 |
| `02-coverage-baseline.md` | 后端 JaCoCo / 前端 node:test 覆盖率基线与映射可信性核查 |
| `03-disposition-matrix.md` | 处置矩阵（含阻塞范围、责任人、验收条件、状态） |

## 方法声明

- 认证调用链由只读静态追踪产出，全部行号绑定上述 SHA；主线程抽样复核了 `AuthService.login`、`PasswordHasher`、`AuthInterceptor` 三处关键引用，与追踪结论一致。
- 后端覆盖率为**无数据库子集**（排除 `MedicalValleyServerApplicationTests`，因其 `@SpringBootTest` 无门禁、需隔离库），不能代表完整套件。
- 前端覆盖率实验结论是机制性结论（什么可被统计、行号是否可信），不是项目覆盖率数字。

## 2026-10-22 复核与后续实施

底稿测试计数、禁用文案风险前提、覆盖率原始计数与复现环境约束已修正。后续用户单独授权实现认证计算保护，业务源码的未提交变化不属于历史67d10a2核查快照；当前工作结果与测试记录以根HANDOFF为准。

本地实施验收见[认证计算保护验收](04-auth-computation-validation.md)及[证据摘要](auth-computation-evidence.json)。临时MySQL和基线副本已关闭销毁，保留日志；未推送或部署。

后续D-15本地修复见[报修死锁验收](05-repair-deadlock-validation.md)及[证据摘要](repair-deadlock-evidence.json)。

已授权拆分提交与推送，PR及真实MySQL9.7证据见[交付与CI记录](06-pr-ci.md)；先前“未推送”描述保留为各阶段历史现场。

2026-10-22 后续方案见[认证失败窗口与密码策略（待确认）](07-auth-window-password-proposal.md)。该页绑定 PR #5 合并后的 cecb3c4，不属于上述历史基线；仅设计，无业务实现或新测试。

07后已单独批准本地实现，实际结果见[认证窗口与密码验收](08-auth-window-password-validation.md)。历史底稿身份不变，本轮无推送/部署。

认证窗口与新密码策略已提交功能head并创建PR #6，真实MySQL9.7证据见[09交付记录](09-auth-window-password-pr-ci.md)；最终head的检查不可用历史run替代。

PR #6合并及本地同步后的下一轮设计见[10须改密生命周期与管理端自助改密（待确认）](10-password-change-lifecycle-proposal.md)。核查源码与main e179dad一致；六份整理文档已单独提交971d4d0。本页方案未实施，不改变历史基线身份。

10方案随后获批准实施；须改密与管理端自助改密的当前结果见[11本地验收](11-password-lifecycle-validation.md)。历史待确认文字不作为当前状态。

2026-10-23按新授权提交/推送须改密增量，PR及真实9.7结果见[12交付记录](12-password-lifecycle-pr-ci.md)，前轮本地9.6结果不重标。
