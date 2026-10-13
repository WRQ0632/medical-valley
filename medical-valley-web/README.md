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
npx oxlint .
npx eslint .
```

以上为只读检查。`npm run lint` 内置 `--fix` 会修改代码，`npm run format` 会格式化并写入 src 文件。

## 主要入口

- 管理端登录 `/park/login`；AI 设置 `/park/ai-setting`、知识库 `/park/knowledge` 仅 super。
- 企业账号核验 `/park/enterprise-accounts`，super / park 可操作、property 只读。
- 企业端注册与登录 `/settlement/register`、`/settlement/login`。注册不按企业名称自动授权，企业资料页显示核验状态。
- 双端布局挂载 AI 聊天组件，支持 SSE、检索参考资料预览和企业端报修草稿确认。前端显示 429 或超时错误，不自动重试聊天。

菜单和路由显隐用于界面交互，实际授权以服务端校验为准。真实模型联调当前暂缓，mock 不执行真实 RAG。

架构见 [前端架构](../docs/06-frontend-architecture.md)，启动与升级见 [部署配置](../docs/07-deployment-and-configuration.md)，全项目状态见 [根 README](../README.md)。

## 分页回归测试

在本目录运行 `npm test`。测试使用已有 Vue/TypeScript 依赖和 Node 内置测试器，无额外依赖；覆盖 620 条记录分页、远程筛选、旧响应、末页删除与统计错误。双端列表和统计口径见 [分页与统计](../docs/14-server-pagination.md)。
