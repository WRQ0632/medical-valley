<script setup lang="ts">
import { ElDialog, ElIcon } from 'element-plus'

import { computed, nextTick, onMounted, ref, watch } from 'vue'
import MarkdownIt from 'markdown-it'
import {
  ChatDotRound,
  Close,
  Document,
  Expand,
  OfficeBuilding,
  Plus,
  Promotion,
  Service,
  Tools,
  User,
  VideoPause,
} from '@element-plus/icons-vue'
import { type AiScope, type KnowledgeSource } from '@/services/ai'
import { getKnowledgeSource, type SourcePreview } from '@/services/knowledge'
import { getDictLabel } from '@/services/dict'
import { useAiChat } from '@/composables/useAiChat'
import ApplyDraftCard from './ApplyDraftCard.vue'

const props = defineProps<{
  scope: AiScope
  /** true 时面板作为布局右侧列（推挤主内容），false 时为盖在页面上的抽屉 */
  docked?: boolean
  /** true 时面板静态内嵌页面容器（工作台首页），恒显示、无遮罩/关闭按钮/抽屉动画 */
  inline?: boolean
}>()

// Markdown 渲染器：html: false 防止 XSS（原始 HTML 一律转义），linkify 自动识别链接
const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
})

const renderMarkdown = (content: string) => md.render(content)

// 抽屉开关由父级（布局顶栏/侧边栏入口）控制；inline 模式忽略 open 恒显示
const open = defineModel<boolean>('open', { required: true })
const input = ref('')
const focusMode = ref(false)

// 对话状态全部收在 useAiChat（按 scope 共享），组件只保留输入框与参考资料预览等本地交互
const chat = useAiChat(props.scope)
const { messages, sessionId, streaming, revision, taskBusy, taskError, activeApply, applyVisible } = chat
const { conversations, conversationLoading, historyLoading, conversationVisible, conversationCollapsed } = chat
onMounted(() => {
  if (props.scope === 'settlement') {
    void (async () => {
      await chat.restoreConversations()
      await chat.restoreApply()
    })()
  }
})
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

/** 空状态示例问题点击后直接发送 */
const exampleQuestions = props.scope === 'park'
  ? ['30天内哪些合同到期？', '还有多少报修没处理？', '车位还剩多少？']
  : ['我们的合同什么时候到期？', '谁在处理我的报修？', '入驻需要准备哪些材料？', '我想申请入驻园区']

/** 工作台首页（inline）空态示例：带图标的 2x2 意图卡片，主行动作「申请入驻」在首位 */
const inlineExamples = [
  { text: '我想申请入驻园区', icon: Promotion },
  { text: '入驻需要准备哪些材料？', icon: Document },
  { text: '我们的合同什么时候到期？', icon: OfficeBuilding },
  { text: '谁在处理我的报修？', icon: Tools },
]

/** 示例只发送用户意图；申请卡片由 Agent 的 apply:create 事件生成 */
const askExample = (question: string) => {
  if (streaming.value) {
    return
  }
  input.value = question
  send()
}

/** 字段缺失判断（缺失必填项在卡片上橙色标出） */
const isBlank = (value?: string) => !value || !value.trim()

/** 关闭抽屉（inline 模式无关闭按钮） */
const newChat = () => {
  input.value = ''
  if (props.scope === 'settlement' && props.inline) chat.startNewConversation()
  else chat.resetChat()
}
const selectConversation = (sessionId: string) => {
  input.value = ''
  void chat.selectConversation(sessionId)
}
const toggleConversationList = () => { conversationVisible.value = !conversationVisible.value }
const toggleConversationCollapsed = () => { conversationCollapsed.value = !conversationCollapsed.value }
const conversationTime = (value: string) => value.length >= 16 ? value.slice(5, 16) : value

const close = () => {
  open.value = false
}

const enterFocusMode = () => { focusMode.value = true }
const exitFocusMode = () => { focusMode.value = false }

const panelClass = computed(() => ({
  'chat-widget__panel--docked': !props.inline && props.docked,
  'chat-widget__panel--inline': props.inline,
  'chat-widget__panel--focused': focusMode.value,
}))

// 消息变更（revision 自增）时滚动到最新消息
watch(revision, () => {
  void scrollToBottom()
})
// 打开抽屉时滚动到最新消息
watch(open, (value) => {
  if (value) {
    void scrollToBottom()
  }
})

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
  chat.send(text)
}

/** 输入框键盘事件：Enter 发送，Shift+Enter 换行，IME 组合输入中不触发 */
const handleKeydown = (event: KeyboardEvent) => {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
    event.preventDefault()
    send()
  }
}

/** 报修类型 code 转中文标签（字典 repair_type） */
const repairTypeLabel = (code: string) => getDictLabel('repair_type', code)

// 编辑活动申请字段时，要求用户再次核对后才能提交。
watch(() => chat.activeApply.value?.payload, () => {
  if (chat.activeApply.value) chat.activeApply.value.confirmed = false
}, { deep: true })


</script>

<template>
  <div class="chat-widget" :class="{ 'chat-widget--inline': props.inline, 'chat-widget--docked': !props.inline && props.docked }">
    <!-- 遮罩：仅抽屉模式（非推挤列、非内嵌）显示，点击空白处关闭 -->
    <transition name="chat-mask">
      <div v-if="open && !docked && !inline" class="chat-widget__mask" @click="close"></div>
    </transition>

    <!-- 专注模式把同一面板移到 body 顶层，避免被工作台布局裁切；退出时回到原位置，不重建对话状态 -->
    <Teleport to="body" :disabled="!focusMode">
      <!-- 对话面板：docked 时作为布局右侧列，inline 时静态内嵌页面容器，否则为右侧抽屉 -->
      <transition :name="docked || inline ? '' : 'chat-drawer'">
        <div v-if="inline || open" class="chat-widget__panel" :class="panelClass">
        <!-- 头部 -->
        <header class="chat-widget__header">
          <div class="chat-widget__title">
            <button
              v-if="scope === 'settlement' && inline && focusMode"
              type="button"
              class="chat-widget__back-workbench"
              aria-label="返回企业工作台"
              @click="exitFocusMode"
            >
              <span aria-hidden="true">←</span>
              <span>返回企业工作台</span>
            </button>
            <span class="chat-widget__title-icon">✦</span>
            <div class="chat-widget__title-text">
              <strong>园区助手</strong>
              <span>{{ scope === 'park' ? '园区运营助手' : '园区智能客服' }}</span>
            </div>
          </div>
          <div class="chat-widget__header-actions">
            <button
              v-if="scope === 'settlement' && inline"
              type="button"
              class="chat-widget__history-toggle"
              :title="conversationVisible ? '隐藏对话列表' : '显示对话列表'"
              :aria-expanded="conversationVisible"
              @click="toggleConversationList"
            >
              <el-icon :size="15"><ChatDotRound /></el-icon>
              <span>{{ conversationVisible ? '隐藏对话' : '对话列表' }}</span>
            </button>
            <button v-if="scope === 'park'" type="button" class="chat-widget__new-chat" title="新建对话" :disabled="taskBusy" @click="newChat">
              <el-icon :size="15"><Plus /></el-icon>
              <span>新建对话</span>
            </button>
            <button
              v-if="scope === 'settlement' && inline && !focusMode"
              type="button"
              class="chat-widget__focus-btn"
              title="进入专注对话"
              @click="enterFocusMode"
            >
              <el-icon :size="14"><Expand /></el-icon>
              <span>专注对话</span>
            </button>
            <button v-if="!inline" type="button" class="chat-widget__icon-btn" title="关闭" @click="close">
              <el-icon :size="15"><Close /></el-icon>
            </button>
          </div>
        </header>

        <div class="chat-widget__workspace">
        <aside
          v-if="scope === 'settlement' && inline && conversationVisible"
          class="chat-widget__conversation-list"
          :class="{ 'chat-widget__conversation-list--collapsed': conversationCollapsed }"
        >
          <div class="chat-widget__conversation-list-head">
            <button
              type="button"
              class="chat-widget__conversation-fold"
              :title="conversationCollapsed ? '展开对话列表' : '收窄对话列表'"
              :aria-label="conversationCollapsed ? '展开对话列表' : '收窄对话列表'"
              @click="toggleConversationCollapsed"
            >{{ conversationCollapsed ? '›' : '‹' }}</button>
            <strong v-if="!conversationCollapsed">最近对话</strong>
            <button
              v-if="!conversationCollapsed"
              type="button"
              class="chat-widget__conversation-add"
              :disabled="streaming || taskBusy"
              title="新对话"
              @click="newChat"
            >
              <el-icon :size="15"><Plus /></el-icon>
              <span>新对话</span>
            </button>
          </div>
          <button
            v-if="conversationCollapsed"
            type="button"
            class="chat-widget__conversation-collapsed-add"
            :disabled="streaming || taskBusy"
            title="新对话"
            aria-label="新对话"
            @click="newChat"
          ><el-icon :size="16"><Plus /></el-icon></button>
          <div class="chat-widget__conversation-items" :aria-busy="conversationLoading">
            <p v-if="conversationLoading && !conversations.length && !conversationCollapsed" class="chat-widget__conversation-empty">正在加载…</p>
            <p v-else-if="!conversations.length && !conversationCollapsed" class="chat-widget__conversation-empty">新对话会保存在这里</p>
            <button
              v-for="item in conversations"
              :key="item.sessionId"
              type="button"
              class="chat-widget__conversation-item"
              :class="{
                'chat-widget__conversation-item--active': sessionId === item.sessionId,
                'chat-widget__conversation-item--collapsed': conversationCollapsed,
              }"
              :disabled="streaming || taskBusy"
              :title="`${item.title}\n${item.preview}`"
              :aria-current="sessionId === item.sessionId ? 'page' : undefined"
              @click="selectConversation(item.sessionId)"
            >
              <el-icon :size="16"><ChatDotRound /></el-icon>
              <span v-if="!conversationCollapsed" class="chat-widget__conversation-copy">
                <strong>{{ item.title }}</strong>
                <small>{{ item.preview || '继续这段对话' }}</small>
                <time>{{ conversationTime(item.updatedAt) }}</time>
              </span>
            </button>
          </div>
        </aside>

        <div class="chat-widget__thread">
        <!-- 消息列表 -->
        <div ref="listRef" class="chat-widget__messages">
          <div v-if="historyLoading" class="chat-widget__history-loading">正在恢复这段对话…</div>
          <!-- 空态：inline（工作台首页）为欢迎 hero + 2x2 意图卡片；抽屉/推挤列保持原胶囊样式 -->
          <div v-else-if="messages.length === 0" class="chat-widget__empty" :class="{ 'chat-widget__empty--inline': inline }">
            <template v-if="inline">
              <div class="chat-widget__empty-avatar"><span>✦</span></div>
              <h3 class="chat-widget__empty-title">你好，我是园区助手</h3>
              <p class="chat-widget__empty-desc">园区信息、办事流程都可以问我，也可以直接帮你发起入驻申请和报修</p>
              <div class="chat-widget__examples--grid">
                <button
                  v-for="example in inlineExamples"
                  :key="example.text"
                  type="button"
                  class="chat-widget__example-card"
                  @click="askExample(example.text)"
                >
                  <span class="chat-widget__example-card-icon">
                    <el-icon :size="15"><component :is="example.icon" /></el-icon>
                  </span>
                  <span>{{ example.text }}</span>
                </button>
              </div>
            </template>
            <template v-else>
              <el-icon :size="36"><ChatDotRound /></el-icon>
              <p>询问园区信息、办事流程和报修</p>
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
            </template>
          </div>

          <button v-if="activeApply && !applyVisible" type="button" class="chat-widget__resume-task" :disabled="taskBusy || streaming" @click="chat.continueApply()">
            {{ activeApply.status === 'editing' ? '继续办理入驻申请' : '查看已提交的入驻申请' }}
          </button>

          <div
            v-for="(message, index) in messages"
            :key="index"
            class="chat-message"
            :class="`chat-message--${message.role}`"
          >
            <template v-if="message.role === 'system'">
              <div class="chat-message__system">{{ message.content }}</div>
            </template>
            <!-- 核对报修卡片（仅企业端） -->
            <template v-else-if="message.role === 'repair-card' && message.repairCard">
              <div class="repair-card" :class="`repair-card--${message.repairCard.status}`">
                <div class="repair-card__header">
                  <span class="repair-card__icon">
                    <el-icon :size="14"><Tools /></el-icon>
                  </span>
                  <strong>核对报修</strong>
                  <span v-if="message.repairCard.status === 'submitted'" class="repair-card__badge repair-card__badge--submitted">
                    已提交{{ message.repairCard.repairNo ? `，报修编号 ${message.repairCard.repairNo}` : '' }}
                  </span>
                  <span v-else-if="message.repairCard.status === 'cancelled'" class="repair-card__badge repair-card__badge--cancelled">
                    已取消
                  </span>
                </div>
                <dl class="repair-card__body">
                  <div class="repair-card__row">
                    <dt>类型</dt>
                    <dd v-if="isBlank(message.repairCard.payload.repairType)" class="repair-card__missing">待补充</dd>
                    <dd v-else>{{ repairTypeLabel(message.repairCard.payload.repairType) }}</dd>
                  </div>
                  <div class="repair-card__row">
                    <dt>内容</dt>
                    <dd v-if="isBlank(message.repairCard.payload.content)" class="repair-card__missing">待补充</dd>
                    <dd v-else>{{ message.repairCard.payload.content }}</dd>
                  </div>
                  <div v-if="message.repairCard.payload.location" class="repair-card__row">
                    <dt>位置</dt>
                    <dd>{{ message.repairCard.payload.location }}</dd>
                  </div>
                  <div class="repair-card__row">
                    <dt>联系人</dt>
                    <dd v-if="isBlank(message.repairCard.payload.reporter)" class="repair-card__missing">待补充</dd>
                    <dd v-else>{{ message.repairCard.payload.reporter }}</dd>
                  </div>
                  <div class="repair-card__row">
                    <dt>电话</dt>
                    <dd v-if="isBlank(message.repairCard.payload.phone)" class="repair-card__missing">待补充</dd>
                    <dd v-else>{{ message.repairCard.payload.phone }}</dd>
                  </div>
                </dl>
                <p v-if="message.repairCard.error" class="repair-card__error">{{ message.repairCard.error }}</p>
                <div v-if="message.repairCard.status === 'pending' || message.repairCard.status === 'submitting'" class="repair-card__actions">
                  <button
                    type="button"
                    class="repair-card__btn repair-card__btn--primary"
                    :disabled="message.repairCard.status === 'submitting'"
                    @click="chat.confirmRepair(message.repairCard)"
                  >
                    {{ message.repairCard.status === 'submitting' ? '提交中...' : '提交报修' }}
                  </button>
                  <button
                    type="button"
                    class="repair-card__btn"
                    :disabled="message.repairCard.status === 'submitting'"
                    @click="chat.cancelRepair(message.repairCard)"
                  >
                    取消
                  </button>
                </div>
              </div>
            </template>
            <!-- 入驻申请草稿卡片（仅企业端） -->
            <template v-else-if="message.role === 'apply-card' && message.applyCard">
              <ApplyDraftCard
                v-model:card="message.applyCard"
                :scope="scope"
                :streaming="streaming"
                :task-busy="taskBusy"
                :task-error="taskError"
              />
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
                  <span>参考资料</span>
                  <button v-for="(source, sourceIndex) in message.sources" :key="sourceIndex" type="button" @click="showSource(source)">
                    {{ source.title }} · {{ source.version }} · {{ source.location }}
                  </button>
                </div>
                <!-- 非 assistant 角色（user/system 等）按纯文本渲染；v-else 会绑定到上方 sources 的 v-if 导致 AI 回复重复，故用显式 v-if -->
                <span v-if="message.role !== 'assistant'">{{ message.content }}</span>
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
              placeholder="输入问题，按回车发送"
              title="回车发送，Shift+Enter 换行"
              @keydown="handleKeydown"
            ></textarea>
            <button
              v-if="streaming"
              type="button"
              class="chat-widget__send chat-widget__send--stop"
              title="停止回答"
              @click="chat.stopStreaming"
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
        </div>
        </div>
      </transition>
    </Teleport>
  </div>
  <el-dialog v-model="sourceVisible" title="参考资料" width="min(800px, 92vw)" append-to-body align-center>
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
<style scoped src="./ChatWidget.css"></style>
<style scoped src="./ChatWidget-cards.css"></style>
<style scoped src="./ChatWidget-markdown.css"></style>
