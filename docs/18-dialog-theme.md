# 弹窗样式约定

本轮覆盖管理端、企业端 22 处 `el-dialog` 声明（通用详情会在多个页面复用）、`ElMessageBox` 确认/审批输入框和申请详情抽屉。只调整视觉与布局，不改变业务回调、验证、权限或状态。

## 统一规则

- 样式集中在 `medical-valley-web/src/styles/element-theme.css`，不再只给助手配置弹窗单独覆盖。
- 主标题 18px、内容标题 16px、正文/输入 13px、字段标签与说明 12px；统一圆角、边框、主题颜色和按钮尺寸。
- 使用不透底的亮/暗背景。默认按钮、主按钮、危险按钮与文字链接保留各自语义；主按钮样式不覆盖文字链接。
- 保留各业务宽度；弹窗居中并传送到 body，最大宽高受视口限制，正文滚动，标题与底部操作保留。
- 长业务表单使用 `dialog-form-grid` 两列布局，正文/标题占整行，窄屏回到单列；数字直接输入，隐藏加减按钮并保留原有范围和禁用规则。公告编写/编辑不展示浏览次数，列表及详情保留。
- 表单标签放在上方；文件选择按钮使用同一控件样式；窄视口的资料分类/版本行变为单列。
- 资料预览由弹窗正文滚动，移除内部重复滚动容器。抽屉维持侧向布局，仅同步字体、控件与主题。
- 新弹窗采用 `<el-dialog align-center append-to-body>` 与 `<el-form label-position="top">`；提交时禁止关闭的既有策略原样保留。

## 弹窗位置

| 源文件 | 标题或标题表达式 |
|---|---|
| `medical-valley-web/src/components/ai/ChatWidget.vue` | `参考资料` |
| `medical-valley-web/src/components/common/DetailDialog.vue` | `title` |
| `medical-valley-web/src/views/park/admin/index.vue` | `editingId === null ? '添加账号' : '编辑账号'` |
| `medical-valley-web/src/views/park/ai-setting/index.vue` | `editingId === null ? '添加配置' : '编辑配置'` |
| `medical-valley-web/src/views/park/apply/index.vue` | `dialogMode === 'create' ? '添加申请' : '编辑申请'` |
| `medical-valley-web/src/views/park/contract/index.vue` | `dialogMode === 'create' ? '添加合同' : dialogMode === 'edit' ? '编辑合同' : '合同详情'` |
| `medical-valley-web/src/views/park/enterprise/index.vue` | `dialogMode === 'create' ? '添加企业' : dialogMode === 'edit' ? '编辑企业' : '企业详情'` |
| `medical-valley-web/src/views/park/enterprise-accounts/index.vue` | `mode === 'verify' ? '核验授权' : '撤销核验'` |
| `medical-valley-web/src/views/park/enterprise-accounts/index.vue` | ``核验记录 · ${auditAccount?.account ?? ''}`` |
| `medical-valley-web/src/views/park/enterprise-accounts/index.vue` | ``重置密码 · ${passwordAccount?.account ?? ''}`` |
| `medical-valley-web/src/views/park/feedback/index.vue` | `editingId === null ? '添加反馈' : '处理反馈'` |
| `medical-valley-web/src/views/park/knowledge/index.vue` | `editingId === null ? '上传资料' : '编辑资料'` |
| `medical-valley-web/src/views/park/knowledge/index.vue` | `内容预览` |
| `medical-valley-web/src/views/park/notice/index.vue` | `editingId === null ? '编写公告' : '编辑公告'` |
| `medical-valley-web/src/views/park/parking/index.vue` | `selectedSpace?.spaceNo + ' 车位详情'` |
| `medical-valley-web/src/views/park/parking/index.vue` | `isEditMode ? '编辑车位' : '添加车位'` |
| `medical-valley-web/src/views/park/parking/index.vue` | `批量关联` |
| `medical-valley-web/src/views/park/repair/index.vue` | `dialogMode === 'create' ? '添加报修' : '编辑报修'` |
| `medical-valley-web/src/views/park/space/index.vue` | `dialogMode === 'create' ? '添加场地' : '编辑场地'` |
| `medical-valley-web/src/views/settlement/apply/index.vue` | `提交入驻申请` |
| `medical-valley-web/src/views/settlement/feedback/index.vue` | `提交反馈` |
| `medical-valley-web/src/views/settlement/repair/index.vue` | `提交报修` |

确认框入口位于各业务页的 `ElMessageBox.confirm/prompt` 和 `utils/exportConfirmation.ts`，自动继承共享主题；申请详情抽屉位于 `views/park/apply/index.vue`。

## 验证范围

历史样式冒烟记录：浏览器曾使用虚构账号和本地 mock 查看代表性的上传、业务表单、资料预览、确认框及深色主题；未上传真实文件、发布资料、写入数据库或调用模型，具体日期未记录。2026-10-15 收尾只实看了双端登录页，未重新检查这些业务弹窗；共享样式覆盖全部声明不等于逐页业务流程验收。
