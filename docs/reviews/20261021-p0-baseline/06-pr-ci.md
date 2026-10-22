# 认证与报修修复 PR 交付（2026-10-22）

- PR：[PR #5](https://github.com/WRQ0632/medical-valley/pull/5)，目标main，保持Open，不合并、不部署。
- 基线：main `0efaeffffc1c15bf857d0b9fdee0e96a2c28328e`；新分支`codex/auth-repair-hardening`。
- 独立认证提交：`3eb8fb0ea04516e79bd2412ee1c022c2d5794290`；独立报修提交：`ce2411e46511dde1a6e7157693ce9c67ce7b4ce5`。
- 功能head真实push：[39721803091](https://github.com/WRQ0632/medical-valley/actions/runs/39721803091)；PR：[39721912539](https://github.com/WRQ0632/medical-valley/actions/runs/39721912539)。两轮前后端四项全部成功，PR现场All checks have passed / 4 successful checks，无冲突。

## 验证范围

工作流继续使用双MySQL9.7独立临时容器与合成种子，test profile，四数据库门禁开启；AI与状态作业关闭。包含完整回归、防跳过门禁、跨实例恢复、恢复后HTTP、制品生成上传与临时私密文件/容器清理，无部署步骤。
本地最终265项与打包通过的证据见05；没有改动CI YAML、依赖或前端实现。拆分提交未改变已验证源码，auth及repair源码指纹均与本地验收摘要一致。

文档提交会产生新head，其最终运行必须另核对并记录在PR正文，不能将上述功能head运行冒充新head验证，也不制造自引用SHA记录循环。

## 已核实结果（功能head ce2411e）

push后端job119636734275实际日志：Tests run:265、Failures:0、Errors:0、Skipped:0，BUILD SUCCESS，防跳过汇总同样265/0/0/0；PR后端job119637081151亦成功。双实例恢复、恢复后HTTP验收（push日志32项通过）、制品生成上传、私密演练文件及容器清理步骤成功。
没有CI失败或新增源码修复；不把本地9.6结果当9.7证明，也不将mock/隔离测试等同真实模型质量或部署验收。
最终文档提交产生的新head运行链接与结论在PR正文保存，当前记录只绑定上述明确的功能head。
