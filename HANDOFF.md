# 当前任务交接

- 任务标识 / 更新时间 / 记录者：project-review-and-batch-commits / 2026-10-17 / Codex
- 状态：已复审并按主题形成两个本地提交；MySQL 9.7 仍只是计划验证目标，部署目标未确认、数据库回归未运行；未推送
- 工作目录 / 分支 / 基准提交：`/Users/wangruiqing/Project/Project_Java/medical-valley` / `main` / `c83b899`

## 目标与完成标准

复审并按主题整理企业归属迁移与 MySQL 基线配置，明确迁移脚本、MySQL 9.7 计划验证目标及其未验证边界；形成可审阅的本地提交，不连接本机业务库、不调用真实模型 API、不推送代码。

## 已完成

- 已核对 MySQL 官方版本模型：MySQL 9.7 为 LTS；官方 Docker Hub 有 `mysql:9.7` 镜像标签。
- `.github/workflows/quality.yml` 的后端服务和任务名已改为隔离 MySQL 9.7。
- `docker-compose.yml` 已使用 `mysql:9.7`，并将旧数据卷升级提示改为通用的备份与隔离演练要求。
- README、项目概述、部署配置、已知问题、业务验收、文档索引和 SQL 使用说明已将 9.7 统一描述为计划验证目标，并标注正式部署版本未确认、回归未运行；历史 MySQL 9.6 结果仍明确标注为历史验证。
- 按用户要求不再安排 MySQL 8.4 验证。
- 企业归属结构迁移与相应说明单独提交：`921e776 fix(db): add structure-only enterprise isolation migration`。
- MySQL 9.7 计划验证配置及状态文档单独提交：`chore(ci): target planned MySQL 9.7 validation`。
- 修正文档中将 2026-10-15 的历史 MySQL 8.4 验证目标称作“项目基线”的表述，避免误解为当前部署要求。

## 验证与限制

- `git diff --check` 通过；Ruby YAML parser 成功解析 `docker-compose.yml` 与 `.github/workflows/quality.yml`。
- 静态搜索确认 Compose、CI、README、部署文档和 SQL 说明把 MySQL 9.7 标为计划验证目标；8.4 仅保留在历史阶段记录与不再测试的决策说明中。
- 静态比对新结构迁移与 bootstrap：四张目标表的 `enterprise_id` 均为 `BIGINT NULL`，索引名/列与新装结构一致；脚本按当前 schema 检查列和以 `enterprise_id` 为首列的索引。未在 MySQL 中执行，幂等性与兼容性尚无动态证据。
- 两个主题提交均只写入本地 Git；没有运行测试、数据库迁移、Compose 或远端 CI，没有推送。
- 当前任务的数据库回归尚未执行；已知本机没有 Docker/Podman 等容器运行时，MySQL 9.6 临时实例此前启动崩溃；`REVIEW_DB_*` 隔离库变量未配置。不得据静态改版推断 9.7 上运行通过。
- CI 已配置 MySQL 9.7，但首次运行尚未发生；本轮不推送、不触发远端工作流。
- 前序无数据库后端单元回归记录为 146 项通过、0 失败/错误/跳过；这不覆盖数据库集成回归，也不是此次基线变更后的回归。

## 下一步

- 先核实正式部署环境的 MySQL 版本，再决定是否继续以 9.7 为唯一基线，并将 Compose / CI 与目标对齐。若正式目标确为 9.7，再在隔离 9.7 环境运行完整后端回归，或等后续 push / pull request 触发已更新的 CI。当前没有 9.7 动态验证证据。

## 本任务变更文件

- `.github/workflows/quality.yml`、`docker-compose.yml`
- `README.md`、`docs/01-project-overview.md`、`docs/07-deployment-and-configuration.md`、`docs/08-known-issues.md`、`docs/16-business-acceptance.md`、`docs/README.md`
- `medical-valley-server/sql/README.md`
- `HANDOFF.md`

## 已提交的企业归属迁移工作

- `921e776` 新增 `medical-valley-server/sql/migration_enterprise_isolation_schema.sql`：为企业用户、申请、报修、反馈补缺失结构，不回填数据。
- 同一提交更新旧迁移说明及 SQL README、数据库设计、企业隔离和企业核验文档。
- 迁移尚未应用到任何数据库；实际目标 schema 的列、类型、索引及迁移状态仍需在部署/隔离环境核实。

## 安全边界

- 不连接本机 `127.0.0.1:3306/medical_valley`，包括只读查询；不读取 `backups/`。
- 不调用真实模型 API。
- 不启动当前 Compose：其默认端口为 3306，且初始化 schema 为 `medical_valley`；数据库动态验证必须先准备并核实独立隔离目标。
- 不自动提交、推送或执行生产迁移。
