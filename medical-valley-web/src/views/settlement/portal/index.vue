<script setup lang="ts">
import {
  ElMessage,
  ElIcon,
  ElTooltip,
} from 'element-plus'

import { ref, computed, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  OfficeBuilding,
  Document,
  Bell,
  ChatDotSquare,
  ArrowRight,
  Warning,
  Clock,
  ChatLineRound,
  CircleCheck,
  QuestionFilled,
} from '@element-plus/icons-vue'
import ChatWidget from '@/components/ai/ChatWidget.vue'
import { useAiChat } from '@/composables/useAiChat'
import { useSettlementPortalData } from '@/composables/useSettlementPortalData'
import { getDictLabel } from '@/services/dict'

const router = useRouter()

// 工作台内嵌对话面板：open 恒为 true（inline 模式忽略该值，仅为满足 model 契约）
const chatOpen = ref(true)
// 待办面板「让助手帮我重新申请」直接驱动内嵌对话
const chat = useAiChat('settlement')
const { activeApply, taskLoading, taskError, taskBusy } = chat
const {
  recentApplications,
  notices,
  applyPending,
  applyProcessing,
  rejectedApply,
  contractExpiring,
  feedbackReplied,
  loadPortalData,
} = useSettlementPortalData()
const refreshPortalData = async () => {
  const failures = await loadPortalData()
  if (failures.length === 0) return
  failures.forEach(failure => console.error(`工作台${failure.section}加载失败`, failure.error))
  const sections = failures.map(failure => failure.section).join('、')
  const allFailed = failures.length === 5
  ElMessage({
    message: allFailed ? `工作台数据加载失败：${sections}` : `工作台部分数据加载失败：${sections}；其余数据已更新`,
    type: allFailed ? 'error' : 'warning',
    plain: true,
  })
}
const materialChecklist = computed(() => [
  { label: '营业执照', category: 'business_license' },
  { label: '法人身份证明', category: 'legal_id' },
  { label: '行业资质（按行业要求）', category: 'industry_qualification' },
].map(item => ({ ...item, count: activeApply.value?.materials.filter(m => m.stored?.category === item.category).length ?? 0 })))
const missingFields = computed(() => {
  const payload = activeApply.value?.payload
  if (!payload) return []
  return [['企业名称', payload.enterpriseName], ['联系人', payload.contactName], ['联系电话', payload.contactPhone]]
    .filter(([, value]) => !value?.trim()).map(([label]) => label)
})
const currentApplication = computed(() => activeApply.value?.applyId ? recentApplications.value.find(a => a.id === activeApply.value?.applyId) : undefined)
watch(chat.taskChange, () => { void refreshPortalData() })

interface QuickAction {
  title: string
  desc: string
  icon: typeof OfficeBuilding
  color: string
  path: string
}

const quickActions: QuickAction[] = [
  { title: '入驻申请', desc: '提交入驻申请', icon: Document, color: 'var(--accent)', path: '/settlement/apply' },
  { title: '我的合同', desc: '查看签署合同', icon: OfficeBuilding, color: 'var(--cyan)', path: '/settlement/contract' },
  { title: '设施报修', desc: '提交设施报修', icon: ChatDotSquare, color: 'var(--orange)', path: '/settlement/repair' },
  { title: '园区公告', desc: '园区公告信息', icon: Bell, color: 'var(--purple)', path: '/settlement/notice' },
]

/** 驳回原因摘要（过长截断，避免撑破待办条目） */
const rejectedReasonSummary = computed(() => {
  const reason = rejectedApply.value?.reason?.trim()
  if (!reason) {
    return '未填写原因'
  }
  return reason.length > 30 ? `${reason.slice(0, 30)}…` : reason
})

interface TodoItem {
  key: string
  icon: typeof Clock
  tone: 'info' | 'danger'
  label: string
  path?: string
  action?: 'assistant-reapply'
  /** 预设问题：存在时展示「问助手」，点击直接发给内嵌对话 */
  question?: string
}

const todoItems = computed<TodoItem[]>(() => {
  const items: TodoItem[] = []
  if (applyPending.value + applyProcessing.value > 0) {
    items.push({
      key: 'apply-reviewing',
      icon: Clock,
      tone: 'info',
      label: `入驻申请审核中（${applyPending.value + applyProcessing.value}）`,
      path: '/settlement/apply',
    })
  }
  if (rejectedApply.value) {
    items.push({
      key: 'apply-rejected',
      icon: Warning,
      tone: 'danger',
      label: `申请${getDictLabel('apply_status', 'rejected')}：${rejectedReasonSummary.value}`,
      action: 'assistant-reapply',
    })
  }
  if (contractExpiring.value > 0) {
    items.push({
      key: 'contract-expiring',
      icon: Clock,
      tone: 'info',
      label: `合同即将到期（${contractExpiring.value}）`,
      path: '/settlement/contract',
      question: '我的合同什么时候到期？',
    })
  }
  if (feedbackReplied.value > 0) {
    items.push({
      key: 'feedback-replied',
      icon: ChatLineRound,
      tone: 'info',
      label: `反馈有新回复（${feedbackReplied.value}）`,
      path: '/settlement/feedback',
      question: '我的反馈有新回复吗？',
    })
  }
  return items
})

const refreshTask = async () => { await chat.reloadApply(); await refreshPortalData() }

const goPage = (path: string) => {
  void router.push(path)
}

/** 待办-驳回重申请：直接把求助转给内嵌园区助手 */
const askAssistantReapply = () => {
  chat.send('我的入驻申请被驳回了，请帮我重新整理并提交入驻申请')
}

/** 待办-问助手：发送该事项对应的预设问题 */
const askTodoAssistant = (question: string) => {
  chat.send(question)
}

onMounted(() => {
  void chat.restoreApply()
  void refreshPortalData()
})
</script>

<template>
  <div class="portal">
    <!-- 头部信息已并入布局顶栏（标题+问候+日期，单一头部），本页直接进入工作台主体 -->
    <!-- 主体：左栏内嵌园区助手对话，右栏待办/快捷操作/公告 -->
    <div class="portal-main">
      <!-- 园区助手工作台（对话状态与抽屉/推挤列共享，互不丢失） -->
      <section class="portal-chat">
        <ChatWidget v-model:open="chatOpen" scope="settlement" inline />
      </section>

      <aside class="portal-side">
        <section class="panel panel--task">
          <div class="panel__header"><h3>当前办理 · 入驻申请</h3><button class="more-btn" :disabled="taskBusy" @click="refreshTask()">刷新进度</button></div>
          <p v-if="taskLoading" class="task-hint">正在恢复办理任务…</p>
          <template v-else-if="activeApply">
            <div class="task-layout">
              <div class="task-content">
                <div class="task-stage">{{ activeApply.status === 'submitted' ? `已提交 · ${currentApplication ? getDictLabel('apply_status', currentApplication.status) : '查看审核进度'}` : '准备信息与材料' }}</div>
                <p v-if="activeApply.status === 'submitted'" class="task-hint">{{ activeApply.applyNo }} · {{ currentApplication ? getDictLabel('apply_status', currentApplication.status) : '进度以申请记录为准' }}</p>
                <p v-else class="task-hint">{{ missingFields.length ? `待补充：${missingFields.join('、')}` : '基本信息已填写，请核对材料后确认提交。' }}</p>
                <p v-if="currentApplication?.reason" class="task-hint">审核备注：{{ currentApplication.reason }}</p>
                <div v-for="item in materialChecklist" :key="item.category" class="task-check"><span>{{ item.label }}</span><strong>{{ item.count ? `已保存 ${item.count} 份` : '待准备 / 待确认是否需要' }}</strong></div>
                <p class="task-hint">材料要求以园区核验为准。企业请按《企业入驻流程指引》准备并提交材料。<el-tooltip content="已保存文件不代表材料合格。" placement="top"><el-icon tabindex="0" aria-label="材料说明"><QuestionFilled /></el-icon></el-tooltip></p>
                <p class="task-hint">{{ activeApply.status === 'submitted' ? (currentApplication?.status === 'rejected' ? '下一步：根据审核备注重新准备申请。' : currentApplication?.status === 'approved' ? '下一步：与园区联系办理合同及入驻手续。' : '下一步：等待审核，可在申请记录查看结果。') : '下一步：在左侧任务卡保存资料、上传材料，再核对并确认提交。' }}</p>
              </div>
              <div class="task-actions">
                <button v-if="activeApply.status === 'editing'" class="task-action task-action--primary" :disabled="taskBusy || chat.streaming.value" @click="chat.continueApply()">继续办理 <el-icon><ArrowRight /></el-icon></button>
                <button v-if="activeApply.status === 'submitted'" class="task-action" @click="goPage('/settlement/apply')">查看申请记录 <el-icon><ArrowRight /></el-icon></button>
                <button v-if="currentApplication?.status === 'rejected'" class="task-action" :disabled="taskBusy || chat.streaming.value" @click="askAssistantReapply">让助手重新准备 <el-icon><ArrowRight /></el-icon></button>
              </div>
            </div>
          </template>
          <template v-else>
            <div class="task-layout task-layout--empty">
              <div class="task-content">
                <p class="task-hint">从资料准备到提交申请，在这里继续办理。</p>
                <div class="task-flow" aria-label="办理步骤"><span>企业信息</span><span>申请材料</span><span>园区审核</span></div>
              </div>
              <div class="task-actions">
                <button class="task-action task-action--primary" :disabled="taskBusy || taskLoading || chat.streaming.value" @click="askTodoAssistant('我想申请入驻园区')">让助手带我申请入驻 <el-icon><ArrowRight /></el-icon></button>
              </div>
            </div>
          </template>
          <p v-if="taskError" class="task-error">{{ taskError }}</p>
        </section>
        <!-- 待办提醒 -->
        <section class="panel panel--todo">
          <div class="panel__header">
            <h3>待办提醒</h3>
          </div>
          <div v-if="todoItems.length === 0" class="todo-empty">
            <el-icon :size="18"><CircleCheck /></el-icon>
            <span>暂无待办事项，一切顺利</span>
          </div>
          <div v-for="item in todoItems" :key="item.key" class="todo-item" :class="`todo-item--${item.tone}`">
            <span class="todo-item__icon">
              <el-icon :size="15"><component :is="item.icon" /></el-icon>
            </span>
            <div class="todo-item__content">
              <p class="todo-item__label">{{ item.label }}</p>
              <div class="todo-item__ops">
                <button
                  v-if="item.question"
                  type="button"
                  class="todo-item__action todo-item__action--ask"
                  @click="askTodoAssistant(item.question)"
                >
                  问助手
                </button>
                <button
                  v-if="item.action === 'assistant-reapply'"
                  type="button"
                  class="todo-item__action"
                  @click="askAssistantReapply"
                >
                  让助手帮我重新申请
                </button>
                <button
                  v-else-if="item.path"
                  type="button"
                  class="todo-item__link"
                  @click="goPage(item.path)"
                >
                  去处理
                  <el-icon :size="12"><ArrowRight /></el-icon>
                </button>
              </div>
            </div>
          </div>
        </section>

        <!-- 快捷操作 -->
        <section class="panel panel--quick">
          <div class="panel__header">
            <h3>快捷操作</h3>
          </div>
          <div class="quick-grid">
            <button
              v-for="action in quickActions"
              :key="action.title"
              class="quick-card"
              @click="goPage(action.path)"
            >
              <div class="quick-card__icon" :style="{ background: action.color }">
                <el-icon :size="18"><component :is="action.icon" /></el-icon>
              </div>
              <div class="quick-card__content">
                <strong>{{ action.title }}</strong>
                <span>{{ action.desc }}</span>
              </div>
            </button>
          </div>
        </section>

        <!-- 最新公告 -->
        <section class="panel panel--notice">
          <div class="panel__header">
            <h3>最新公告</h3>
            <button class="more-btn" @click="goPage('/settlement/notice')">查看全部</button>
          </div>
          <div class="notice-list">
            <div
              v-for="notice in notices"
              :key="notice.title"
              class="notice-item"
            >
              <div class="notice-item__dot"></div>
              <div class="notice-item__content">
                <strong>{{ notice.title }}</strong>
                <span>{{ notice.date }}</span>
              </div>
            </div>
            <div v-if="notices.length === 0" class="notice-empty">暂无公告</div>
          </div>
        </section>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.task-stage { font-size: 17px; font-weight: 600; color: var(--text-primary); margin: 8px 0; }
.task-hint { color: var(--text-secondary); font-size: 12px; line-height: 1.7; }
.task-check { display: flex; justify-content: space-between; gap: 10px; padding: 10px 0; border-bottom: 1px solid var(--border); font-size: 12px; color: var(--text-primary); }
.task-check strong { font-weight: 400; color: var(--text-secondary); }
.task-error { color: var(--danger); font-size: 12px; }
.panel--task { container: task-panel / inline-size; }
.task-layout { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: center; gap: 16px; }
.task-content { min-width: 0; }
.task-content > :first-child { margin-top: 0; }
.task-content > :last-child { margin-bottom: 0; }
.task-actions { display: flex; flex-direction: column; align-items: stretch; gap: 8px; }
.task-action { display: inline-flex; align-items: center; justify-content: center; gap: 8px; min-height: 40px; max-width: 230px; padding: 0 13px; border: 1px solid var(--border); border-radius: 10px; background: var(--bg-secondary); color: var(--text-primary); font: inherit; font-size: 12px; font-weight: 600; white-space: nowrap; cursor: pointer; transition: background .18s ease, border-color .18s ease, color .18s ease; }
.task-action:hover:not(:disabled) { border-color: var(--accent); color: var(--accent); }
.task-action:disabled { opacity: .55; cursor: not-allowed; }
.task-action--primary { border-color: var(--accent); background: var(--accent); color: #fff; }
.task-action--primary:hover:not(:disabled) { background: var(--accent-hover); border-color: var(--accent-hover); color: #fff; }
.task-layout--empty { min-height: 74px; }
.task-flow { display: flex; flex-wrap: wrap; align-items: center; gap: 7px; margin-top: 10px; color: var(--text-muted); font-size: 11px; }
.task-flow span + span::before { content: '›'; margin-right: 7px; color: var(--border-hover); font-size: 14px; }
.portal {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 10px;
  min-height: 0;
  box-sizing: border-box;
}

/* 头部样式已移除：头部信息并入布局顶栏 */

/* 主体两栏：左 2fr 对话 + 右 1fr 待办/快捷/公告 */
.portal-main {
  display: grid;
  grid-template-columns: 2fr 1fr;
  gap: 12px;
  flex: 1;
  min-height: 0;
}

/* 左栏：内嵌对话面板容器 */
.portal-chat {
  display: flex;
  flex-direction: column;
  min-height: 0;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  overflow: hidden;
}

/* 右栏 */
.portal-side {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: var(--border-hover) transparent;
}

.portal-side::-webkit-scrollbar {
  width: 5px;
}

.portal-side::-webkit-scrollbar-thumb {
  background: var(--border-hover);
  border-radius: 3px;
}

.panel {
  padding: 14px 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

@container task-panel (max-width: 460px) {
  .task-layout { grid-template-columns: minmax(0, 1fr); align-items: start; gap: 12px; }
  .task-actions { align-items: flex-start; flex-direction: row; flex-wrap: wrap; }
  .task-action { max-width: 100%; }
}

.panel__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.panel__header h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.more-btn {
  border: none;
  background: transparent;
  color: var(--accent);
  font-size: 12px;
  cursor: pointer;
  padding: 0;
}

.more-btn:hover {
  text-decoration: underline;
}

/* 待办提醒 */
.todo-empty {
  padding: 18px 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  font-size: 12px;
  color: var(--text-muted);
}

.todo-empty .el-icon {
  color: var(--success);
}

/* 面板标题左侧彩色标记：待办=警示橙、快捷=主题蓝、公告=紫，增强分区识别 */
.panel__header h3 {
  display: flex;
  align-items: center;
  gap: 7px;
}

.panel__header h3::before {
  content: '';
  width: 3px;
  height: 12px;
  border-radius: 2px;
  background: var(--accent);
}

.panel--todo .panel__header h3::before {
  background: var(--warning);
}

.panel--notice .panel__header h3::before {
  background: var(--purple);
}

.todo-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 8px;
  background: var(--bg-secondary);
}

.todo-item + .todo-item {
  margin-top: 8px;
}

.todo-item--danger {
  background: var(--danger-bg);
}

.todo-item__icon {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  background: var(--bg-card);
  color: var(--accent);
  border: 1px solid var(--border);
}

.todo-item--danger .todo-item__icon {
  color: var(--danger);
}

.todo-item__content {
  flex: 1;
  min-width: 0;
}

.todo-item__label {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-primary);
  word-break: break-all;
}

.todo-item__link,
.todo-item__action {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  margin-top: 6px;
  border: none;
  padding: 0;
  background: transparent;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.todo-item__link {
  color: var(--accent);
}

.todo-item__action {
  color: var(--danger);
}

.todo-item__ops {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 6px;
}

.todo-item__ops .todo-item__link,
.todo-item__ops .todo-item__action {
  margin-top: 0;
}

.todo-item__action--ask {
  color: var(--accent);
}

.todo-item__link:hover {
  text-decoration: underline;
}

/* 快捷操作（2x2 压缩布局） */
.quick-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px;
}

.quick-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--bg-secondary);
  border: 1px solid var(--border);
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out), border-color var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) var(--ease-out), transform var(--motion-fast) var(--ease-out);
  text-align: left;
}

.quick-card:hover {
  border-color: var(--accent);
  transform: translateY(-2px);
  box-shadow: var(--shadow-md);
}

.quick-card__icon {
  width: 34px;
  height: 34px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  flex-shrink: 0;
}

.quick-card__content {
  flex: 1;
  min-width: 0;
}

.quick-card__content strong {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-primary);
  margin-bottom: 2px;
}

.quick-card__content span {
  font-size: 10px;
  color: var(--text-secondary);
}

/* 公告列表 */
.notice-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.notice-empty {
  padding: 12px 0;
  text-align: center;
  font-size: 12px;
  color: var(--text-muted);
}

.notice-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 6px 0;
  border-bottom: 1px solid var(--border);
}

.notice-item:last-child {
  border-bottom: none;
}

.notice-item__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--accent);
  margin-top: 6px;
  flex-shrink: 0;
}

.notice-item__content {
  flex: 1;
  min-width: 0;
}

.notice-item__content strong {
  display: block;
  font-size: 12px;
  font-weight: 500;
  color: var(--text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-bottom: 2px;
}

.notice-item__content span {
  font-size: 10px;
  color: var(--text-muted);
}

/* 窄屏单列堆叠：对话区保持足够高度 */
@media (max-width: 1200px) {
  .portal-main {
    grid-template-columns: 1fr;
  }

  .portal-chat {
    min-height: 60vh;
  }
}
</style>
