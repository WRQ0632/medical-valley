# 当前任务交接
- 任务 / 更新时间：repair-history-timing-pr-ci / 2026-10-21
- 状态：开发分支已推送、Ready PR #2已创建，功能head真实CI四项通过；本文随文档补录提交，最终文档head状态以PR实时检查及本次交付回复为准。
- 工作目录：/Users/wangruiqing/Project/Project_Java/medical-valley
- 分支：codex/repair-history-timing；本文件随功能提交，提交号以git log -1为准。
- 基准及保留候选：codex/release-candidate-20261020@3c525365f3d9f94b24544a0b2a472896ba3dfe3c；候选分支未变。

## 目标与完成标准
按用户授权推送报修开发分支、创建指向候选分支的PR、核对当前head真实CI，失败则修复补回归，更新并推送文档与交接。暂不合并、不部署；禁止访问业务库、backups或真实模型API。

## 已完成与当前变更
- 新增可空接收/首次处理/完成DATETIME(6)与mv_repair_event；迁移无固定USE、不回填历史、可重放；bootstrap/init.sh及备份演练同步25表。
- 创建、实际更新、系统超时同事务记录轨迹与revision；已有首次时间不覆盖，相同内容+当前revision不写事件，旧revision仍409。轨迹随工单删除级联，不替代保全审计。
- 管理端history要求repair:view；企业端只接受已核验enterprise_id或未绑定工单owner规则；同一事务快照返回当前工单/时间/最近100条轨迹。企业会话读取有清理写入，外层普通事务不能标只读。
- 双端共用详情弹窗；全量统计新增有效样本平均响应/完成分钟数及样本数，排除未知/负值，直接完成不伪造响应时间。JSON未知值可能省略，前端DTO标为可选并按未记录处理。
- 本轮真实浏览器发现409后仅刷新列表/汇总、未刷新时效，造成列表已完成而样本仍旧；现统一刷新列表/汇总/统计，统计请求具备序号、账号与卸载保护。新增repair-refresh.test.mjs 3项执行页面实际逻辑，覆盖冲突刷新、迟到请求/卸载及统计失败保留原错误。
- 完整差异审查覆盖权限归属、快照锁序、事务回滚、时间保持、幂等、迁移及交付脚本；修复后未发现其他阻塞项。更新docs/03、04、15与sql/README，未改变候选PR。

## 验证证据
- 上一轮同一后端业务实现：显式13421隔离库、AI及作业false、test profile及4个DB门禁true，./mvnw -o test：241通过，0失败/错误/跳过；check_test_results.py通过（8类DB测试均运行）。日志/private/tmp/mv-repair-full-backend-final.log。本轮不重复计为新增测试。
- 本轮server：APP_AI_ENABLED=false APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false ./mvnw -o -DskipTests package通过，使用该产物真实联调。日志/private/tmp/mv-repair-live-package.log。
- 本轮web：npm test 119通过，0失败/跳过；npm run build及npm run lint通过。日志/private/tmp/mv-repair-live-web-{tests,build,lint}-final.log。
- 本轮Python脚本unittest 41通过，bash -n sql/init.sh及git diff --check通过；日志/private/tmp/mv-repair-live-python-tests.log。
- 上一轮同结构迁移89断言、25表跨实例合成恢复84断言通过；摘要/private/tmp/mv-repair-{migration,backup}-summary.json，未重复计为本轮新验收。
- 本轮真实MySQL9.6.0临时实例13423，schema medical_valley_review_live_repair；核实datadir/socket/版本/端口后仅导入合成种子。后端18081使用干净环境、classpath配置、test profile、AI及作业false；前端5182只同源代理/api至本轮后端，无mock身份/业务数据注入。
- CUA浏览器：企业A提交101→管理端处理30%→完成100%→企业刷新见3条轨迹；两管理页并发旧表单409；修复后102直接完成，409后完成样本1→2且首次响应仍1；整页刷新保持结果；同名B列表0；旧种子工单缺失时间字段仍显示未记录。
- 真实HTTP16项检查通过：双端历史一致、匿名/跨认证域401、跨企业400、提交重放不重复事件、409后状态/轨迹不变、平均数与SQL微秒差匹配。无凭据摘要/private/tmp/mv-repair-live-http-results.json。
- 真实浏览器截图/private/tmp/mv-repair-live-history.png、/private/tmp/mv-repair-live-stats.png。未触发真实模型或其连通性端点。

## 未完成与下一步
本轮功能无实现待办，未发现CI失败。功能提交f99cbaa的四项真实检查均成功；本文档补录提交必须单独核对其远端最终head及push/pull_request四项检查，结果以PR Checks及本次任务最终回复为准，不把f99cbaa状态冒充后续提交状态。未经用户新授权不合并、不部署。

## 决策与未验证范围
超时判定仍按submit_time，时效按数据库接收时间起算；不是工作时段SLA或劳动时长。仅验收本地MySQL9.6.0，正式目标环境仍未验证；本功能的GitHub Actions MySQL9.7.2隔离CI已通过，见本轮PR/CI现场。候选分支保留原提交，与本地新开发提交区分。

## 运行资源与清理
本轮13423临时MySQL已正常关闭并销毁datadir/schema；18081后端、5182前端已停止；临时浏览器标签已关闭；生成的测试凭据/会话文件和配置已删除。保留上述无凭据日志、摘要、截图；上一轮13421/13422实例也已清理，无本轮遗留服务进程。未访问业务库/业务备份，未调用真实模型API。

## 本轮PR/CI现场
PR：https://github.com/WRQ0632/medical-valley/pull/2（Ready for review，已附加当前任务，base为候选分支，未合并）。功能源码f99cbaaae40abaf5f9f66f46fc4fa317084e8327；push run39549731783与pull_request run39549847513均成功，PR显示4/4检查成功、无冲突。日志核实后端241项/0失败错误跳过、前端119项/0失败跳过、两个MySQL9.7.2实例25表恢复84项；恢复HTTP、交付冻结/上传/私密文件清理步骤成功。未发现CI失败，不新增无关测试。

远端候选仍为3c525365f3d9f94b24544a0b2a472896ba3dfe3c。docs/29-repair-pr-ci.md及docs/README、docs/15已补PR和CI证据。使用已有Chrome GitHub登录读取结果，不导出浏览器凭据、未新建gh授权；只通过SSH推送开发分支。没有本轮本机数据库/应用进程，未访问业务库/备份/真实模型。
