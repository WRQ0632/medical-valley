# 认证失败窗口与新密码策略：本地实现验收

> 后续交付授权：用户已单独授权提交/推送、创建指向main的PR及核对真实MySQL9.7 CI；本页记录本地阶段，最新交付以[09记录](09-auth-window-password-pr-ci.md)为准。不合并、不部署和禁区持续有效。

## 身份、授权与变更

日期2026-10-22，基线`cecb3c41476d2a853a0a79b3b45dec63e2f49c02`，分支`codex/post-pr5-local-development`。本轮代码与文档尚未提交，不能将此基线SHA称为含有新实现的提交。用户明确批准按[07最小方案](07-auth-window-password-proposal.md)实现、补回归及文档；不推送、不部署。开始已有八份文档变更（其中07未跟踪），全部保留。

新增`AuthenticationAttemptLimiter`/`AuthenticationAttemptAspect`/`AuthenticationSource`、内部凭据拒绝类型、窗口429类型、`NewPasswordPolicy`及code point Bean Validation；七个认证计算服务入口增加窗口标记，五类新密码设置统一规则。窗口→计算名额→原事务/锁/校验→提交或回滚→窗口结算；无密码管理员资料编辑沿用原事务语义。没有修改Mapper锁序、PasswordHasher、会话撤销SQL、数据库结构或引入新依赖。

前端注册、企业自助改密、管理员建号/改密、企业账号重置共四页同步规则。移除管理员密码trim与32/64位HTML上限；共享即时校验按code point计数。HTTP429不自动重试且不清当前会话，弱口令清单仍由后端强制，不复制成第二套客户端权威清单。

## 实测结果

| 验证 | 结果与口径 |
|---|---|
| 无数据库子集 | `APP_AI_ENABLED=false ./mvnw -q '-Dtest=*,!MedicalValleyServerApplicationTests' test`：当时283项，执行222、跳过61，0失败/错误。之后新增用例已纳入下方完整回归，不把跳过称为通过。 |
| 隔离完整后端 | 临时MySQL **9.6.0**，随机回环端口54962，独立临时datadir与`medical_valley_review_auth_window`；核实版本、端口、目录、socket身份后仅导入mysql_bootstrap合成种子。test profile，AI和两种状态作业开关均false，四组DB门禁true。`./mvnw -q test`最终 **288项、0失败、0错误、0跳过**。 |
| 来源解析补充回归 | 完整回归后收紧“仅IP字面量、禁止十六进制主机名触发DNS”判断；无库`-Dtest=AuthenticationSourceTest test` **2项通过**。此小改未再重复全套数据库测试。 |
| 前端 | `npm test` **121项、0失败/跳过**；`npm run build`及`npm run lint`通过，oxlint为0错误/警告。 |
| 文档/差异 | `git diff --check`、本轮文档相对路径和新增安全文件引用检查；未提交敏感配置或测试凭据。 |

原始日志在`/private/tmp/mv-auth-window-{unit,db-test,source-test,web-test,web-build,web-lint}.log`（unit日志实际名为`mv-auth-window-unit.log`）。临时日志可能被系统清理，关键计数已记入本页；不得将本地9.6结果称为目标9.7 CI。早先编译/旧夹具失败已修正；首次完整283项时一项旧夹具没有操作者，修正后完整287、再加别名验收最终288通过，未关闭门禁或绕过业务保护。

复现须重新建立并核实独立临时实例；本轮已重新核实身份，通过socket关闭PID1491/端口54962实例，确认socket及pid文件消失后销毁datadir/config；清理结果保留于`/private/tmp/mv-auth-window-db-cleanup.json`。原实例已经销毁。完整命令沿用AGENTS：显式设置核实的REVIEW_DB_URL/USERNAME/PASSWORD，再映射到DB_*，`APP_AI_ENABLED=false APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false SPRING_PROFILES_ACTIVE=test PAGINATION_DB_TEST=true ISOLATION_DB_TEST=true REPAIR_DB_TEST=true APPLY_TASK_DB_TEST=true ./mvnw test`；缺变量拒绝执行，不能复制临时端口当作可用数据源。

## 关键回归与方案出口

- `AuthenticationAttemptLimiterTest` 8项：滚动边界/Retry-After、来源跨域聚合、原子并发预留、完成时计失败、异常/成功释放及幂等结算、在途不超时误清、容量满失败关闭与过期恢复、注册/写入提交配额、键归并、重启不保留状态。
- `AuthenticationAttemptAspectTest` 7项：真实Spring事务advisor，连接/锁/哈希探针；拒绝不进入密码Service事务，获准时按顺序触发连接与哈希；HTTP429稳定code；系统错误、提交失败、计算繁忙不累计密码失败；五类新密码格式拒绝、管理员权限/共享提交配额、企业旧密码错误依验证身份计数。企业身份查询允许先访问数据库，不虚称整个HTTP无DB。
- `NewPasswordPolicyTest` 3项、`NewPasswordServiceTest` 2项：14/15/128/129 code point、补充平面字符、内部/首尾空白及BOM、长度达标但在清单内口令、同账号口令；直接Service调用五类设置也不能绕过。旧6位、首尾空白和超128字符口令继续可校验及重哈希；会话变更保持既定语义。
- `AuthenticationComputationIntegrationTest` 5项：原有双域登录/改密两先后顺序的4项真实锁回归继续通过；另验证实际unicode_ci下ASCII/大小写/全角别名共享失败窗口、另一来源不被全局锁死，合成旧6位明文登录升级为PBKDF2。短旧密码通过合成账号直接初始化模拟存量，不调用新设置接口写弱口令。
- `AuthenticationSourceTest` 2项：伪造转发头不改变peer，IPv6压缩/展开及IPv4映射归并；纯十六进制主机名、非IP和非法数值不做DNS。真实代理转发链不是这两个本地测试能证明的，仍待环境证据。
- 既有Service/Bean Validation/报修与分页等回归的合成新密码夹具同步升级；集成夹具显式提供有权限操作者和独立测试来源，不关闭窗口，也不提高生产配额来让测试通过。

A01～A08的应用内约束已有上述回归证据；真实代理/网络、全部collation等价、目标9.7 CI、浏览器全流程及上线容量/误伤评估仍未验收，不能笼统宣称八项在所有环境全部通过。最低成本格式在事务前拒绝，但企业重置密码的“等于目标账号”判断要在读取锁定目标后完成，不承诺该类语义错误也零事务。

## 保留边界与下一步

1. 默认采用容器remoteAddr，不读取任何转发头。容器/框架重写行为及直连可达范围尚须docs/28 E06证据；CORS另算。没有HTTP上下文的内部调用共享internal来源，批处理也受配额。
2. 账号键保守归并并非MySQL collation完整复刻。合成库确认unicode_ci的straße/strasse等价，当前键仍可能不同；来源总失败30/5分钟继续兜底，不能声称账号别名全面封堵。其他存量collation也不能由本次推断。登录账号输入上限64 code point取自现有表宽，不截断；没有改旧密码输入上限。
3. 共享出口/NAT误伤、低频分布式猜测、内存满时新用户暂拒、重启清零、多实例不共享依旧；不做账号全局锁定。无须改密生命周期，存量默认/弱密码不会自动失效；旧输入体积上限与恢复途径待独立设计。这些G3项目未关闭、未替用户接受风险。
4. 完成本地审阅后由用户决定是否提交/推送及核对9.7 CI；本轮没有这些授权，也没有部署、真实模型联调或目标迁移授权。

本轮未访问`127.0.0.1:3306/medical_valley`或backups，未调用真实模型API；test profile继续阻止真实AI与状态作业。
