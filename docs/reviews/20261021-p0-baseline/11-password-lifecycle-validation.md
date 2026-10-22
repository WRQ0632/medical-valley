# 须改密生命周期与管理端自助改密：本地验收

2026-10-22。用户已明确批准按[10方案](10-password-change-lifecycle-proposal.md)实现。分支codex/post-pr6-local-development，基准971d4d00e73557fea0d64bcabb640d5c51042e39；本轮实现及原六份设计文档全部保留未提交，未推送、未部署。main未改动。本记录适用于当前工作区，不将历史CI绿灯贴到未提交实现。

## 已实现

- 双域账号持久password_change_required，登录/me返回状态并重新查询账号；旧JSON无字段或快照false不能绕过账号true。受限用户权限集合为空，业务HTTP默认拒绝，精确白名单仅本域me/改密/退出；公开接口契约保留，super无豁免。
- 新建管理员、代改管理员密码、重置企业密码置true；自助改密清false；注册默认false；纯资料修改、核验及旧格式重哈希不清标记。全新bootstrap的演示管理员显式true；存量脚本仅加列，不按哈希/用户名推断账号状态。
- PUT /api/auth/password接受oldPassword/newPassword，只修改会话自身账号，property/park/super都可用，无需admin:update。双端自助沿用新密码策略、原密码原文兼容，拒绝新旧相同。
- 保留管理员互斥行→账号→会话锁序；企业账号→会话锁序。账号锁后以FOR UPDATE当前读再次核实Token、域、用户ID及期限，关闭等待期间撤销后继续清标记的路径。哈希、清标记、撤销在同一事务；管理端全部退出，企业端保留当前会话，不重签、不续TTL。
- 计算准入优先于失败窗口身份读取和事务，覆盖完整计算/提交/回滚；管理端自助有按自身ID＋来源的失败窗口，纯资料更新仍不占名额。旧密码错误计失败，格式/同值拒绝及满载不计凭据失败。
- 双端独立改密页不挂载业务布局；受保护导航先me，未知状态不放行业务，403须改密保留Token；迟到me/403/保存/退出响应不能覆盖或清理替换账号。管理端头像菜单新增自己的改密入口。

## 实测与范围

| 验证 | 命令/条件 | 结果 |
|---|---|---|
| 完整后端 | server目录，已核实临时MySQL9.6.0、随机回环端口51388、独立临时datadir及medical_valley_review_password；test profile、AI和两种作业开关false、四组DB门禁true；./mvnw -q test，随后scripts/check_test_results.py target/surefire-reports | **309项，0失败/错误/跳过**；新增生命周期DB类进入CI结果门禁 |
| 关键并发/事务 | PasswordLifecycleIntegrationTest屏障＋MyBatis查询事件探针，真实独立事务；非sleep推断 | 重置/自助两种顺序（双域）、两次自助争用（双域）、会话撤销后不可复活、写入/撤销之间异常回滚、真实HTTP property自助及受限403均通过；既有登录/改密、最后super及报修并发回归继续通过 |
| 认证/门禁 | PasswordLifecycleTest、PasswordLifecycleGateTest、AuthenticationAttemptAspectTest、AuthenticationComputationTest及原回归 | 旧payload/旧格式升级、禁用/撤销拒绝、同密码拒绝、精确方法路径与变体、super、失败窗和饱和前置探针通过 |
| 前端 | web目录npm test、npm run build、npm run lint | **136项通过**；vue-tsc/Vite构建、只读oxlint/eslint通过 |
| 浏览器 | 127.0.0.1:5181隔离review-server，API全本地stub、CSP阻止外部请求 | 物业业务入口重定向独立页、表单渲染/填写、管理端保存回登录、企业端受限导航/刷新及保存后保留会话进入首页通过；无真实模型调用，不冒称真实后端整套浏览器流程 |
| 增量迁移 | scripts/accept_migrations.py，另三个全新合成schema，新增生命周期脚本纳入原链 | **99项断言通过**；旧行保留、重复执行、结构一致、不推断旧账号、不兼容列拒绝及失败修复后重跑通过 |
| 发布脚本 | server目录python3 -m unittest discover -s scripts/tests | **41项通过** |

初轮HTTP夹具因新建账号须改密返回403，已让夹具先真实自助改密再登录，不通过清标记绕过门禁。浏览器发现未导入Element表单组件、类型检查不能捕获空表单，已修复并实测控件及保存；并发探针改用MyBatis事件，不在接口Mapper上调用不存在的抽象realMethod。

日志在/private/tmp/mv-password-backend.log、mv-password-web-tests.log、mv-password-web-build.log、mv-password-web-lint.log、mv-password-python.log；迁移报告位于/private/tmp/mv-password-lifecycle-6le1xmqg/migrations-final/migration-results.json。这里只记录安全摘要，详细日志不提交；[结构化结果](password-lifecycle-evidence.json)。原始Surefire包含环境属性，不应作为可公开交付件复制。

## 迁移与尚未验收的边界

新增[迁移脚本](../../../medical-valley-server/sql/migration_password_change_required.sql)与bootstrap同步，25表数量不变。旧结构部署本代码前必须补列；没有访问业务库、执行真实存量迁移或决定真实账号名单。MySQL DDL非整体事务，遇到不兼容列不覆盖；核对部分完成项后修正重跑，不自动清标记或DROP列。

验收条件A01～A08已有对应静态/单元/HTTP/隔离库证据；A09仅本地stub浏览器＋前端逻辑回归，不代表目标环境全链路；A10合成迁移及错误恢复已验证，实际目标环境部署/旧版本回退未执行。账号状态在新请求鉴权检查点生效，不承诺打断此前通过检查的在途业务/SSE。旧版本无门禁，激活标记后不混跑；回退旧版须关闭外部入口或使用同等保护，清会话不能代替。

**本机版本9.6不等于目标MySQL9.7。** 本轮没有推送/新PR/新CI，不宣称真实9.7通过；未来获推送授权后再核对该head。可信代理、低频分布式猜测、NAT、完整collation、旧输入上限、多实例等独立边界保留。本轮已核实身份并关闭临时MySQL、销毁datadir和私有配置、停止mock前端、关闭验收标签页；保留报告及私有日志。清理摘要/private/tmp/mv-password-cleanup.json，根HANDOFF记录最终现场。
