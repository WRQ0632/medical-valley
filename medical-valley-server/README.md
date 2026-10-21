# medical-valley-server

Java21 / Spring Boot / MyBatis后端，同时服务园区管理端`/api/**`与企业端`/api/settlement/**`。依赖与版本以[pom.xml](pom.xml)为准；认证是UUID Token与`mv_session`持久会话，权限和企业归属在服务端强制校验。

## 本地开发

- IDEA选择本机JDK21，重新导入Maven；编译保留`-parameters`。只重启旧class不会修复参数名缺失。`.idea/`是本地配置，不跟踪；切换跨越取消跟踪提交的旧分支后，必要时重新选择项目SDK。
- 应用无默认数据库地址/凭据，缺配置在创建连接池前拒绝启动。配置存在不代表目标正确或已获访问授权。启动前必须核实数据源及schema，不将健康检查当作无数据库操作。
- 当前agent禁止访问`127.0.0.1:3306/medical_valley`，包括只读；不读取`backups/`，不调用真实模型API。动态验收只使用核实后的临时实例/schema及合成种子。
- AI及两个状态作业开关默认关闭；关闭它们不等于不连接数据库。完整上下文测试仍需要隔离库；`test` profile拒绝真实AI及状态作业。

本目录可执行下列不启动完整应用的检查：

```sh
APP_AI_ENABLED=false APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false \
./mvnw -o -Dtest=ListSummaryBindingTest,ListSummaryControllerTest test
```

`-o`要求依赖已在本机缓存；未缓存时按既有网络授权准备依赖。这里的standalone MVC测试使用mock Mapper，不装配数据源。完整回归须先准备隔离库、启用四个数据库门禁并检查Surefire结果，命令见[项目指令](../AGENTS.md)和[部署配置](../docs/07-deployment-and-configuration.md)，不要直接无配置运行完整测试。

## 实现与文档

- [后端架构](../docs/02-backend-architecture.md)：Controller → Service事务 → Mapper注解SQL。
- [接口](../docs/03-api-reference.md)、[数据库](../docs/04-database-design.md)、[SQL说明](sql/README.md)：新装bootstrap会DROP重建表，存量库只能按依赖与缺项升级；脚本存在不代表已执行。
- [权限](../docs/05-security-and-permissions.md)、[企业隔离](../docs/11-enterprise-isolation.md)：前端按钮不是安全边界，不按企业名称兜底授权。
- [报修](../docs/15-repair-workflow.md)：requestId幂等、expectedRevision冲突、终态、同事务事件和实际时效；未知历史时间不回填。
- [当前缺口](../docs/30-post-merge-development.md)、[根README](../README.md)：已合并main不等于已部署、已选定发布件或真实模型验收通过。

`HELP.md`是被忽略的本机辅助文件；团队开发说明以本README和docs为准。文档中的历史测试数字只对应其记录的提交与环境。
