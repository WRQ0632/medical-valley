# 报修处理记录与时效：PR及真实CI

2026-10-21按用户授权将开发分支推送到GitHub，创建[PR #2：报修处理记录与真实时效统计](https://github.com/WRQ0632/medical-valley/pull/2)，创建时状态Ready for review；本轮已按用户新授权合并到候选分支。base为`codex/release-candidate-20261020`，head为`codex/repair-history-timing`，不指向main。

## 版本身份与范围

- 功能源码提交：`f99cbaaae40abaf5f9f66f46fc4fa317084e8327`；包含双端轨迹/实际时间/有效样本时效、409后统计刷新修复、数据库迁移、25表演练及回归。
- 保留候选提交：`3c525365f3d9f94b24544a0b2a472896ba3dfe3c`；推送前后用`git ls-remote`核实远端候选未变。保留既有PR #1，不修改其base或合并状态。
- 本地真实前后端联调、16项HTTP检查与修复详情见[报修工作流](15-repair-workflow.md)。本地MySQL9.6证据不替代Actions的MySQL9.7证据，纯文档补录也不冒充功能提交。

## 当前源码的真实Actions

| 事件 | 运行 | 源码身份 | 结果 |
|---|---|---|---|
| push | [Quality checks](https://github.com/WRQ0632/medical-valley/actions/runs/39549731783) | f99cbaa | 前后端成功（后端2分34秒）；241项、0跳过 |
| pull_request | [Quality checks](https://github.com/WRQ0632/medical-valley/actions/runs/39549847513) | PR #2的f99cbaa对应检查（PR临时合并测试上下文） | 前后端成功；PR汇总4/4成功、无冲突 |

使用用户已有Chrome GitHub登录读取结果，未导出浏览器凭据、未新建gh授权。CI按仓库workflow使用两个一次性MySQL9.7容器、合成种子、test profile、AI/mock/jobs关闭与四个数据库门禁；不连接本机3306业务库、不读取业务备份或调用真实模型。实际数字以成功运行的日志为准，不能只根据YAML推定通过。

push日志已核实：MySQL9.7.2→9.7.2两个独立实例的25表合成恢复84项通过；后端241项通过且失败/错误/跳过均为0；PR前端119项、失败/跳过0，构建与lint成功。恢复后HTTP、制品摘要/冻结/上传、私密临时文件清理步骤均成功。PR页面显示4项检查全绿、无base冲突；未发现本轮CI失败，因此没有为了凑回归而新增无关测试。

## 2026-10-21：合并到候选分支

用户明确授权合并PR #2，仅更新候选、不合并main、不部署。合并提交为`3addd12247861334bc35570e09f10834ce7c7767`，两个父提交分别为原候选`3c525365f3d9f94b24544a0b2a472896ba3dfe3c`与开发head `b428accc5da1995a66de24060e2afaa027138b7e`；原候选仍可按完整提交号定位，开发分支保留。合并前最终开发head的[push CI](https://github.com/WRQ0632/medical-valley/actions/runs/39550293176)与[PR CI](https://github.com/WRQ0632/medical-valley/actions/runs/39550297202)四项检查通过，无冲突。

合并提交的[push CI](https://github.com/WRQ0632/medical-valley/actions/runs/39551364569)已实测Success：前端43秒、后端隔离MySQL9.7检查2分6秒。PR #1同步触发的[检查](https://github.com/WRQ0632/medical-valley/actions/runs/39551371943)亦为Success：前端1分2秒、后端2分19秒；合并head共四项全绿。合并提交及后续文档提交必须核对各自真实CI；不能用开发分支旧检查替代候选新head的检查。当时PR #1尚未合并，候选更新触发其检查；随后已按新授权合并main，见下节。

## 随PR #1进入main（2026-10-21）

最终候选head `62dbfaab7381f0cc01ebfb3f12f6271ddcf6253a`的[push](https://github.com/WRQ0632/medical-valley/actions/runs/39551673924)与[PR检查](https://github.com/WRQ0632/medical-valley/actions/runs/39551678633)四项通过。用户随后另行明确授权合并PR #1，main合并提交`8705dca70b9ff1e6b231381031561867b01670b9`及[push CI](https://github.com/WRQ0632/medical-valley/actions/runs/39559565874)前后端均Success。未部署，未执行迁移，不把候选或历史制品自动当作正式发布件。

## 合并与发布边界

PR创建/CI通过不构成合并或部署授权。PR #2先合并候选，PR #1后经独立授权合并main；目前不部署、不执行业务库迁移。后续部署前仍须核对`migration_repair_history.sql`所需结构、目标环境、备份与回滚；历史未知时间不回填。目标环境浏览器与真实模型质量不在本轮验收范围。文档补录提交推送后，仍须核对该最终head自身的四项检查，不能沿用旧head的绿色状态。
