<script setup lang="ts">
import { nextTick, ref } from 'vue'
import MarkdownIt from 'markdown-it'
import {
  ChatDotRound,
  Close,
  Delete,
  Promotion,
  Service,
  User,
  VideoPause,
} from '@element-plus/icons-vue'
import { streamChat, type AiScope } from '@/services/ai'

const props = defineProps<{
  scope: AiScope
}>()

/** 聊天消息结构 */
interface ChatMessage {
  role: 'user' | 'assistant' | 'system'  // 用户 | AI | 系统提示（错误）
  content: string
}

// Markdown 渲染器：html: false 防止 XSS（原始 HTML 一律转义），linkify 自动识别链接
const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
})

const renderMarkdown = (content: string) => md.render(content)

const open = ref(false)
const input = ref('')
const messages = ref<ChatMessage[]>([])
const streaming = ref(false)
const sessionId = ref<string | null>(null)
const listRef = ref<HTMLElement | null>(null)

let abortController: AbortController | null = null

/** 滚动消息列表到底部 */
const scrollToBottom = async () => {
  await nextTick()
  const el = listRef.value
  if (el) {
    el.scrollTop = el.scrollHeight
  }
}

const toggleOpen = () => {
  open.value = !open.value
  if (open.value) {
    void scrollToBottom()
  }
}

/** 发送消息（回车触发，发送中禁发） */
const send = () => {
  const text = input.value.trim()
  if (!text || streaming.value) {
    return
  }
  input.value = ''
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
      onDelta: (content) => {
        assistantMessage.content += content
        void scrollToBottom()
      },
      onDone: (newSessionId) => {
        sessionId.value = newSessionId
      },
      onError: (message) => {
        // 服务端 error 事件：把占位 AI 气泡替换为系统提示气泡
        messages.value.pop()
        messages.value.push({ role: 'system', content: message })
        void scrollToBottom()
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
  messages.value = []
  sessionId.value = null
  input.value = ''
}
</script>

<template>
  <div class="chat-widget">
    <!-- 悬浮按钮 -->
    <button
      v-if="!open"
      type="button"
      class="chat-widget__fab"
      title="AI 助手"
      @click="toggleOpen"
    >
      <el-icon :size="24"><ChatDotRound /></el-icon>
    </button>

    <!-- 对话面板 -->
    <transition name="chat-panel">
      <div v-if="open" class="chat-widget__panel">
        <!-- 头部 -->
        <header class="chat-widget__header">
          <div class="chat-widget__title">
            <span class="chat-widget__title-icon">
              <el-icon :size="16"><Service /></el-icon>
            </span>
            <div class="chat-widget__title-text">
              <strong>AI 助手</strong>
              <span>{{ scope === 'park' ? '园区运营助手' : '园区智能客服' }}</span>
            </div>
          </div>
          <div class="chat-widget__header-actions">
            <button type="button" class="chat-widget__icon-btn" title="新对话" @click="resetChat">
              <el-icon :size="15"><Delete /></el-icon>
            </button>
            <button type="button" class="chat-widget__icon-btn" title="收起" @click="toggleOpen">
              <el-icon :size="15"><Close /></el-icon>
            </button>
          </div>
        </header>

        <!-- 消息列表 -->
        <div ref="listRef" class="chat-widget__messages">
          <div v-if="messages.length === 0" class="chat-widget__empty">
            <el-icon :size="36"><ChatDotRound /></el-icon>
            <p>你好，我是 AI 助手，有什么可以帮你？</p>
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
                <span v-else>{{ message.content }}</span>
                <span
                  v-if="message.role === 'assistant' && streaming && index === messages.length - 1"
                  class="chat-message__cursor"
                ></span>
              </div>
            </template>
          </div>
        </div>

        <!-- 输入区 -->
        <footer class="chat-widget__footer">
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
            <el-icon :size="16"><VideoPause /></el-icon>
          </button>
          <button
            v-else
            type="button"
            class="chat-widget__send"
            title="发送"
            :disabled="!input.trim()"
            @click="send"
          >
            <el-icon :size="16"><Promotion /></el-icon>
          </button>
        </footer>
      </div>
    </transition>
  </div>
</template>

<style scoped>
.chat-widget {
  position: fixed;
  right: 24px;
  bottom: 24px;
  z-index: 2000;
}

/* 悬浮按钮 */
.chat-widget__fab {
  width: 52px;
  height: 52px;
  border: none;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: var(--shadow-lg);
  transition: transform 0.2s var(--ease-spring), box-shadow 0.2s var(--ease-out);
}

.chat-widget__fab:hover {
  transform: scale(1.06);
}

/* 对话面板 */
.chat-widget__panel {
  width: 380px;
  height: 520px;
  max-width: calc(100vw - 48px);
  max-height: calc(100vh - 48px);
  display: flex;
  flex-direction: column;
  border-radius: 14px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-lg);
  overflow: hidden;
  backdrop-filter: blur(8px);
}

.chat-panel-enter-active,
.chat-panel-leave-active {
  transition: all 0.25s var(--ease-out);
}

.chat-panel-enter-from,
.chat-panel-leave-to {
  opacity: 0;
  transform: translateY(12px) scale(0.97);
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
  background: var(--accent-soft);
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

/* 输入区 */
.chat-widget__footer {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  padding: 10px 12px;
  border-top: 1px solid var(--border);
  flex-shrink: 0;
}

.chat-widget__input {
  flex: 1;
  resize: none;
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 8px 10px;
  font-size: 13px;
  line-height: 1.5;
  font-family: inherit;
  color: var(--text-primary);
  background: var(--bg-secondary);
  outline: none;
  transition: border-color 0.2s var(--ease-out);
  box-sizing: border-box;
}

.chat-widget__input:focus {
  border-color: var(--accent);
}

.chat-widget__input::placeholder {
  color: var(--text-muted);
}

.chat-widget__send {
  width: 36px;
  height: 36px;
  border: none;
  border-radius: 10px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: opacity 0.2s var(--ease-out);
}

.chat-widget__send:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.chat-widget__send--stop {
  background: var(--danger);
}
</style>
