# 22 候选版本与真实CI

候选分支：`codex/release-candidate-20261020`。用户明确授权整理提交、推送独立分支和运行CI；不部署生产、不访问业务库/备份、不调用真实模型。

本文保留初始候选阶段证据。当前固定候选为`839de80`，CI已在2份摘要之外增加实际JAR/静态归档及校验文件（30天保留），具体下载与SHA256见[候选交付记录](25-candidate-delivery.md)；下文“只上传JSON”属于初始阶段，不代表现行工作流。

## 候选组成

开始时本地main为`2e5516c`，远端main为`24786f7`，本地已有37个尚未推送的后续提交。候选保留这段历史及此前已验收的累计工作，不改写main、不丢弃本地修改。本轮新增提交按范围整理：

| 提交 | 内容 |
|---|---|
| `6f835e9` | 后端启动/AI/作业开关、异步身份清理、禁用错误码、正式申请共享校验、迁移目标/幂等/索引/时间保留与回归 |
| `c32802b` | 页面风格与响应式布局、字典及列表竞态、错误重试、草稿提示和认证下载及回归 |
| `e4b4765` | 合成HTTP/迁移/24表备份恢复工具、CI门禁、候选构建摘要和交付文档 |

完整候选提交以远端分支及对应Actions run的`head_sha`为准，不将本文档所在提交自引用为已验证版本。未经确认不合并main或创建正式部署。

## 推送前检查

- 对108个初始候选文件及未推送历史中的602个文本对象检查私密路径和私钥/真实Key/Token模式，未发现匹配；没有读取backups或本地私密配置。模式检查不是完整凭据审计。
- 本地`application.local.yml`保持Git忽略；候选不含SQL备份、私密actor/config、构建输出或Python缓存。扫描仅报告路径和计数，不回显值。
- 本轮前端99项测试、类型检查/构建、只读lint通过；工具原16项加候选摘要4项，共20项通过。后端最近一次完整232项在上轮恢复库通过，本轮推送前未再次建立数据库，真实CI必须独立验证。

## 候选产物身份（初始e4b4765阶段）

CI构建成功后，由`medical-valley-server/scripts/release_manifest.py`生成两份无凭据摘要：

- `candidate-web-manifest.json`：完整提交SHA、每个dist文件的字节数/SHA256及整体摘要。
- `candidate-server-manifest.json`：完整提交SHA、JAR字节数/SHA256及整体摘要；生成前核对启动检查器注册存在且无本地私密配置。

通过官方[upload-artifact](https://github.com/actions/upload-artifact)保存两份摘要14天，缺文件时失败。只上传明确命名的JSON，不上传JAR、dist、SQL备份、会话/配置或Surefire原始XML。摘要用于将CI产物与源码对应，不等于已有正式部署包或部署配置已验收；前端正式API地址仍需按[发布清单](21-release-and-rollback.md)显式构建。

## 真实CI结果（2026-10-20）

远端push会触发Quality checks。前端运行npm ci/test/lint/build和摘要；后端使用两个MySQL9.7一次性容器，AI/mock/jobs关闭、test profile、四门禁开启，运行工具回归、身份检查、24表备份恢复、clean verify、Surefire防跳过和摘要，最后清理私密文件。CI结果按实际run记录，不将本地9.6或YAML检查称为9.7通过。

候选已通过SSH推送，`git ls-remote`核实远端为`e4b4765c2cf74789eb82c2367016c404987aaa71`。按用户选择，使用已有Chrome GitHub登录读取运行结果，没有导出浏览器凭据，也没有为gh新建授权。

[Quality checks #1](https://github.com/WRQ0632/medical-valley/actions/runs/39428147741)由上述提交的push触发，21:10（Asia/Shanghai）启动，总耗时2分27秒，状态Success。

| 实测项目 | 结果 |
|---|---|
| 前端任务 | 46秒；99项测试通过，0失败/跳过；lint、vue-tsc/Vite构建通过 |
| 后端任务 | 2分22秒；两个服务实际版本均9.7.2；24表跨实例备份恢复81项通过 |
| 工具回归 | 20项通过，含新增候选摘要4项 |
| 后端clean verify及Surefire门禁 | 232项，0失败、错误、跳过；打包通过 |
| 候选摘要与清理 | 两份摘要上传成功；私密演练文件清理和停止容器步骤成功 |

CI日志中的`manifestSHA256`：

- server：`54fda7588c0d44366c1dca224cfd6727da95921b9549759305fd63d632dde58f`
- web：`b79ff689584d44ee61e21e56b5d605845225f484902ef7542e1ad78906b2484f`

它们是摘要内容的整体哈希，不是GitHub下载ZIP的digest，也不是JAR单文件哈希；单文件哈希见相应JSON。GitHub本次保存的artifact为[server摘要](https://github.com/WRQ0632/medical-valley/actions/runs/39428147741/artifacts/12267340627)和[web摘要](https://github.com/WRQ0632/medical-valley/actions/runs/39428147741/artifacts/12266099124)，保留14天。源码和运行链接长期记录在此，artifact可能过期。

本次未发现CI失败。现有`ApplyTaskIntegrationTest`的`@SpyBean`产生3条弃用警告，另有两条ubuntu-latest迁移通知；均未阻断运行，后续升级依赖时处理。CI没有跑恢复后HTTP/浏览器流程或真实模型质量验收，也没有部署；正式数据库版本、正式API地址与发布批准仍待另行确认。本次结果补录仅改文档，不改变上述已验源码；后续提交的CI状态以该提交的Actions为准。

## 草稿PR与恢复HTTP后续

已创建[草稿PR #1](https://github.com/WRQ0632/medical-valley/pull/1)，不合并main、不部署。完整差异审查、复现修复与恢复后HTTP验收见[审查记录](23-draft-pr-review.md)。新增CI步骤在efd18a7的真实Actions #4通过32项恢复HTTP；包含两项前端修复的335159e已通过[真实push CI #8](https://github.com/WRQ0632/medical-valley/actions/runs/39445154383)，恢复HTTP再次32项通过；本地最终前端105项、工具28项及构建/lint通过。后续文档补录不改变运行代码。
