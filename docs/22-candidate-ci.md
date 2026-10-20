# 22 候选版本与真实CI

候选分支：`codex/release-candidate-20261020`。用户明确授权整理提交、推送独立分支和运行CI；不部署生产、不访问业务库/备份、不调用真实模型。

## 候选组成

开始时本地main为`2e5516c`，远端main为`24786f7`，本地已有37个尚未推送的后续提交。候选保留这段历史及此前已验收的累计工作，不改写main、不丢弃本地修改。本轮新增提交按范围整理：

| 提交 | 内容 |
|---|---|
| `6f835e9` | 后端启动/AI/作业开关、异步身份清理、禁用错误码、正式申请共享校验、迁移目标/幂等/索引/时间保留与回归 |
| `c32802b` | 页面风格与响应式布局、字典及列表竞态、错误重试、草稿提示和认证下载及回归 |
| 后续发布工具/文档提交 | 合成HTTP/迁移/24表备份恢复工具、CI门禁、候选构建摘要和交付文档 |

完整候选提交以远端分支及对应Actions run的`head_sha`为准，不将本文档所在提交自引用为已验证版本。未经确认不合并main或创建正式部署。

## 推送前检查

- 对108个初始候选文件及未推送历史中的602个文本对象检查私密路径和私钥/真实Key/Token模式，未发现匹配；没有读取backups或本地私密配置。模式检查不是完整凭据审计。
- 本地`application.local.yml`保持Git忽略；候选不含SQL备份、私密actor/config、构建输出或Python缓存。扫描仅报告路径和计数，不回显值。
- 本轮前端99项测试、类型检查/构建、只读lint通过；工具原16项加候选摘要4项，共20项通过。后端最近一次完整232项在上轮恢复库通过，本轮推送前未再次建立数据库，真实CI必须独立验证。

## 候选产物身份

CI构建成功后，由`medical-valley-server/scripts/release_manifest.py`生成两份无凭据摘要：

- `candidate-web-manifest.json`：完整提交SHA、每个dist文件的字节数/SHA256及整体摘要。
- `candidate-server-manifest.json`：完整提交SHA、JAR字节数/SHA256及整体摘要；生成前核对启动检查器注册存在且无本地私密配置。

通过官方[upload-artifact](https://github.com/actions/upload-artifact)保存两份摘要14天，缺文件时失败。只上传明确命名的JSON，不上传JAR、dist、SQL备份、会话/配置或Surefire原始XML。摘要用于将CI产物与源码对应，不等于已有正式部署包或部署配置已验收；前端正式API地址仍需按[发布清单](21-release-and-rollback.md)显式构建。

## 真实CI待核对项

远端push会触发Quality checks。前端运行npm ci/test/lint/build和摘要；后端使用两个MySQL9.7一次性容器，AI/mock/jobs关闭、test profile、四门禁开启，运行工具回归、身份检查、24表备份恢复、clean verify、Surefire防跳过和摘要，最后清理私密文件。CI结果按实际run记录，不将本地9.6或YAML检查称为9.7通过。

开始时SSH读取远端成功，gh未登录，公开仓库API返回404，内置浏览器也未登录。用户已收到gh登录请求；Git推送和CI状态读取是两个独立能力，不能凭SSH可用推断能读私有Actions状态。当前尚无可引用的本轮真实CI结果，取得结果后更新本节。
