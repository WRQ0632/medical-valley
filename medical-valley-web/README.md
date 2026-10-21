# medical-valley-web

园区管理平台 Vue 3 + TypeScript 前端，包含 `/park/**` 管理端与 `/settlement/**` 企业端。依赖版本与脚本以 `package.json`、锁文件为准，Node 要求 `^20.19.0 || >=22.12.0`。

## 启动与构建

在本目录执行：

```bash
npm ci
npm run dev
npm run build
npm run preview
```

开发默认地址 `http://localhost:5173`，构建输出 `dist/`。`build` 同时执行 vue-tsc 类型检查和 Vite 构建。复制 `.env.example` 并配置 `VITE_API_BASE_URL`，默认后端地址为 `http://localhost:8080`；该配置在构建时写入，生产部署需重新构建。当前无 Vite API 代理。

## 代码检查

```bash
npm run type-check
npm run lint
```

`npm run lint` / `npm run lint:check` 只检查，不改写源码；需要自动修复时显式运行 `npm run lint:fix`。`npm run format` 会格式化并写入 `src/`。

## 主要入口

- 管理端登录 `/park/login`；AI 设置 `/park/ai-setting`、知识库 `/park/knowledge` 仅 super。
- 企业账号核验 `/park/enterprise-accounts`，super / park 可操作、property 只读。
- 企业端注册与登录 `/settlement/register`、`/settlement/login`。注册不按企业名称自动授权，企业资料页显示核验状态。
- 双端布局挂载 AI 聊天组件，支持 SSE、检索参考资料预览和企业端报修草稿确认、双端处理轨迹与实际时效展示；企业工作台还支持保存申请任务与材料并确认提交。聊天问答仍依赖模型或 mock，真实模型/RAG 质量和申请办理的目标环境浏览器流程尚未验收。前端显示 429 或超时错误，不自动重试聊天。

菜单和路由显隐用于界面交互，实际授权以服务端校验为准。真实模型联调当前暂缓，mock 不执行真实 RAG。

架构见 [前端架构](../docs/06-frontend-architecture.md)，启动与升级见 [部署配置](../docs/07-deployment-and-configuration.md)，全项目状态见 [根 README](../README.md)。

## 列表、统计与处理记录

`useServerList`只维护当前页，首次加载由页面调用`reload`；全量状态统计由`useListSummary`独立读取。两者使用请求序号丢弃旧响应，不代表取消底层HTTP。统计失败保留上次成功值，页面应同时显示错误；账号切换仍需各调用点的身份快照保护。报修详情共用`RepairHistoryDialog`，关闭/切换工单使旧回调失效；真实时效的零分钟有效，未知值显示“未记录”，不能把缺失值当0。

## 分页回归测试

在本目录运行 `npm test`。测试使用已有 Vue/TypeScript 依赖和 Node 内置测试器，无额外依赖；包括超过 500 条记录分页、远程筛选、旧响应、末页删除、统计错误、申请任务与会话行为。具体测试数以当前执行结果为准；分页与统计口径见 [分页与统计](../docs/14-server-pagination.md)，当前目标环境状态见 [项目说明](../README.md)。
