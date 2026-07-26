<script setup lang="ts">
import {
  Archive,
  CheckCircle2,
  Clock3,
  Copy,
  Inbox,
  Link2,
  MessageSquareText,
  RefreshCw,
  Send,
  UserRound,
} from '@lucide/vue'
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { RouterLink } from 'vue-router'

import { DEFAULT_SITE_PROFILE } from '@/config/site'
import {
  api,
  type AdminChatConversationResponse,
  type AdminChatConversationSummaryResponse,
  type ChatDeliveryMode,
} from '@/services/api'

const conversations = ref<AdminChatConversationSummaryResponse[]>([])
const selectedConversation = ref<AdminChatConversationResponse | null>(null)
const selectedId = ref<number | null>(null)
const replyDraft = ref('')
const loading = ref(true)
const detailLoading = ref(false)
const sending = ref(false)
const closing = ref(false)
const loadError = ref('')
const actionError = ref('')
const feedback = ref('')
const streamRef = ref<HTMLElement | null>(null)

const unreadTotal = computed(() => conversations.value.reduce(
  (total, conversation) => total + conversation.unreadVisitorMessages,
  0,
))
const openCount = computed(() => conversations.value.filter((conversation) => conversation.status === 'OPEN').length)

let closeEvents: (() => void) | undefined
let pollingTimer: number | undefined

function formatDate(value?: string | null) {
  if (!value) {
    return '刚刚'
  }
  const timestamp = Date.parse(value)
  if (Number.isNaN(timestamp)) {
    return value.replace('T', ' ').slice(0, 16)
  }
  return new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(new Date(timestamp))
}

function formatCode(code: string) {
  return code.match(/.{1,4}/g)?.join('-') || code
}

function deliveryLabel(mode: ChatDeliveryMode) {
  return {
    LIVE: '在线消息',
    LEAVE_MESSAGE: '离线留言',
    AUTHOR_REPLY: '作者回复',
  }[mode]
}

function errorText(error: unknown, fallback: string) {
  return error instanceof Error && error.message.trim() ? error.message : fallback
}

async function scrollToLatest() {
  await nextTick()
  if (streamRef.value) {
    streamRef.value.scrollTop = streamRef.value.scrollHeight
  }
}

async function loadConversations(selectFirst = true) {
  loadError.value = ''
  try {
    conversations.value = await api.chatConversations()
    if (selectedId.value && !conversations.value.some((item) => item.id === selectedId.value)) {
      selectedId.value = null
      selectedConversation.value = null
    }
    if (selectFirst && selectedId.value === null && conversations.value[0]) {
      await selectConversation(conversations.value[0].id)
    }
  } catch (error: unknown) {
    loadError.value = errorText(error, '消息列表加载失败，请稍后重试。')
  } finally {
    loading.value = false
  }
}

async function loadConversation(id: number, markRead = true) {
  detailLoading.value = true
  actionError.value = ''
  try {
    let detail = await api.chatConversation(id)
    if (markRead && detail.unreadVisitorMessages > 0) {
      detail = await api.markAdminChatRead(id)
      conversations.value = conversations.value.map((item) => item.id === id
        ? { ...item, unreadVisitorMessages: 0 }
        : item)
    }
    selectedConversation.value = detail
    await scrollToLatest()
  } catch (error: unknown) {
    actionError.value = errorText(error, '会话加载失败，请重试。')
  } finally {
    detailLoading.value = false
  }
}

async function selectConversation(id: number) {
  selectedId.value = id
  replyDraft.value = ''
  feedback.value = ''
  await loadConversation(id)
}

async function sendReply() {
  const conversation = selectedConversation.value
  const content = replyDraft.value.trim()
  if (!conversation || !content || sending.value) {
    if (!content) {
      actionError.value = '请先写下回复内容。'
    }
    return
  }
  sending.value = true
  actionError.value = ''
  feedback.value = ''
  try {
    selectedConversation.value = await api.replyChatConversation(conversation.id, { content })
    replyDraft.value = ''
    feedback.value = '回复已保存并发送给访客。'
    await loadConversations(false)
    await scrollToLatest()
  } catch (error: unknown) {
    actionError.value = errorText(error, '回复发送失败，请重试。')
  } finally {
    sending.value = false
  }
}

async function closeConversation() {
  const conversation = selectedConversation.value
  if (!conversation || conversation.status === 'CLOSED' || closing.value) {
    return
  }
  closing.value = true
  actionError.value = ''
  try {
    selectedConversation.value = await api.closeChatConversation(conversation.id)
    feedback.value = '会话已关闭；访客再次发言时会自动重新打开。'
    await loadConversations(false)
  } catch (error: unknown) {
    actionError.value = errorText(error, '关闭会话失败，请重试。')
  } finally {
    closing.value = false
  }
}

async function copyConversationCode() {
  const code = selectedConversation.value?.code
  if (!code) {
    return
  }
  try {
    await navigator.clipboard.writeText(formatCode(code))
    feedback.value = '会话码已复制。'
  } catch {
    actionError.value = '复制失败，请手动选择会话码。'
  }
}

async function refreshFromEvent(conversationId?: number | null) {
  await loadConversations(false)
  if (selectedId.value && (!conversationId || selectedId.value === conversationId)) {
    await loadConversation(selectedId.value)
  }
}

function startPollingFallback() {
  if (pollingTimer) {
    return
  }
  pollingTimer = window.setInterval(() => {
    void refreshFromEvent(selectedId.value)
  }, 5_000)
}

onMounted(async () => {
  await loadConversations()
  closeEvents = api.openAdminChatEvents(
    (event) => void refreshFromEvent(event.conversationId),
    startPollingFallback,
  )
})

onUnmounted(() => {
  closeEvents?.()
  if (pollingTimer) {
    window.clearInterval(pollingTimer)
  }
})
</script>

<template>
  <div class="admin-messages-page">
    <section class="admin-card admin-messages-head">
      <div>
        <span class="section-kicker"><MessageSquareText :size="16" aria-hidden="true" /> 消息中心</span>
        <h2>和访客保持联系</h2>
        <p>在线消息与离线留言都汇聚在这里，回复会回到访客原来的会话。</p>
      </div>
      <div class="admin-message-stats" aria-label="消息统计">
        <span><Inbox :size="16" aria-hidden="true" /><strong>{{ unreadTotal }}</strong> 条未读</span>
        <span><MessageSquareText :size="16" aria-hidden="true" /><strong>{{ openCount }}</strong> 个进行中</span>
      </div>
    </section>

    <section class="admin-chat-workspace" :aria-busy="loading">
      <aside class="admin-chat-inbox" aria-label="访客会话列表">
        <header>
          <div>
            <span>收件箱</span>
            <strong>{{ conversations.length }}</strong>
          </div>
          <button class="ghost-icon" type="button" title="刷新" aria-label="刷新消息列表" @click="loadConversations(false)">
            <RefreshCw :size="16" aria-hidden="true" />
          </button>
        </header>

        <div v-if="loading" class="admin-chat-list-state" role="status">正在读取会话…</div>
        <div v-else-if="loadError" class="admin-chat-list-state is-error" role="alert">
          <span>{{ loadError }}</span>
          <button class="inline-action" type="button" @click="loadConversations()">重新加载</button>
        </div>
        <div v-else-if="conversations.length === 0" class="admin-chat-list-state">
          <Inbox :size="28" aria-hidden="true" />
          <strong>还没有访客消息</strong>
          <span>新的在线消息或留言会出现在这里。</span>
        </div>
        <div v-else class="admin-chat-conversation-list">
          <button
            v-for="conversation in conversations"
            :key="conversation.id"
            class="admin-chat-conversation"
            :class="{ active: selectedId === conversation.id, unread: conversation.unreadVisitorMessages > 0 }"
            type="button"
            @click="selectConversation(conversation.id)"
          >
            <span class="admin-chat-list-avatar"><UserRound :size="18" aria-hidden="true" /></span>
            <span class="admin-chat-list-copy">
              <span>
                <strong>{{ conversation.visitorLabel }}</strong>
                <time :datetime="conversation.lastMessageAt || undefined">{{ formatDate(conversation.lastMessageAt) }}</time>
              </span>
              <small v-if="conversation.relatedPostTitle">关于《{{ conversation.relatedPostTitle }}》</small>
              <small>{{ conversation.lastMessagePreview }}</small>
            </span>
            <span v-if="conversation.unreadVisitorMessages" class="admin-chat-unread">{{ conversation.unreadVisitorMessages }}</span>
          </button>
        </div>
      </aside>

      <section class="admin-chat-thread" aria-label="当前会话">
        <div v-if="!selectedConversation && !detailLoading" class="admin-chat-empty-thread">
          <MessageSquareText :size="34" aria-hidden="true" />
          <h3>选择一段会话</h3>
          <p>在左侧打开访客消息，然后直接回复。</p>
        </div>

        <template v-else>
          <header class="admin-chat-thread-head">
            <div>
              <span class="admin-chat-thread-avatar"><UserRound :size="20" aria-hidden="true" /></span>
              <div>
                <h3>{{ selectedConversation?.visitorLabel || '正在读取…' }}</h3>
                <span :class="selectedConversation?.status === 'OPEN' ? 'is-open' : 'is-closed'">
                  {{ selectedConversation?.status === 'OPEN' ? '会话进行中' : '会话已关闭' }}
                </span>
              </div>
            </div>
            <div class="admin-chat-thread-actions">
              <button class="admin-chat-code" type="button" title="复制会话码" @click="copyConversationCode">
                <Copy :size="14" aria-hidden="true" />
                {{ selectedConversation ? formatCode(selectedConversation.code) : '—' }}
              </button>
              <button
                class="ghost-icon"
                type="button"
                title="关闭会话"
                aria-label="关闭当前会话"
                :disabled="selectedConversation?.status === 'CLOSED' || closing"
                @click="closeConversation"
              >
                <Archive :size="17" aria-hidden="true" />
              </button>
            </div>
          </header>

          <div v-if="selectedConversation?.relatedPostSlug" class="admin-chat-context">
            <Link2 :size="15" aria-hidden="true" />
            <span>聊天上下文</span>
            <RouterLink :to="`/posts/${selectedConversation.relatedPostSlug}`" target="_blank">
              {{ selectedConversation.relatedPostTitle }}
            </RouterLink>
          </div>

          <div ref="streamRef" class="admin-chat-message-stream" :aria-busy="detailLoading" aria-live="polite">
            <div v-if="detailLoading" class="admin-chat-list-state" role="status">正在读取消息…</div>
            <article
              v-for="message in selectedConversation?.messages || []"
              v-else
              :key="message.id"
              class="admin-chat-message"
              :class="message.sender === 'AUTHOR' ? 'is-author' : 'is-visitor'"
            >
              <span v-if="message.sender === 'VISITOR'" class="admin-chat-message-avatar">
                <UserRound :size="17" aria-hidden="true" />
              </span>
              <div>
                <span class="admin-chat-message-meta">
                  <strong>{{ message.sender === 'AUTHOR' ? '我' : selectedConversation?.visitorLabel }}</strong>
                  <small>{{ deliveryLabel(message.deliveryMode) }} · {{ formatDate(message.createdAt) }}</small>
                </span>
                <p>{{ message.content }}</p>
              </div>
              <span v-if="message.sender === 'AUTHOR'" class="admin-chat-message-avatar is-author">
                <img :src="DEFAULT_SITE_PROFILE.avatarUrl" alt="作者头像" width="32" height="32" loading="lazy" decoding="async" />
              </span>
            </article>
          </div>

          <form class="admin-chat-reply" @submit.prevent="sendReply">
            <p v-if="actionError" class="form-error" role="alert">{{ actionError }}</p>
            <p v-else-if="feedback" class="form-success" role="status">{{ feedback }}</p>
            <label for="admin-chat-reply">
              <span class="visually-hidden">回复访客</span>
              <textarea
                id="admin-chat-reply"
                v-model="replyDraft"
                name="chatReply"
                autocomplete="off"
                rows="3"
                maxlength="2000"
                placeholder="写下回复，访客会在原会话中看到…"
                :disabled="sending"
                @input="actionError = ''; feedback = ''"
              />
            </label>
            <div>
              <span><Clock3 :size="14" aria-hidden="true" /> 回复会永久保存在会话记录中</span>
              <button class="primary-button" type="submit" :disabled="sending || !replyDraft.trim()">
                <CheckCircle2 v-if="sending" :size="16" aria-hidden="true" />
                <Send v-else :size="16" aria-hidden="true" />
                {{ sending ? '发送中…' : '发送回复' }}
              </button>
            </div>
          </form>
        </template>
      </section>
    </section>
  </div>
</template>
