# 当前任务交接
- 任务 / 更新时间：auth-window-password-pr-ci / 2026-10-22
- 状态：进行中。最新授权：提交并推送本轮改动、创建指向main的PR、核对当前head真实MySQL9.7 CI，失败则修复补回归；不合并、不部署。
- 工作目录：/Users/wangruiqing/Project/Project_Java/medical-valley
- 分支：codex/post-pr5-local-development；基准HEAD、本地main、origin/main缓存为cecb3c41476d2a853a0a79b3b45dec63e2f49c02。本轮没有fetch；当前工作区新实现不属于该提交，不能宣称远端已包含改动。

## 目标与完成标准
当前用户已授权提交、推送及创建PR/核对真实CI；以下本地实现阶段记录为前置证据，“未授权推送”已由本次明确授权取代。不合并、不部署和业务库/真实模型禁令继续有效。

用户明确批准按07最小方案实现认证失败窗口和新密码策略，保留登录/改密并发安全及旧密码兼容，补回归、更新文档；暂不推送、不部署。禁止业务库/业务备份和真实模型API。已完成授权范围，不自行扩展到须改密、部署或多实例治理。

## 已完成与当前变更
- 新增AuthenticationAttempt注解及外层切面、单实例有界滚动窗口、仅IP字面量的来源解析、内部凭据失败类型和稳定429响应。窗口在计算名额和密码事务前原子预留，失败后计数，系统异常/计算繁忙/提交失败不计密码错误；提交配额不退款。
- 双端登录同域＋来源＋账号5失败/5分钟，来源跨域30失败/5分钟；企业改密按已验证用户ID＋来源计旧密码失败；注册来源10提交/10分钟；管理员密码写入按有权限操作者ID共享30提交/分钟。不设账号全来源锁定，不sleep/排队，满表不淘汰有效状态，每类最多10000键、新增清理最多32项。
- NewPasswordPolicy/Bean Validation在五类新密码设置入口统一15～128 Unicode code point、整串弱口令清单、忽略大小写同账号拒绝、首尾空白/控制字符拒绝；哈希原文不变。旧密码校验、旧哈希升级不套新规则；不修改PasswordHasher、Mapper锁序或会话撤销SQL。管理员密码null/blank资料更新保留原事务与会话语义。
- 四前端设置表单共享code point提示；管理员不再trim密码，移除32/64位HTML上限；429即使设置retry也不自动重试/清会话。
- 新增窗口、AOP真实事务探针、来源、Policy及直接Service测试；扩展真实MySQL登录/改密并发回归与账号别名/6位存量升级验证。旧新密码设置夹具改为合成强口令，必要的集成夹具显式提供操作者/独立来源；没有提高生产配额或关闭窗口来让测试通过。
- docs/03、05、07、08、28、30，底稿矩阵/导航、根README与docs/README同步；07保留方案历史并标已批准，08-auth-window-password-validation.md记录实际验收和限制。
- 开始已有八份文档变更（含未跟踪07），均保留；之前收尾原件副本仍在/private/tmp/mv-post-pr5-preserve-7gds28z6。当前全部改动未提交，不覆盖用户此前文档。

## 验证证据
- 无库阶段：APP_AI_ENABLED=false ./mvnw -q '-Dtest=*,!MedicalValleyServerApplicationTests' test，当时283项中222执行、61跳过，0失败/错误；后续新增项进入完整回归。
- 完整隔离后端：临时MySQL9.6.0、回环54962、medical_valley_review_auth_window，核实版本/端口/datadir/socket身份后仅导入bootstrap合成数据。test profile、AI及两状态作业开关false，PAGINATION/ISOLATION/REPAIR/APPLY_TASK四DB门禁true，./mvnw -q test最终288/0失败/0错误/0跳过。包括双域两先后顺序4项并发回归及1项真实collation/旧6位升级回归。
- 完整回归后只收紧来源IP字面量判断，避免纯十六进制主机名触发DNS；无库-Dtest=AuthenticationSourceTest test补跑2项通过，未再重跑全套DB。
- 前端npm test 121通过、0失败/跳过，npm run build与npm run lint通过；git diff --check和变更文档相对链接检查通过。
- 日志：/private/tmp/mv-auth-window-unit.log、mv-auth-window-db-test.log、mv-auth-window-source-test.log、mv-auth-window-web-test.log、mv-auth-window-web-build.log、mv-auth-window-web-lint.log；汇总与清理JSON同前缀。详细长期记录见docs/reviews/20261021-p0-baseline/08-auth-window-password-validation.md。
- 非9.7验证；本轮未运行真实GitHub CI、浏览器完整流程、代理环境、真实模型或部署验收。历史PR #5 CI不冒充本轮CI。

## 未完成与下一步
本轮交付进行中：提交本轮代码/回归及相关文档，推送当前分支，创建指向main的PR，再核对该head的push与PR真实MySQL9.7检查，必要时修复。已核实gh未登录，沿用Chrome已有GitHub登录。不得合并或部署。CI身份与最终结果随后补入09交付记录，不用历史PR #5 CI替代。

## 决策与待核实假设
来源仅容器remoteAddr，未实现信任任意转发头；容器代理改写和直连/头剥离证据仍待E06。NFKD/去重音/大小写的保守账号键不是MySQL collation完整复刻（如straße/strasse），来源总窗仍兜底。NAT误伤、分布式低频猜测、内存满暂拒、重启清零、多实例不共享、旧输入体积上限及默认密码须改密生命周期继续待G3处置，没有代用户接受风险。不添加数据库迁移或自动失效存量口令。

## 运行资源与清理
本轮临时实例PID1491、回环54962、/private/tmp/mv-auth-window-n67_9suk已再次核实身份后通过socket关闭；socket与pid文件消失后销毁整个临时datadir/config。清理结果/private/tmp/mv-auth-window-db-cleanup.json。无运行中的本轮应用/数据库/模型进程；未停止其他服务，未访问3306业务库、backups或真实模型。
