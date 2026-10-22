# 当前任务交接
- 任务 / 更新时间：auth-repair-pr-delivery / 2026-10-22
- 状态：进行中；认证已独立提交，报修修复准备第二笔；两笔完成后推送、建PR、核对最终head真实MySQL9.7 CI。暂不合并、不部署。
- 工作目录：/Users/wangruiqing/Project/Project_Java/medical-valley
- 分支/基线：codex/auth-repair-hardening，从已fetch核对的origin/main 0efaeffffc1c15bf857d0b9fdee0e96a2c28328e新建；原开发分支保留。

## 目标与完成标准
按用户授权修复报修超时扫描/人工完成死锁，保留completed终态、revision及处理记录一致性，补回归、文档与交接。现已另获授权分开提交并推送、创建main目标PR与核对真实CI；不合并、不部署，禁止业务库/备份与真实模型API。完整保留前轮未提交认证计算保护及Kimi底稿修正。

## 已完成与当前变更
- 根因：原超时SELECT按submit_time范围扫描取得次索引锁，再等PRIMARY；人工更新先锁PRIMARY再更新submit_time次索引，ORDER BY id不能确保实际加锁路径，形成反向锁序。
- 仅改RepairHistoryQueries/RepairService超时路径：无锁发现候选ID，按ID升序逐条FORCE INDEX(PRIMARY)点锁当前读，重新判断pending/processing与超期条件；完成、删除、不再超期跳过，新出现候选可待下次扫描。
- 原markRepairTimeout状态保护、revision+1与recordRepairEvent保持同一Service事务，事件失败整批回滚；未增加死锁吞错或重试，未新增表/索引/迁移。
- 新增RepairTimeoutConcurrencyTest四项真实MySQL回归：人工先锁/完成、超时先提交/旧revision冲突后刷新完成、并发调度各单只写一次、第二事件失败使整批状态/版本/事件回滚。
- 时序由performance_schema真实PRIMARY锁等待安排，不靠固定sleep猜测。人工提交保留秒值到分钟规范化的次索引变动，旧SQL稳定捕获死锁；修复后同用例通过。
- docs/15、08、P0矩阵D-15及历史验收指针已更新，新05验收报告和repair-deadlock-evidence.json保留口径、源码/测试摘要；没有将历史发现删除。
- 前轮仍保留：七个密码入口共享事务外并发准入（默认2，满额立即429）、会话事务内不批量过期清理、相关12项回归和底稿计数/风险前提修正。详见04认证验收；本轮未改认证实现。

## 验证证据
- 修复前在旧SQL执行新确定性用例：1项错误，DeadlockLoserDataAccessException；/private/tmp/mv-repair-deadlock-before.log。是真缺陷动态复现，不是编译或环境失败。
- 修复后定向18项全通过、0失败/错误/跳过（新4项 + RepairHistoryIntegrationTest9项 + RepairSubmissionIntegrationTest5项）；/private/tmp/mv-repair-deadlock-after.log。
- 最终server目录显式配置本轮隔离库，APP_AI_ENABLED/APP_AI_MOCK/APP_JOBS_ENABLED/APP_JOBS_RUN_ON_STARTUP=false、test profile、四数据库测试门禁true，执行`./mvnw -o clean verify`：265项、0失败/错误/跳过，打包成功；`python3 scripts/check_test_results.py target/surefire-reports`同样265/0/0/0。/private/tmp/mv-repair-deadlock-full.log。
- 前轮认证及既有报修并发用例包含在最终265项中，未删除或跳过用例。没有前端实现改动，不重复前端构建。
- git diff --check通过；本轮是未提交工作树，265不是已推送提交的CI结果。源码指纹见docs/reviews/20261021-p0-baseline/repair-deadlock-evidence.json。

## 未完成与下一步
提交报修第二笔后推送本分支，使用已有Chrome GitHub登录创建指向main的PR，核对最终head的push与PR四检查（MySQL9.7）。CI失败直接修复补回归。gh未登录，不导出浏览器凭据；先确认GitHub标签URL，不刷新本地业务页。最终证据写入PR现场与本地交接，避免自引用提交循环。

## 决策与待核实假设
- 本轮MySQL9.6.0独立临时实例验证；目标/CI MySQL9.7未复验，未做浏览器、真实模型或部署验收。
- 两阶段候选扫描增加逐ID往返，本批仍同一事务持锁至提交，大批量吞吐/容量未验收；后续分批须另定义原子性。仅修复已复现的这条反向锁路径，不宣称所有可能死锁都不存在。
- 认证按账号/来源失败窗口、公平配额、可信代理、多实例共享、弱密码与须改密仍独立待决定；本轮未扩大范围。

## 运行资源与清理
- 自建MySQL9.6.0曾为PID84311、127.0.0.1:51349，目录/private/tmp/mv-repair-review-56e2vbe0/data；导入前与清理前SQL核对datadir/port/version，只有medical_valley_review_repair合成schema。
- 已mysqladmin shutdown、确认pid文件消失、销毁全数据目录与临时实例配置；无本轮遗留进程/数据库。测试日志保留/private/tmp，target/为忽略构建输出。
- 前轮63971实例已在前轮销毁，未重新连接；Kimi原探针/tmp/mv-cov-probe及其他原有资源未动。未访问3306业务库、backups、真实模型或用户既有服务。
