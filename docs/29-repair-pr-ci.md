# 报修处理记录与时效：PR及真实CI

2026-10-21按用户授权将开发分支推送到GitHub，创建[PR #2：报修处理记录与真实时效统计](https://github.com/WRQ0632/medical-valley/pull/2)，状态Ready for review。base为`codex/release-candidate-20261020`，head为`codex/repair-history-timing`，不指向main。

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

## 合并与发布边界

PR创建/CI通过不构成合并或部署授权。本轮暂不合并候选分支或main、不部署，不执行业务库迁移。后续部署前仍须核对`migration_repair_history.sql`所需结构、目标环境、备份与回滚；历史未知时间不回填。目标环境浏览器与真实模型质量不在本轮验收范围。文档补录提交推送后，仍须核对该最终head自身的四项检查，不能沿用旧head的绿色状态。
