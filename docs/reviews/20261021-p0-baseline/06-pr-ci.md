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


## PR #5合并main（2026-10-22，后续明确授权）

合并前重新核对main仍0efaeff，PR head仍66b2ebc，四检查成功且无冲突。GitHub已显示Merged / successfully merged and closed。
合并提交`cecb3c41476d2a853a0a79b3b45dec63e2f49c02`，父提交分别0efaeff与66b2ebc；fetch后核对合并内容与候选HEAD一致。
合并后的push CI另行核对，不能用上文PR检查替代。暂不部署，继续禁止业务库/备份与真实模型调用；本节为合并后的本地交接更新。


合并提交的新push CI：[39743613564](https://github.com/WRQ0632/medical-valley/actions/runs/39743613564)，页面确认main / cecb3c4 / Status Success。
前端job119706573360成功（1m0s）；隔离MySQL9.7后端job119706572816成功（2m7s），后端回归、恢复后HTTP（11s）、交付物及工作流清理完成。
这是合并后新运行的结果，不是此前四项PR检查；本节不把此前功能head的265项日志冒充这次原始汇总。未出现新CI失败或源码变更。
当前工作树仍在开发分支，未自动同步/切换本地main；仅本文件与HANDOFF为合并后本地更新，暂未提交。未部署，未访问业务库/备份或真实模型。

后续本地收尾（2026-10-22）：fetch后确认本地main无独有提交、仅落后4笔，安全快进到cecb3c4；从该提交建立codex/post-pr5-local-development，原开发/候选分支均保留。本文件原有合并记录完整保留；入口README、文档索引、docs/28与docs/30已同步最新状态。均为本地文档修改，未提交或推送。
