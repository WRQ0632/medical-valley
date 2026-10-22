# 认证计算保护本地验收（2026-10-22）

这是后续授权实施记录，不覆盖前三份底稿的67d10a2历史基线。本轮工作在`codex/local-development-after-pr3`的未提交工作树完成，未提交、推送或部署。

## 行为与边界

七个密码服务入口增加共享计算准入，默认并发2，配置范围1–64。名额在Spring事务advisor之前取得，提交/回滚后释放；满额立即429、Retry-After:1，无准入等待。含旧格式升级在内的整段认证事务只持一个名额。
管理员不改密码的资料更新不占名额；密码服务若从已有事务进入则拒绝。现有HTTP调用链均从事务外进入，未来入口须通过Spring代理，禁止内部自调用绕过。
原密码验证/账号行锁/会话写入顺序不变；企业自助改密保留当前token，管理端改密/重置撤销全部相关会话。

并发回归暴露原会话全局过期删除与账号锁顺序反向：账号事务内不再执行批量过期删除，普通非事务会话读写仍清理。SQL有效期检查与按用户撤销保持，不延长会话有效期。
三个已有隔离测试用例类仅将注册种子放入直接构造的服务，以保留框架外层回滚事务；真实认证代理由独立事务测试覆盖。直接JDBC改种子后显式清MyBatis缓存，不依赖全局会话删除的附带刷新。

该保护不提供账号/IP失败窗口、公平配额、可信代理规则、多实例共享容量或弱密码治理。已登录HTTP的认证拦截器可能先查会话；“拒绝不取连接”指密码服务事务，不能扩张成整个HTTP请求零数据库访问。

## 回归与证据

- 新增12项：AuthenticationComputationTest 6项、AuthenticationComputationIntegrationTest 4项、DbSessionCleanupTest 2项。
- 最小Spring AOP与真实事务advisor探针：七入口满载时无连接/Mapper/哈希/会话调用、429契约、提交期间仍占名额、Error/业务异常/提交失败释放、升级重哈希仍持名额、已有事务拒绝、无密码资料更新不抢名额、配置边界。
- 四项真实MySQL交错：双端登录先于改密时，新签发的旧密码会话被撤销；改密先于登录时旧密码不能登录；企业改密保留当前会话，新密码可登录。测试通过MyBatis执行探针确定第二事务到达锁查询，未用sleep安排交错。
- 会话两项：账号事务内不作全局过期清理，非事务仍清理；延后物理删除不使过期token有效。
- 最终`./mvnw -o clean verify`：**261项、0失败、0错误、0跳过，打包成功**；`python3 scripts/check_test_results.py target/surefire-reports`同样261/0/0/0。
- 日志：`/private/tmp/mv-auth-protection-final.log`；源码/测试摘要与汇总见本目录`auth-computation-evidence.json`。

命令在server目录执行，连接前核实独立实例的datadir、port与version，数据只来自仓库bootstrap合成种子。复现须重新提供核实过的临时库参数：

```sh
DB_URL="${REVIEW_DB_URL:?须先核实独立临时库}" \
DB_USERNAME="${REVIEW_DB_USERNAME:?须先设置临时库用户}" \
DB_PASSWORD="${REVIEW_DB_PASSWORD?须先设置临时库密码}" \
APP_AI_ENABLED=false APP_AI_MOCK=false \
APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false SPRING_PROFILES_ACTIVE=test \
PAGINATION_DB_TEST=true ISOLATION_DB_TEST=true REPAIR_DB_TEST=true APPLY_TASK_DB_TEST=true \
./mvnw -o clean verify
```

本机临时实例MySQL9.6.0，随机回环端口63971，数据目录`/private/tmp/mv-auth-review-1vkuozl9/data`；与此前CI MySQL9.7不同。本轮无新远端CI、无浏览器全流程或真实模型验证，未访问业务库/业务备份。

## 未隐瞒的既有失败

调试期间完整回归复现报修扫描/人工完成死锁；未修改的67d10a2临时副本完整249项回归也在同一用例失败（单跑该类9项通过）。最后一轮261项全部通过，但不消除该交错风险。SQL次索引与PRIMARY反向锁序证据已登记D-15与docs/08，本轮没有修改报修代码或删除/跳过该用例。
基线对照日志`/private/tmp/mv-auth-baseline-full.log`；InnoDB证据`/private/tmp/mv-auth-review-innodb.txt`。

后续用户已单独授权修复D-15；当前本地实现及新回归见[死锁修复验收](05-repair-deadlock-validation.md)，不覆盖本文件的历史测试结果。
