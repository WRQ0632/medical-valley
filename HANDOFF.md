# 当前任务交接
- 任务 / 更新时间：auth-repair-pr-delivery / 2026-10-22
- 状态：两项修复已分离提交、推送并创建PR #5；功能head四项真实CI全部成功。补交CI文档后最终head结论保存在PR正文，接手时需核对该明确head。不合并、不部署。
- 工作目录：/Users/wangruiqing/Project/Project_Java/medical-valley
- 分支：codex/auth-repair-hardening；基线origin/main 0efaeffffc1c15bf857d0b9fdee0e96a2c28328e。

## 目标与完成标准
用户授权认证保护和报修死锁分别提交并推送，创建main目标PR，核对最终head真实MySQL9.7 CI，发现问题直接修复补回归；继续禁止业务库/备份与真实模型API。不合并main、不部署。

## 已完成与当前变更
- 独立认证提交3eb8fb0ea04516e79bd2412ee1c022c2d5794290：七入口事务外计算准入，默认2，满额立即429，提交/回滚后释放；保留密码锁序、会话撤销及有效期，账号事务不混入全局过期会话删除。12项新增回归与修正后的Kimi底稿同笔。
- 独立报修提交ce2411e46511dde1a6e7157693ce9c67ce7b4ce5：无锁候选ID扫描，再按ID升序PRIMARY点锁当前读复核；completed不倒退，revision/事件同事务，事件失败整批回滚。4项新增确定性真实并发/回滚回归；无表/索引迁移。
- 原开发分支保留，新分支从最新main创建；所有原未提交内容已纳入上述对应提交。最终源码指纹与两份验收摘要一致，未改CI YAML、依赖或前端实现。
- PR https://github.com/WRQ0632/medical-valley/pull/5，base main，Open / Ready for review，已挂到当前任务；gh未登录，通过已有Chrome登录创建，不导出凭据。

## 验证证据
- 本地MySQL9.6隔离合成库265项与clean verify打包通过，临时实例已销毁；旧报修SQL被新确定性交错回归动态复现死锁，修复后定向18项通过。细节见04/05验收，旧日志保留/private/tmp。
- 功能head ce2411e真实MySQL9.7 push https://github.com/WRQ0632/medical-valley/actions/runs/39721803091 与PR https://github.com/WRQ0632/medical-valley/actions/runs/39721912539 四项全成功，PR显示All checks have passed、4 successful checks，无冲突。
- push后端job119636734275实际日志265项，失败/错误/跳过0，BUILD SUCCESS，防跳过门禁同样265/0/0/0；PR后端job119637081151成功。双实例合成恢复、恢复HTTP（push32项）、制品生成上传与私密文件/容器清理成功；没有CI失败或新增源码修复。
- CI文档补交会产生新head，以上记录仅绑定功能head，最终head push/PR四检查另在PR正文核对后保存，不冒充相同SHA，也不进行自引用文档提交循环。
- 详细证据见docs/reviews/20261021-p0-baseline/06-pr-ci.md。git diff --check及文档相对链接检查通过。

## 未完成与下一步
两项实现没有待办。当前交付收尾是核对文档提交新head的push/PR四检查并将真实SHA与运行链接补到PR正文；完成后回复用户。接手先读PR现场判断是否已完成，不自动合并或部署。

## 决策与待核实假设
单实例计算保护不代替按账号/来源失败窗口、公平性、可信代理、多实例共享或弱密码治理；这些仍待决定。报修逐候选SQL往返和本批持锁至提交的容量边界不变；不宣称所有死锁皆消除。真实模型、目标环境部署和浏览器本轮未验收。

## 运行资源与清理
本轮未启动本地应用/数据库/模型；前轮63971/51349临时实例及合成schema均已销毁。远端CI负责各自临时容器与私密文件清理，步骤成功；未触碰用户服务、3306业务库、backups或真实模型。本轮只新增Chrome GitHub任务标签与/private/tmp/mv-split-delivery-*混合文档快照，无敏感配置。
