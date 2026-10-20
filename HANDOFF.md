# 当前任务交接
- 任务标识 / 更新时间 / 记录者：candidate-real-ci / 2026-10-20 / Codex
- 状态：已完成
- 工作目录 / 分支 / 基准提交：`/Users/wangruiqing/Project/Project_Java/medical-valley` / `codex/release-candidate-20261020` / 原main `2e5516c`

## 目标与完成标准
整理累计已验变更成候选版本，推送独立分支，运行真实GitHub Actions；修复发现的问题、补回归、更新文档。用户授权提交和推送；不部署生产，禁止业务库/备份/真实模型。

## 已完成与当前变更
保留全部已有改动与原main领先远端的37项提交，新增后端`6f835e9`、前端`c32802b`、发布工具/CI/文档`e4b4765`三个范围提交。SSH推送成功，ls-remote核实远端完整SHA为`e4b4765c2cf74789eb82c2367016c404987aaa71`；main未改写。新增构建摘要工具和4项回归，CI只保存两份JSON 14天，不上传私密演练文件。此后补录文档更新README、docs索引、docs01/07/08/16/21/22与本交接，不改变运行代码。

## 验证证据
- 本地前端99项、vue-tsc/Vite构建、lint通过；Python工具20项通过；YAML及11条run的bash -n通过；diff检查通过。日志`/private/tmp/mv-candidate-20261020.vPeZ3S`。
- 初始108文件及未推送历史602文本对象扫描未发现私密路径/疑似live凭据模式；未读取backups或ignored本地配置。模式扫描不是完整凭据审计。
- 使用用户选定的已有Chrome GitHub登录核对真实[Quality checks #1](https://github.com/WRQ0632/medical-valley/actions/runs/39428147741)：e4b4765，push触发，2026-10-20 21:10 Asia/Shanghai，总计2分27秒，Success。
- 前端46秒，99项通过、0失败/跳过，lint/build通过；后端2分22秒，工具20项、两个MySQL9.7.2的24表备份恢复81项、clean verify 232项（0失败/错误/跳过）及防跳过门禁通过；摘要上传、私密文件清理、停止容器均成功。
- server manifestSHA256 `54fda7588c0d44366c1dca224cfd6727da95921b9549759305fd63d632dde58f`；web `b79ff689584d44ee61e21e56b5d605845225f484902ef7542e1ad78906b2484f`。artifact/完整边界见docs22。

## 未完成与下一步
本轮功能及候选CI目标无待办。文档补录提交后push会再触发CI，后续接手按当前head查看Actions，勿将历史run归到其他SHA。后续若计划发布，先明确正式环境/版本/负责人及API地址并审核候选；本轮没有合并main或部署授权。

## 决策与待核实假设
gh未登录不阻止SSH推送；按用户选择使用已有浏览器读取CI，无凭据导出/新授权。现有@SpyBean弃用警告3条及ubuntu-latest升级通知不影响本次成功，不顺带升级依赖。CI未自动跑恢复后HTTP/浏览器或真实模型质量测试；上轮本机9.6 API27仅为历史证据，不称为9.7浏览器验收。

## 运行资源与清理
本轮未启动本机应用/数据库，未访问业务库或真实模型。CI清理和停容器成功；上轮本机临时实例/私密文件已销毁。只保留安全摘要/测试日志，临时目录可能被系统清理。Chrome候选CI页用于只读核验，未更改网站配置。
