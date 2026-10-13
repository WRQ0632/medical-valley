<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'
import MarkdownIt from 'markdown-it'
import {
  ChatDotRound,
  Close,
  Delete,
  Promotion,
  Service,
  Tools,
  User,
  VideoPause,
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { streamChat, type AiScope, type RepairConfirmPayload, type KnowledgeSource } from '@/services/ai'
import { getKnowledgeSource, type SourcePreview } from '@/services/knowledge'
import { getDictLabel } from '@/services/dict'
import { submitSettlementRepair } from '@/services/settlement'

const props = defineProps<{
  scope: AiScope
  /** true 时面板作为布局右侧列（推挤主内容），false 时为盖在页面上的抽屉 */
  docked?: boolean
}>()

/** 报修确认卡片状态 */
interface RepairCardState {
  requestId: string
  payload: RepairConfirmPayload                    // 卡片展示的报修信息
  status: 'pending' | 'submitting' | 'submitted' | 'cancelled'  // 待确认 | 提交中 | 已提交 | 已取消
  repairNo?: string                                // 提交成功后的工单号（接口返回时）
  error?: string                                   // 提交失败原因（卡片保持可重试）
}

/** 聊天消息结构 */
interface ChatMessage {
  role: 'user' | 'assistant' | 'system' | 'repair-card'  // 用户 | AI | 系统提示（错误）| 报修确认卡片
  content: string
  card?: RepairCardState
  sources?: KnowledgeSource[]
}

// Markdown 渲染器：html: false 防止 XSS（原始 HTML 一律转义），linkify 自动识别链接
const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
})

const renderMarkdown = (content: string) => md.render(content)

// 抽屉开关由父级（布局顶栏/侧边栏入口）控制
const open = defineModel<boolean>('open', { required: true })
const input = ref('')
const messages = ref<ChatMessage[]>([])
const streaming = ref(false)
const sessionId = ref<string | null>(null)
const listRef = ref<HTMLElement | null>(null)
const sourceVisible = ref(false)
const sourceLoading = ref(false)
const sourcePreview = ref<SourcePreview | null>(null)
const sourceError = ref('')
let sourceRequest = 0
const showSource = async (source: KnowledgeSource) => {
  const current = ++sourceRequest
  sourceVisible.value = true
  sourceLoading.value = true
  sourcePreview.value = null
  sourceError.value = ''
  try {
    const result = await getKnowledgeSource(source, props.scope)
    if (current === sourceRequest) sourcePreview.value = result
  } catch (error) {
    if (current === sourceRequest) sourceError.value = error instanceof Error ? error.message : '资料读取失败'
  } finally { if (current === sourceRequest) sourceLoading.value = false }
}

/** 空状态示例问题：点击直接发送（示例之外不写死任何数据） */
const exampleQuestions = props.scope === 'park'
  ? ['未来 30 天有哪些合同到期？', '还有多少报修没处理？', '车位还剩多少？']
  : ['我们的合同什么时候到期？', '我报的修现在谁在处理？', '入驻需要准备哪些材料？']

/** 点击示例问题直接发送 */
const askExample = (question: string) => {
  if (streaming.value) {
    return
  }
  input.value = question
  send()
}

/** 报修卡片字段缺失判断（缺失字段在卡片上橙色标出） */
const isBlank = (value?: string) => !value || !value.trim()

/** 关闭抽屉 */
const close = () => {
  open.value = false
}

// 打开抽屉时滚动到最新消息
watch(open, (value) => {
  if (value) {
    void scrollToBottom()
  }
})
// 本轮流式期间收到的待确认报修（confirm 可能与 delta 交错，先存起来，done 后再展示卡片）
let pendingRepair: RepairConfirmPayload | null = null

let abortController: AbortController | null = null

/** 滚动消息列表到底部 */
const scrollToBottom = async () => {
  await nextTick()
  const el = listRef.value
  if (el) {
    el.scrollTop = el.scrollHeight
  }
}

/** 发送消息（回车触发，发送中禁发） */
const send = () => {
  const text = input.value.trim()
  if (!text || streaming.value) {
    return
  }
  input.value = ''
  pendingRepair = null
  messages.value.push({ role: 'user', content: text })
  // 占位一条 AI 消息，流式追加
  messages.value.push({ role: 'assistant', content: '' })
  streaming.value = true
  void scrollToBottom()

  abortController = new AbortController()
  const assistantMessage = messages.value[messages.value.length - 1]!

  streamChat(
    text,
    sessionId.value,
    {
      onSources: (sources) => {
        assistantMessage.sources = sources
        void scrollToBottom()
      },
      onDelta: (content) => {
        assistantMessage.content += content
        void scrollToBottom()
      },
      onDone: (newSessionId) => {
        sessionId.value = newSessionId
        // 流结束后才把本轮收到的报修确认卡片追加到消息列表
        if (pendingRepair) {
          messages.value.push({
            role: 'repair-card',
            content: '',
            card: { payload: pendingRepair, status: 'pending', requestId: crypto.randomUUID() },
          })
          pendingRepair = null
          void scrollToBottom()
        }
      },
      onError: (message) => {
        // 服务端 error 事件：占位气泡仍为空则移除；已流出部分内容（如超时前已吐字、
        // 全文流完但保存失败）时保留气泡，另追加系统提示（对齐下方 .catch 网络错误分支）
        if (!assistantMessage.content) {
          messages.value.pop()
        }
        messages.value.push({ role: 'system', content: message })
        void scrollToBottom()
      },
      onConfirm: (action, payload) => {
        // 报修确认卡片仅企业端展示；park 端收到 confirm 直接忽略
        if (props.scope === 'settlement' && action === 'repair:create') {
          pendingRepair = payload
        }
      },
    },
    props.scope,
    abortController.signal,
  )
    .catch((error: unknown) => {
      if (error instanceof DOMException && error.name === 'AbortError') {
        // 用户主动停止，保留已收到的部分内容
        return
      }
      // 网络/HTTP 错误：移除空的占位气泡，提示系统消息
      if (!assistantMessage.content) {
        messages.value.pop()
      }
      messages.value.push({
        role: 'system',
        content: error instanceof Error ? error.message : '网络异常，请稍后重试',
      })
    })
    .finally(() => {
      streaming.value = false
      abortController = null
      // 中途停止/异常时未展示的待确认报修直接丢弃，避免带入下一轮
      pendingRepair = null
      void scrollToBottom()
    })
}

/** 输入框键盘事件：Enter 发送，Shift+Enter 换行，IME 组合输入中不触发 */
const handleKeydown = (event: KeyboardEvent) => {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
    event.preventDefault()
    send()
  }
}

/** 中途停止当前流式输出 */
const stopStreaming = () => {
  abortController?.abort()
}

/** 开启新对话：清空消息与会话上下文 */
const resetChat = () => {
  abortController?.abort()
  pendingRepair = null
  messages.value = []
  sessionId.value = null
  input.value = ''
}

/** 报修类型 code 转中文标签（字典 repair_type） */
const repairTypeLabel = (code: string) => getDictLabel('repair_type', code)

/** 确认提交报修（走现有企业端报修接口；失败保持 pending 可重试） */
const confirmRepair = async (card: RepairCardState) => {
  if (card.status !== 'pending') {
    return
  }
  card.status = 'submitting'
  card.error = undefined
  try {
    const item = await submitSettlementRepair({
      requestId: card.requestId,
      repairType: card.payload.repairType,
      content: card.payload.content,
      reporter: card.payload.reporter,
      phone: card.payload.phone,
    })
    card.status = 'submitted'
    card.repairNo = item.repairNo
    messages.value.push({
      role: 'system',
      content: item.repairNo ? `报修已提交，工单号 ${item.repairNo}` : '报修已提交',
    })
  } catch (error) {
    console.error(error)
    card.status = 'pending'
    card.error = error instanceof Error ? error.message : '提交失败，请重试'
    ElMessage({ message: card.error, type: 'error', plain: true })
  } finally {
    void scrollToBottom()
  }
}

/** 取消报修（卡片一次性，取消后按钮禁用） */
const cancelRepair = (card: RepairCardState) => {
  if (card.status !== 'pending') {
    return
  }
  card.status = 'cancelled'
}
</script>

<template>
  <div class="chat-widget">
    <!-- 遮罩：仅抽屉模式（非推挤列）显示，点击空白处关闭 -->
    <transition name="chat-mask">
      <div v-if="open && !docked" class="chat-widget__mask" @click="close"></div>
    </transition>

    <!-- 对话面板：docked 时作为布局右侧列，否则为右侧抽屉 -->
    <transition :name="docked ? '' : 'chat-drawer'">
      <div v-if="open" class="chat-widget__panel" :class="{ 'chat-widget__panel--docked': docked }">
        <!-- 头部 -->
        <header class="chat-widget__header">
          <div class="chat-widget__title">
            <span class="chat-widget__title-icon">✦</span>
            <div class="chat-widget__title-text">
              <strong>园区助手</strong>
              <span>{{ scope === 'park' ? '园区运营助手' : '园区智能客服' }}</span>
            </div>
          </div>
          <div class="chat-widget__header-actions">
            <button type="button" class="chat-widget__icon-btn" title="新对话" @click="resetChat">
              <el-icon :size="15"><Delete /></el-icon>
            </button>
            <button type="button" class="chat-widget__icon-btn" title="关闭" @click="close">
              <el-icon :size="15"><Close /></el-icon>
            </button>
          </div>
        </header>

        <!-- 消息列表 -->
        <div ref="listRef" class="chat-widget__messages">
          <div v-if="messages.length === 0" class="chat-widget__empty">
            <el-icon :size="36"><ChatDotRound /></el-icon>
            <p>可以问我园区数据、政策和报修</p>
            <div class="chat-widget__examples">
              <button
                v-for="question in exampleQuestions"
                :key="question"
                type="button"
                class="chat-widget__example"
                @click="askExample(question)"
              >
                {{ question }}
              </button>
            </div>
          </div>

          <div
            v-for="(message, index) in messages"
            :key="index"
            class="chat-message"
            :class="`chat-message--${message.role}`"
          >
            <template v-if="message.role === 'system'">
              <div class="chat-message__system">{{ message.content }}</div>
            </template>
            <!-- 报修确认卡片（仅企业端） -->
            <template v-else-if="message.role === 'repair-card' && message.card">
              <div class="repair-card" :class="`repair-card--${message.card.status}`">
                <div class="repair-card__header">
                  <span class="repair-card__icon">
                    <el-icon :size="14"><Tools /></el-icon>
                  </span>
                  <strong>报修确认</strong>
                  <span v-if="message.card.status === 'submitted'" class="repair-card__badge repair-card__badge--submitted">
                    已提交{{ message.card.repairNo ? `，工单号 ${message.card.repairNo}` : '' }}
                  </span>
                  <span v-else-if="message.card.status === 'cancelled'" class="repair-card__badge repair-card__badge--cancelled">
                    已取消
                  </span>
                </div>
                <dl class="repair-card__body">
                  <div class="repair-card__row">
                    <dt>类型</dt>
                    <dd v-if="isBlank(message.card.payload.repairType)" class="repair-card__missing">待补充</dd>
                    <dd v-else>{{ repairTypeLabel(message.card.payload.repairType) }}</dd>
                  </div>
                  <div class="repair-card__row">
                    <dt>内容</dt>
                    <dd v-if="isBlank(message.card.payload.content)" class="repair-card__missing">待补充</dd>
                    <dd v-else>{{ message.card.payload.content }}</dd>
                  </div>
                  <div v-if="message.card.payload.location" class="repair-card__row">
                    <dt>位置</dt>
                    <dd>{{ message.card.payload.location }}</dd>
                  </div>
                  <div class="repair-card__row">
                    <dt>联系人</dt>
                    <dd v-if="isBlank(message.card.payload.reporter)" class="repair-card__missing">待补充</dd>
                    <dd v-else>{{ message.card.payload.reporter }}</dd>
                  </div>
                  <div class="repair-card__row">
                    <dt>电话</dt>
                    <dd v-if="isBlank(message.card.payload.phone)" class="repair-card__missing">待补充</dd>
                    <dd v-else>{{ message.card.payload.phone }}</dd>
                  </div>
                </dl>
                <p v-if="message.card.error" class="repair-card__error">{{ message.card.error }}</p>
                <div v-if="message.card.status === 'pending' || message.card.status === 'submitting'" class="repair-card__actions">
                  <button
                    type="button"
                    class="repair-card__btn repair-card__btn--primary"
                    :disabled="message.card.status === 'submitting'"
                    @click="confirmRepair(message.card!)"
                  >
                    {{ message.card.status === 'submitting' ? '提交中...' : '确认提交' }}
                  </button>
                  <button
                    type="button"
                    class="repair-card__btn"
                    :disabled="message.card.status === 'submitting'"
                    @click="cancelRepair(message.card!)"
                  >
                    取消
                  </button>
                </div>
              </div>
            </template>
            <template v-else>
              <span class="chat-message__avatar">
                <el-icon :size="14">
                  <User v-if="message.role === 'user'" />
                  <Service v-else />
                </el-icon>
              </span>
              <div class="chat-message__bubble">
                <!-- AI 回复按 Markdown 渲染（markdown-it html:false，原始 HTML 被转义防 XSS） -->
                <div
                  v-if="message.role === 'assistant'"
                  class="chat-message__markdown"
                  v-html="renderMarkdown(message.content)"
                ></div>
                <div v-if="message.role === 'assistant' && message.sources?.length" class="knowledge-sources">
                  <span>检索参考资料</span>
                  <button v-for="(source, sourceIndex) in message.sources" :key="sourceIndex" type="button" @click="showSource(source)">
                    {{ source.title }} · {{ source.version }} · {{ source.location }}
                  </button>
                </div>
                <span v-else>{{ message.content }}</span>
                <span
                  v-if="message.role === 'assistant' && streaming && index === messages.length - 1"
                  class="chat-message__cursor"
                ></span>
              </div>
            </template>
          </div>
        </div>

        <!-- 输入区：输入框与发送按钮合成一个整体输入条 -->
        <footer class="chat-widget__footer">
          <div class="chat-widget__composer">
            <textarea
              v-model="input"
              class="chat-widget__input"
              rows="2"
              placeholder="输入问题，Enter 发送，Shift+Enter 换行"
              @keydown="handleKeydown"
            ></textarea>
            <button
              v-if="streaming"
              type="button"
              class="chat-widget__send chat-widget__send--stop"
              title="停止生成"
              @click="stopStreaming"
            >
              <el-icon :size="15"><VideoPause /></el-icon>
            </button>
            <button
              v-else
              type="button"
              class="chat-widget__send"
              title="发送"
              :disabled="!input.trim()"
              @click="send"
            >
              <el-icon :size="15"><Promotion /></el-icon>
            </button>
          </div>
        </footer>
      </div>
    </transition>
  </div>
  <el-dialog v-model="sourceVisible" title="参考资料" width="min(800px, 92vw)" append-to-body>
    <div v-loading="sourceLoading" class="knowledge-source-preview">
      <p v-if="sourceError">{{ sourceError }}</p>
      <template v-if="sourcePreview">
        <h2>{{ sourcePreview.title }}</h2>
        <p>版本：{{ sourcePreview.version }}</p>
        <section v-for="(section, index) in sourcePreview.sections" :key="index"><h3>{{ section.location }}</h3><pre>{{ section.text }}</pre></section>
      </template>
    </div>
  </el-dialog>
</template>
<style scoped>
.knowledge-sources { display: flex; flex-direction: column; gap: 7px; margin-top: 12px; padding-top: 10px; border-top: 1px solid var(--border-color, #e6eaf0); font-size: 12px; }
.knowledge-sources > span { opacity: .65; }
.knowledge-sources button { text-align: left; border: 0; padding: 3px 0; cursor: pointer; background: transparent; color: var(--accent, #3b82f6); font: inherit; }
.knowledge-source-preview { min-height: 100px; max-height: 65vh; overflow-y: auto; }
.knowledge-source-preview h3 { font-size: 14px; }
.knowledge-source-preview pre { font-family: inherit; font-size: 14px; line-height: 1.8; white-space: pre-wrap; overflow-wrap: anywhere; }
/* 遮罩 */
.chat-widget__mask {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.2);
  z-index: 1998;
}

.chat-mask-enter-active,
.chat-mask-leave-active {
  transition: opacity 0.25s var(--ease-out);
}

.chat-mask-enter-from,
.chat-mask-leave-to {
  opacity: 0;
}

/* 右侧浮动卡片式对话面板：三边留白 + 圆角 + 实色背景，与系统卡片语言一致 */
.chat-widget__panel {
  position: fixed;
  top: 12px;
  right: 12px;
  bottom: 12px;
  width: min(480px, calc(100vw - 24px));
  display: flex;
  flex-direction: column;
  background: var(--bg-primary);
  border: 1px solid var(--border);
  border-radius: 16px;
  box-shadow: var(--shadow-lg);
  overflow: hidden;
  z-index: 1999;
}

/* 推挤列模式：静态占位 480px 宽、全高，显隐与宽度动画由布局列容器控制 */
.chat-widget__panel--docked {
  position: static;
  width: 480px;
  height: 100%;
  border: none;
  border-left: 1px solid var(--border);
  border-radius: 0;
  box-shadow: none;
}

/* 手机宽度：面板全屏 */
@media (max-width: 768px) {
  .chat-widget__panel:not(.chat-widget__panel--docked) {
    top: 0;
    right: 0;
    bottom: 0;
    width: 100vw;
    border-radius: 0;
  }
}

.chat-drawer-enter-active,
.chat-drawer-leave-active {
  transition: transform 0.25s var(--ease-out);
}

.chat-drawer-enter-from,
.chat-drawer-leave-to {
  transform: translateX(calc(100% + 12px));
}

/* 头部 */
.chat-widget__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid var(--border);
  flex-shrink: 0;
}

.chat-widget__title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.chat-widget__title-icon {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  font-size: 15px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.chat-widget__title-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.chat-widget__title-text strong {
  font-size: 13px;
  font-weight: 700;
  color: var(--text-primary);
  line-height: 1.2;
}

.chat-widget__title-text span {
  font-size: 10px;
  color: var(--text-muted);
  line-height: 1.2;
}

.chat-widget__header-actions {
  display: flex;
  gap: 4px;
  flex-shrink: 0;
}

.chat-widget__icon-btn {
  width: 26px;
  height: 26px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--text-secondary);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s var(--ease-out);
}

.chat-widget__icon-btn:hover {
  background: var(--sidebar-hover);
  color: var(--text-primary);
}

/* 消息列表 */
.chat-widget__messages {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  scrollbar-width: thin;
  scrollbar-color: var(--border-hover) transparent;
}

.chat-widget__messages::-webkit-scrollbar {
  width: 5px;
}

.chat-widget__messages::-webkit-scrollbar-thumb {
  background: var(--border-hover);
  border-radius: 3px;
}

.chat-widget__empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  color: var(--text-muted);
}

.chat-widget__empty p {
  margin: 0;
  font-size: 12px;
}

/* 空状态示例问题 */
.chat-widget__examples {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 8px;
  width: 100%;
  max-width: 320px;
}

.chat-widget__example {
  padding: 8px 14px;
  border: 1px solid var(--border);
  border-radius: 999px;
  background: var(--bg-secondary);
  color: var(--text-secondary);
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.chat-widget__example:hover {
  border-color: var(--accent);
  color: var(--accent);
  background: var(--accent-soft);
}

/* 消息气泡 */
.chat-message {
  display: flex;
  align-items: flex-start;
  gap: 8px;
}

.chat-message--user {
  flex-direction: row-reverse;
}

.chat-message__avatar {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  background: var(--bg-secondary);
  color: var(--text-secondary);
  border: 1px solid var(--border);
}

.chat-message--user .chat-message__avatar {
  background: var(--accent-soft);
  color: var(--accent);
  border-color: transparent;
}

.chat-message__bubble {
  max-width: 78%;
  padding: 8px 11px;
  border-radius: 12px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--text-primary);
  background: var(--bg-secondary);
  border: 1px solid var(--border);
  word-break: break-word;
  white-space: pre-wrap;
}

.chat-message--assistant .chat-message__bubble {
  border-top-left-radius: 4px;
}

.chat-message--user .chat-message__bubble {
  border-top-right-radius: 4px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  border-color: transparent;
}

.chat-message--system {
  justify-content: center;
}

.chat-message__system {
  max-width: 90%;
  padding: 5px 12px;
  border-radius: 20px;
  font-size: 11px;
  color: var(--warning);
  background: var(--warning-bg);
  text-align: center;
}

/* 报修确认卡片 */
.chat-message--repair-card {
  display: block;
}

.repair-card {
  width: 88%;
  margin: 0 auto;
  border: 1px solid var(--border);
  border-radius: 12px;
  background: #fff;
  overflow: hidden;
  transition: opacity 0.2s var(--ease-out);
}

[data-theme="dark"] .repair-card {
  background: var(--bg-card);
}

.repair-card__missing {
  color: var(--orange);
  font-weight: 600;
}

.repair-card--cancelled {
  opacity: 0.55;
}

.repair-card__header {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 9px 12px;
  border-bottom: 1px solid var(--border);
}

.repair-card__header strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
  flex: 1;
}

.repair-card__icon {
  width: 24px;
  height: 24px;
  border-radius: 7px;
  background: var(--warning-bg);
  color: var(--warning);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.repair-card__badge {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 20px;
}

.repair-card__badge--submitted {
  color: var(--success);
  background: var(--success-bg);
}

.repair-card__badge--cancelled {
  color: var(--text-muted);
  background: var(--bg-secondary);
}

.repair-card__body {
  margin: 0;
  padding: 8px 12px;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.repair-card__row {
  display: flex;
  gap: 10px;
  font-size: 12px;
  line-height: 1.5;
}

.repair-card__row dt {
  width: 40px;
  flex-shrink: 0;
  color: var(--text-muted);
}

.repair-card__row dd {
  margin: 0;
  color: var(--text-primary);
  word-break: break-word;
  white-space: pre-wrap;
}

.repair-card__error {
  margin: 0;
  padding: 0 12px 6px;
  font-size: 11px;
  color: var(--danger);
}

.repair-card__actions {
  display: flex;
  gap: 8px;
  padding: 4px 12px 11px;
}

.repair-card__btn {
  flex: 1;
  height: 30px;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-secondary);
  background: var(--bg-secondary);
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.repair-card__btn:hover:not(:disabled) {
  border-color: var(--accent);
  color: var(--accent);
}

.repair-card__btn--primary {
  border: none;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
}

.repair-card__btn--primary:hover:not(:disabled) {
  color: #fff;
  box-shadow: 0 3px 10px rgba(59, 130, 246, 0.3);
}

.repair-card__btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 打字机光标 */
.chat-message__cursor {
  display: inline-block;
  width: 7px;
  height: 14px;
  margin-left: 2px;
  vertical-align: -2px;
  background: var(--accent);
  border-radius: 1px;
  animation: chat-blink 0.9s step-end infinite;
}

@keyframes chat-blink {
  50% {
    opacity: 0;
  }
}

/* AI 气泡内的 Markdown 排版 */
.chat-message__markdown {
  white-space: normal;
}

.chat-message__markdown :deep(p) {
  margin: 0 0 8px;
}

.chat-message__markdown :deep(p:last-child) {
  margin-bottom: 0;
}

.chat-message__markdown :deep(ul),
.chat-message__markdown :deep(ol) {
  margin: 4px 0;
  padding-left: 18px;
}

.chat-message__markdown :deep(code) {
  padding: 1px 5px;
  border-radius: 4px;
  font-size: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
}

.chat-message__markdown :deep(pre) {
  margin: 6px 0;
  padding: 8px 10px;
  border-radius: 8px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  overflow-x: auto;
}

.chat-message__markdown :deep(pre code) {
  padding: 0;
  border: none;
  background: transparent;
}

.chat-message__markdown :deep(a) {
  color: var(--accent);
}

.chat-message__markdown :deep(table) {
  border-collapse: collapse;
  margin: 6px 0;
  font-size: 12px;
}

.chat-message__markdown :deep(th),
.chat-message__markdown :deep(td) {
  padding: 4px 8px;
  border: 1px solid var(--border);
}

/* 输入区：整体输入条（输入框无边框内嵌，发送按钮圆形收进条内） */
.chat-widget__footer {
  padding: 10px 12px;
  border-top: 1px solid var(--border);
  flex-shrink: 0;
}

.chat-widget__composer {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  padding: 8px 8px 8px 12px;
  border: 1px solid var(--border);
  border-radius: 14px;
  background: var(--bg-secondary);
  transition: border-color 0.2s var(--ease-out), box-shadow 0.2s var(--ease-out);
}

.chat-widget__composer:focus-within {
  border-color: var(--accent);
  box-shadow: 0 0 0 2px var(--accent-soft);
}

.chat-widget__input {
  flex: 1;
  resize: none;
  border: none;
  padding: 4px 0;
  font-size: 13px;
  line-height: 1.5;
  font-family: inherit;
  color: var(--text-primary);
  background: transparent;
  outline: none;
  box-sizing: border-box;
}

.chat-widget__input::placeholder {
  color: var(--text-muted);
}

.chat-widget__send {
  width: 32px;
  height: 32px;
  border: none;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: opacity 0.2s var(--ease-out), transform 0.2s var(--ease-out);
}

.chat-widget__send:hover:not(:disabled) {
  transform: scale(1.08);
}

.chat-widget__send:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.chat-widget__send--stop {
  background: var(--danger);
}
</style>
