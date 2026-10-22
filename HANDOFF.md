# 当前任务交接
- 任务 / 更新时间：auth-window-password-pr-ci / 2026-10-22
- 状态：功能改动已提交并推送，PR #6已创建；功能head的真实MySQL9.7及前端push/PR四检查全部通过。本记录与09交付记录另作文档提交，最终文档head检查须在交付时复核；不合并、不部署。
- 工作目录：/Users/wangruiqing/Project/Project_Java/medical-valley
- 分支：codex/post-pr5-local-development。main/origin/main本轮fetch核实为cecb3c41476d2a853a0a79b3b45dec63e2f49c02；功能提交bed3c3f4ff62eb1cd59fcf885fdf444e8e43313d。当前HEAD需git rev-parse核实，不硬编码本记录自身提交SHA。
- PR：https://github.com/WRQ0632/medical-valley/pull/6 ，base main，Open/Ready for review，未合并。

## 目标与完成标准
用户已明确授权提交/推送这轮认证失败窗口与新密码策略、创建PR、核对真实MySQL9.7 CI，失败则修复补回归并更新交接。没有合并/部署授权，继续禁止本地3306业务库、backups及真实模型API。

## 已完成与当前变更
- 56个相关文件统一核对并以bed3c3f提交：事务外窗口预留与有界单实例滚动计数、可信来源候选取容器peer、新密码15～128 code point及弱口令规则、五类设置入口服务强制、四前端表单/429不自动重试及回归。原有Mapper锁序、PasswordHasher、会话撤销SQL不变；旧密码校验/升级兼容、管理员无密码资料编辑语义保留。
- 开始已有八份文档变更全部纳入交付；此前合并后整理记录未丢弃。原始副本/private/tmp/mv-post-pr5-preserve-7gds28z6保留。无敏感配置、业务样本、模型密钥入提交。
- 既有SSH推送当前分支，Chrome已有登录创建PR并实际核对CI；gh和CI连接器未登录/连接，未提取凭据或新增授权。
- docs/reviews/20261021-p0-baseline/09-auth-window-password-pr-ci.md记录PR、功能head、真实run/job和验收范围；README/docs导航及08历史验收入口同步。本记录及09是后续文档提交范围，提交后必须另验最新head四检查，不把功能head结果自动套用。

## 验证证据
- 交付前核心无库22项/0失败/错误/跳过；日志/private/tmp/mv-auth-pr-preflight.log。前轮本地MySQL9.6完整288项、来源解析补测2项、前端121项/build/lint证据保留于08，本轮未重复跑这些本地全套。
- 功能head bed3c3f真实push run39751533211：前端119733031628成功41秒；MySQL9.7后端119733031911成功2分5秒。已展开实际回归日志：288 tests、0 failures/errors/skipped，BUILD SUCCESS，门禁脚本同计数。
- 功能head真实PR run39751832609：前端119734042151与后端119734042327成功，PR显示All checks have passed / 4 successful checks。PR计数日志未单独展开，数字288来自push实际日志，不混淆来源。
- push工作流独立服务身份检查、跨实例备份恢复15秒、后端回归35秒、恢复后HTTP7秒、候选产物生成上传、私密文件清理和Stop containers完成。工作流使用两套mysql:9.7，review合成库，test profile、四DB门禁true、AI/AI mock/作业false，无部署步骤。
- 无CI失败需修复；未放宽阈值/禁用窗口/跳过门禁。git diff --check及相对文档链接检查通过。

## 未完成与下一步
交付门禁：本记录的后续文档提交推送后，重新核对PR当前head及四项真实检查，并在最终答复报告实际head；不能仅沿用上表历史run。核对通过后本轮无剩余实施项，等待用户评审或明确的新指令。即使GitHub显示可合并也不得操作Merge或部署。后续接手先读git status/diff和PR当前提交身份。

## 决策与待核实假设
仍保留代理来源/网络证据、未覆盖collation等价、NAT误伤、分布式低频猜测、内存满暂拒、重启/多实例不共享、旧输入体积上限和须改密生命周期等G3边界；不代用户接受风险。CI通过不等于浏览器全流程、真实模型或目标环境部署验收。

## 运行资源与清理
本轮无新增本地数据库/应用/模型进程；前轮9.6临时54962实例和datadir已销毁。浏览器留在本任务PR/CI页面；CI临时服务及私密演练文件由工作流清理完成。不停止用户其他服务、不访问业务库/备份、不调用真实模型。私有日志保留/tmp，不上传凭据。
