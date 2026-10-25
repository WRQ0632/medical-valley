# 须改密生命周期与管理端自助改密：PR交付与真实CI

2026-10-23。用户授权提交/推送当前开发分支、创建main PR、核对真实MySQL9.7 CI并修复发现的问题。本轮未合并、未部署，不访问业务库/业务备份或真实模型。

## 交付身份

[PR #7](https://github.com/WRQ0632/medical-valley/pull/7)，base main、源codex/post-pr6-local-development，Open/Ready for review，已附加当前任务。fetch核对origin/main仍为e179dad51085d001c40a1cc247f1de8b4a4fd4f9，本地main未改动；推送为普通push，未force/rebase/合并或删除旧分支。

| 提交 | 范围 |
|---|---|
| 971d4d00e73557fea0d64bcabb640d5c51042e39 | 前轮六份合并后整理文档，保持独立身份 |
| 74407af4c4740dcd75506337012c49afeaa41c34 | 须改密生命周期、管理端自助改密、双端页面、迁移与回归，45文件 |
| 328b770fd07dda737de75a9541a929aac87f7bfd | 设计/本地验收/交接文档，15文件 |
| 8ad16faf8bc005e6c7da1906194861a2442eb9aa | 真实CI发现的恢复HTTP夹具修复及4项脚本回归，3文件 |

本页和最终交接收据只更新Markdown；提交后仍须核对该提交的push/PR四检查，不能沿用8ad16fa替代。收据自身SHA不写入自身文件；最终身份和检查由[PR当前提交](https://github.com/WRQ0632/medical-valley/pull/7/commits)及[当前检查](https://github.com/WRQ0632/medical-valley/pull/7/checks)共同核对。

## 首轮CI发现与最小修复

328b770的push run[39812296473](https://github.com/WRQ0632/medical-valley/actions/runs/39812296473)和PR run[39812398379](https://github.com/WRQ0632/medical-valley/actions/runs/39812398379)为首轮运行，不能当成最终通过证据。push完整回归步骤通过，但恢复后HTTP断言“admin formal original matches backup fixture”返回403。

根因：恢复夹具使用bootstrap管理员ID6的旧payload，恢复会话不应清除账号持久须改密状态；脚本直接下载业务原件违反新契约。修复只落在accept_backup_restore.py/accept_restored_api.py：自造恢复账号使用随机临时口令和PBKDF2哈希，私有actors文件0600保存，保留原标记；HTTP先断言旧payload反映持久状态与业务403/PASSWORD_CHANGE_REQUIRED，再真实PUT自助改密、验证旧Token撤销、新密码重登且标记false，随后继续原件/草稿等验收。不以SQL清标记或放宽门禁使CI通过。

新增test_restored_password_lifecycle.py四项回归，覆盖强制流程顺序、缺失状态不得放行、改密后状态必须清除，以及夹具不清标记/凭据私有保存；脚本总45项通过。此修复改变合成演练夹具，未修改真实账号/业务数据。

## 修复源码head的真实CI结果

8ad16fa已核对**四项全部通过**：

| 事件 / run | 前端job | 后端job |
|---|---|---|
| push [39813270382](https://github.com/WRQ0632/medical-valley/actions/runs/39813270382) | [119944955747](https://github.com/WRQ0632/medical-valley/actions/runs/39813270382/job/119944955747)，Success | [119944955040](https://github.com/WRQ0632/medical-valley/actions/runs/39813270382/job/119944955040)，Success，2分25秒 |
| pull_request [39813277644](https://github.com/WRQ0632/medical-valley/actions/runs/39813277644) | [119944981902](https://github.com/WRQ0632/medical-valley/actions/runs/39813277644/job/119944981902)，Success | [119944981671](https://github.com/WRQ0632/medical-valley/actions/runs/39813277644/job/119944981671)，Success |

后端为两个GitHub Actions自有mysql:9.7实例，本轮服务日志实际9.7.4；只使用medical_valley_review_*合成schema、test profile，AI及两种作业开关false。push日志实际读出check_test_results汇总：**309 tests / 0 failures / 0 errors / 0 skipped**；恢复后HTTP摘要**36项通过**。跨实例恢复、服务身份核验、交付件校验/上传、私有演练文件删除与容器停止步骤均完成。

本机无库认证24项、前端136项/构建/只读lint、Python最初41项后补至45项通过。前轮MySQL9.6完整309项及迁移99项仍只属于[11本地验收](11-password-lifecycle-validation.md)；本轮真实9.7结果不靠这些历史数字推导。

## 证据、资源与限制

推送前git diff --check及本地Markdown链接通过；无敏感本地配置、业务备份或真实凭据进入提交。功能和验收说明分提交，原未提交工作保留。新CI只在GitHub临时服务连接数据库，本轮未重启本机应用/数据库，也未访问127.0.0.1:3306/medical_valley、backups或真实模型端点。浏览器仅使用已有GitHub登录，未创建新凭据或OAuth授权；临时日志下载链接不记录或提交。

本地日志/private/tmp/mv-password-delivery-auth-tests.log、mv-password-delivery-web-{tests,build,lint}.log、mv-password-delivery-python-fixed.log；前轮临时MySQL及mock前端已清理，CI私密演练文件与容器也清理。以上临时日志可能被系统移除，关键结论已写入本页。

PR维持Open/Ready for review，不合并main、不部署。存量目标库新增列、正式账号名单、真实浏览器后端全链路、旧版本回退和真实模型均未验收；公开入口仍不得混跑不识别标记的旧应用，清会话不能替代门禁。其他G3事项不因CI通过而关闭。
