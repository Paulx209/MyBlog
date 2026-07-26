<script setup lang="ts">
import {
  CheckCircle2,
  Copy,
  KeyRound,
  Link2,
  Mail,
  MapPin,
  MessageCircle,
  Music,
  PencilLine,
  Rss,
  Send,
  UserRound,
  UsersRound,
  Wifi,
  WifiOff,
  X,
} from '@lucide/vue'
import GitHubMark from '@/components/GitHubMark.vue'
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'

import {
  ApiError,
  api,
  type PostSummaryResponse,
  type PresenceStatusResponse,
  type PublicChatConversationResponse,
  type SiteProfileResponse,
} from '@/services/api'

const profile = ref<SiteProfileResponse | null>(null)
const presence = ref<PresenceStatusResponse | null>(null)
const relatedPosts = ref<PostSummaryResponse[]>([])
const profileError = ref('')
const presenceError = ref('')
const contactDialogOpen = ref(false)
const contactDraft = ref('')
const contactError = ref('')
const contactNotice = ref('')
const chatConversation = ref<PublicChatConversationResponse | null>(null)
const chatLoading = ref(false)
const chatSending = ref(false)
const recoveryOpen = ref(false)
const recoveryCode = ref('')
const selectedRelatedPostSlug = ref('')
const contactTriggerRef = ref<HTMLButtonElement | null>(null)
const contactDialogRef = ref<HTMLElement | null>(null)
const contactMessageRef = ref<HTMLTextAreaElement | null>(null)
const contactStreamRef = ref<HTMLElement | null>(null)

const displayName = computed(() => profile.value?.displayName?.trim() || '博客作者')
const avatarUrl = computed(() => profile.value?.avatarUrl?.trim() || '')
const profileInitial = computed(() => displayName.value.slice(0, 1).toUpperCase())
const presenceActivity = computed(() => presence.value?.activities[0] || null)
const isAuthorOnline = computed(() => presence.value?.online === true)
const viewerCountText = computed(() => presence.value ? String(presence.value.viewerCount) : '—')
const presenceStateLabel = computed(() => presenceError.value ? '状态未知' : isAuthorOnline.value ? '在线' : '离线')
const isMusicActivity = computed(() => presenceActivity.value?.music === true)
const activityText = computed(() => {
  if (presenceError.value) {
    return presenceError.value
  }
  const activity = presenceActivity.value
  if (!activity) {
    return isAuthorOnline.value ? '在线，暂未公开当前活动' : '最近没有公开活动'
  }
  if (activity.music) {
    const listeningTarget = activity.detail || '音乐'
    return isAuthorOnline.value ? `正在听 ${listeningTarget}` : `最近听过 ${listeningTarget}`
  }
  const applicationName = activity.label.replace(/^(?:作者)?正在使用[\s：]*/, '').trim()
  if (!applicationName) {
    return isAuthorOnline.value ? '正在处理手头的事情' : '最近处理过一些事情'
  }
  return isAuthorOnline.value ? `正在使用 ${applicationName}` : `最近使用 ${applicationName}`
})
const contactActionLabel = computed(() => isAuthorOnline.value ? '和作者聊天' : '给作者留言')
const contactStatusLabel = computed(() => isAuthorOnline.value ? '作者在线' : '作者不在线 · 留言模式')
const contactDialogHint = computed(() => isAuthorOnline.value
  ? '你好，我现在在线。想聊什么？可以直接告诉我。'
  : '我现在不在线，但你可以先留言。我看到后会回复。')
const contactPlaceholder = computed(() => isAuthorOnline.value
  ? '输入你想说的话…'
  : '写下想留给作者的话…')
const contactSubmitLabel = computed(() => isAuthorOnline.value ? '发送消息' : '发送留言')
const contactDeliveryHint = computed(() => isAuthorOnline.value
  ? '消息会直接出现在作者管理端'
  : '作者不在线，这条消息会保存为留言')
const formattedConversationCode = computed(() => chatConversation.value
  ? formatConversationCode(chatConversation.value.code)
  : '')
const presenceTimeText = computed(() => {
  const lastSeenAt = presence.value?.lastSeenAt
  if (presenceError.value || !lastSeenAt) {
    return ''
  }
  if (isAuthorOnline.value) {
    return formatDate(lastSeenAt, { hour: '2-digit', minute: '2-digit', hour12: false })
  }
  return `${formatRelativeTime(lastSeenAt)}活跃`
})

let presenceTimer: number | undefined
let viewerTimer: number | undefined
let chatPollingTimer: number | undefined
let closeChatEvents: (() => void) | undefined
let disposed = false
let contactRestoreTarget: HTMLElement | null = null
let previousBodyOverflow: string | null = null

const CONTACT_FOCUSABLE_SELECTOR = [
  'a[href]',
  'button:not([disabled])',
  'input:not([disabled])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  '[tabindex]:not([tabindex="-1"])',
].join(',')
const CHAT_STORAGE_KEY = 'my-blog-chat-conversation-code'

function formatDate(value: string | null | undefined, options: Intl.DateTimeFormatOptions = {
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
}) {
  if (!value) {
    return ''
  }
  const timestamp = Date.parse(value)
  if (Number.isNaN(timestamp)) {
    return ''
  }
  return new Intl.DateTimeFormat('zh-CN', options).format(new Date(timestamp))
}

function formatRelativeTime(value: string) {
  const timestamp = Date.parse(value)
  if (Number.isNaN(timestamp)) {
    return '时间未知'
  }
  const differenceSeconds = (timestamp - Date.now()) / 1000
  const absoluteSeconds = Math.abs(differenceSeconds)
  const relative = new Intl.RelativeTimeFormat('zh-CN', { numeric: 'auto' })
  if (absoluteSeconds < 60) {
    return '刚刚'
  }
  if (absoluteSeconds < 60 * 60) {
    return relative.format(Math.round(differenceSeconds / 60), 'minute')
  }
  if (absoluteSeconds < 24 * 60 * 60) {
    return relative.format(Math.round(differenceSeconds / (60 * 60)), 'hour')
  }
  return formatDate(value, { month: '2-digit', day: '2-digit' }) || '时间未知'
}

function formatChatTime(value?: string | null) {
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

function formatConversationCode(code: string) {
  return code.match(/.{1,4}/g)?.join('-') || code
}

function visitorId() {
  const key = 'my-blog-presence-visitor-id'
  const existing = localStorage.getItem(key)
  if (existing) {
    return existing
  }
  const next = crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random().toString(16).slice(2)}`
  localStorage.setItem(key, next)
  return next
}

async function loadPresence() {
  try {
    presence.value = await api.publicPresence()
    presenceError.value = ''
  } catch {
    presenceError.value = '状态暂时不可用'
  }
}

async function sendViewerHeartbeat() {
  try {
    presence.value = await api.presenceViewerHeartbeat(visitorId())
    presenceError.value = ''
  } catch {
    await loadPresence()
  }
}

async function loadPageData() {
  const [postsResult, profileResult] = await Promise.allSettled([
    api.publicPosts(),
    api.publicSiteProfile(),
  ])

  if (postsResult.status === 'fulfilled') {
    relatedPosts.value = postsResult.value
  } else {
    relatedPosts.value = []
  }

  if (profileResult.status === 'fulfilled') {
    profile.value = profileResult.value
    profileError.value = ''
  } else {
    profile.value = null
    profileError.value = '个人资料暂时未能加载'
  }
}

async function scrollChatToLatest() {
  await nextTick()
  if (contactStreamRef.value) {
    contactStreamRef.value.scrollTop = contactStreamRef.value.scrollHeight
  }
}

function stopChatRealtime() {
  closeChatEvents?.()
  closeChatEvents = undefined
  if (chatPollingTimer) {
    window.clearInterval(chatPollingTimer)
    chatPollingTimer = undefined
  }
}

function startChatPolling() {
  if (chatPollingTimer || !chatConversation.value) {
    return
  }
  chatPollingTimer = window.setInterval(() => {
    void refreshChatConversation(true)
  }, 5_000)
}

function connectChatEvents(code: string) {
  closeChatEvents?.()
  closeChatEvents = api.openPublicChatEvents(
    code,
    () => void refreshChatConversation(true),
    startChatPolling,
  )
}

async function applyChatConversation(next: PublicChatConversationResponse) {
  const changedCode = chatConversation.value?.code !== next.code
  chatConversation.value = next
  selectedRelatedPostSlug.value = next.relatedPostSlug || ''
  localStorage.setItem(CHAT_STORAGE_KEY, next.code)
  if (contactDialogOpen.value && (changedCode || !closeChatEvents)) {
    connectChatEvents(next.code)
  }
  await scrollChatToLatest()
}

async function refreshChatConversation(markRead: boolean) {
  const code = chatConversation.value?.code || localStorage.getItem(CHAT_STORAGE_KEY)
  if (!code) {
    return
  }
  let next = await api.publicChatConversation(code)
  if (markRead && next.unreadAuthorMessages > 0) {
    next = await api.markPublicChatRead(code)
  }
  await applyChatConversation(next)
}

async function restoreStoredChat() {
  const storedCode = chatConversation.value?.code || localStorage.getItem(CHAT_STORAGE_KEY)
  if (!storedCode) {
    return
  }
  chatLoading.value = true
  try {
    await refreshChatConversation(true)
  } catch (error: unknown) {
    if (error instanceof ApiError && error.status === 404) {
      localStorage.removeItem(CHAT_STORAGE_KEY)
      chatConversation.value = null
      return
    }
    contactError.value = errorText(error, '历史会话暂时无法读取。')
  } finally {
    chatLoading.value = false
  }
}

async function recoverConversation() {
  const code = recoveryCode.value.trim()
  if (!code) {
    contactError.value = '请输入会话码。'
    return
  }
  chatLoading.value = true
  contactError.value = ''
  contactNotice.value = ''
  try {
    let next = await api.publicChatConversation(code)
    if (next.unreadAuthorMessages > 0) {
      next = await api.markPublicChatRead(code)
    }
    await applyChatConversation(next)
    recoveryCode.value = ''
    recoveryOpen.value = false
    contactNotice.value = '会话已找回，你可以继续聊天。'
  } catch (error: unknown) {
    contactError.value = errorText(error, '没有找到这个会话，请检查会话码。')
  } finally {
    chatLoading.value = false
  }
}

async function copyConversationCode() {
  if (!formattedConversationCode.value) {
    return
  }
  try {
    await navigator.clipboard.writeText(formattedConversationCode.value)
    contactNotice.value = '会话码已复制，可用于其他设备找回。'
  } catch {
    contactError.value = '复制失败，请手动选择会话码。'
  }
}

function errorText(error: unknown, fallback: string) {
  return error instanceof Error && error.message.trim() ? error.message : fallback
}

function lockBodyScroll() {
  if (previousBodyOverflow !== null) {
    return
  }
  previousBodyOverflow = document.body.style.overflow
  document.body.style.overflow = 'hidden'
}

function unlockBodyScroll() {
  if (previousBodyOverflow === null) {
    return
  }
  document.body.style.overflow = previousBodyOverflow
  previousBodyOverflow = null
}

async function openContactDialog() {
  contactError.value = ''
  contactNotice.value = ''
  contactRestoreTarget = document.activeElement instanceof HTMLElement
    ? document.activeElement
    : contactTriggerRef.value
  lockBodyScroll()
  contactDialogOpen.value = true
  await nextTick()
  if (contactMessageRef.value) {
    contactMessageRef.value.focus()
  } else {
    contactDialogRef.value?.focus()
  }
  await restoreStoredChat()
}

async function closeContactDialog() {
  if (!contactDialogOpen.value) {
    return
  }
  contactDialogOpen.value = false
  contactError.value = ''
  contactNotice.value = ''
  stopChatRealtime()
  unlockBodyScroll()
  await nextTick()
  const restoreTarget = contactRestoreTarget?.isConnected ? contactRestoreTarget : contactTriggerRef.value
  restoreTarget?.focus()
  contactRestoreTarget = null
}

function handleContactDialogKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') {
    event.preventDefault()
    event.stopPropagation()
    void closeContactDialog()
    return
  }
  if (event.key !== 'Tab') {
    return
  }

  const dialog = contactDialogRef.value
  if (!dialog) {
    return
  }
  const focusableElements = Array.from(dialog.querySelectorAll<HTMLElement>(CONTACT_FOCUSABLE_SELECTOR))
  const first = focusableElements[0]
  const last = focusableElements[focusableElements.length - 1]
  if (!first || !last) {
    event.preventDefault()
    dialog.focus()
    return
  }

  const activeElement = document.activeElement
  if (!activeElement || !dialog.contains(activeElement)) {
    event.preventDefault()
    ;(event.shiftKey ? last : first).focus()
    return
  }
  if (event.shiftKey && activeElement === first) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && activeElement === last) {
    event.preventDefault()
    first.focus()
  }
}

async function submitContact() {
  const content = contactDraft.value.trim()
  if (!content) {
    contactError.value = isAuthorOnline.value ? '先写一点内容再发送' : '先写下想留给作者的话'
    return
  }
  if (chatSending.value) {
    return
  }
  chatSending.value = true
  contactError.value = ''
  contactNotice.value = ''
  try {
    const next = chatConversation.value
      ? await api.sendPublicChatMessage(chatConversation.value.code, { content })
      : await api.createChatConversation({
          content,
          relatedPostSlug: selectedRelatedPostSlug.value || undefined,
        })
    await applyChatConversation(next)
    contactDraft.value = ''
    const latest = next.messages[next.messages.length - 1]
    contactNotice.value = latest?.deliveryMode === 'LEAVE_MESSAGE'
      ? '留言已保存，作者会在管理端看到。'
      : '消息已发送，作者在线时可以直接回复。'
  } catch (error: unknown) {
    contactError.value = errorText(error, '消息发送失败，请稍后重试。')
  } finally {
    chatSending.value = false
  }
}

onMounted(async () => {
  disposed = false
  await Promise.all([
    loadPageData(),
    sendViewerHeartbeat(),
  ])
  if (disposed) {
    return
  }
  presenceTimer = window.setInterval(loadPresence, 60_000)
  viewerTimer = window.setInterval(sendViewerHeartbeat, 60_000)
})

onUnmounted(() => {
  disposed = true
  unlockBodyScroll()
  stopChatRealtime()
  if (presenceTimer) {
    window.clearInterval(presenceTimer)
  }
  if (viewerTimer) {
    window.clearInterval(viewerTimer)
  }
})
</script>

<template>
  <div class="about-page">
    <section class="about-profile-stage" aria-labelledby="about-profile-title">
      <div class="about-profile-avatar">
        <img v-if="avatarUrl" :src="avatarUrl" :alt="`${displayName}的头像`" width="180" height="180" decoding="async" />
        <span v-else role="img" :aria-label="`${displayName}的头像占位符`">{{ profileInitial }}</span>
      </div>

      <div class="about-profile-copy">
        <h1 id="about-profile-title">{{ displayName }}</h1>
        <p v-if="profile?.slogan" class="about-profile-slogan">{{ profile.slogan }}</p>
        <p class="about-profile-bio">
          {{ profile?.bio || (profileError || '这位作者暂未填写个人简介。') }}
        </p>

        <ul v-if="profile?.email || profile?.location" class="about-profile-facts" aria-label="作者资料">
          <li v-if="profile?.location"><MapPin :size="17" aria-hidden="true" /> {{ profile.location }}</li>
          <li v-if="profile?.email"><Mail :size="17" aria-hidden="true" /> {{ profile.email }}</li>
        </ul>

        <aside class="about-presence-line" aria-labelledby="about-status-title" aria-live="polite">
          <span class="presence-icon" :class="{ online: isAuthorOnline }" aria-hidden="true">
            <Music v-if="isMusicActivity" :size="19" />
            <Wifi v-else-if="isAuthorOnline" :size="19" />
            <WifiOff v-else :size="19" />
          </span>
          <div class="about-presence-copy">
            <span id="about-status-title" class="about-presence-state" :class="{ online: isAuthorOnline }">
              {{ presenceStateLabel }}
            </span>
            <strong class="about-presence-activity">{{ activityText }}</strong>
            <time
              v-if="presenceTimeText && presence?.lastSeenAt"
              class="about-presence-time"
              :datetime="presence.lastSeenAt"
            >{{ presenceTimeText }}</time>
          </div>
          <span class="about-viewer-count">
            <UsersRound :size="16" aria-hidden="true" />
            {{ viewerCountText }} 人正在看
          </span>
        </aside>

        <div class="about-actions">
          <nav v-if="profile?.githubUrl || profile?.twitterUrl || profile?.rssUrl" class="about-socials" aria-label="作者的公开链接">
            <a v-if="profile?.githubUrl" :href="profile.githubUrl" target="_blank" rel="noopener noreferrer" aria-label="在新窗口打开 GitHub">
              <GitHubMark :size="18" /><span>GitHub</span>
            </a>
            <a v-if="profile?.twitterUrl" :href="profile.twitterUrl" target="_blank" rel="noopener noreferrer" aria-label="在新窗口打开 Twitter">
              <Send :size="18" aria-hidden="true" /><span>Twitter</span>
            </a>
            <a v-if="profile?.rssUrl" :href="profile.rssUrl" target="_blank" rel="noopener noreferrer" aria-label="在新窗口打开 RSS">
              <Rss :size="18" aria-hidden="true" /><span>RSS</span>
            </a>
          </nav>

          <button
            ref="contactTriggerRef"
            class="contact-entry-button about-contact-button"
            type="button"
            aria-haspopup="dialog"
            aria-controls="contact-dialog"
            :aria-expanded="contactDialogOpen"
            :title="contactActionLabel"
            @click="openContactDialog"
          >
            <MessageCircle v-if="isAuthorOnline" :size="18" aria-hidden="true" />
            <PencilLine v-else :size="18" aria-hidden="true" />
            <span>{{ contactActionLabel }}</span>
          </button>
        </div>
      </div>
    </section>

    <div v-if="contactDialogOpen" class="contact-dialog-backdrop" @click.self="closeContactDialog">
      <section
        id="contact-dialog"
        ref="contactDialogRef"
        class="contact-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="contact-dialog-title"
        aria-describedby="contact-dialog-hint"
        tabindex="-1"
        @keydown="handleContactDialogKeydown"
      >
        <header class="contact-dialog-header">
          <div class="contact-dialog-heading">
            <h3 id="contact-dialog-title">{{ contactActionLabel }}</h3>
            <span class="contact-chat-presence" :class="{ online: isAuthorOnline }" aria-live="polite">
              {{ contactStatusLabel }}
            </span>
          </div>
          <button class="contact-dialog-close" type="button" aria-label="关闭聊天窗口" @click="closeContactDialog">
            <X :size="18" aria-hidden="true" />
          </button>
        </header>

        <form class="contact-chat" @submit.prevent="submitContact">
          <div ref="contactStreamRef" class="contact-chat-stream" aria-label="聊天内容" aria-live="polite">
            <p class="contact-chat-day">今天</p>
            <article class="contact-chat-row contact-chat-row--author">
              <span class="contact-chat-avatar contact-chat-avatar--author">
                <img
                  v-if="avatarUrl"
                  :src="avatarUrl"
                  :alt="`${displayName}的头像`"
                  width="40"
                  height="40"
                  decoding="async"
                />
                <span v-else role="img" :aria-label="`${displayName}的头像占位符`">{{ profileInitial }}</span>
              </span>
              <div class="contact-chat-bubble contact-chat-bubble--author">
                <strong>{{ displayName }}</strong>
                <p id="contact-dialog-hint">{{ contactDialogHint }}</p>
                <small>{{ isAuthorOnline ? '现在在线' : '暂时离线' }}</small>
              </div>
            </article>
            <p class="contact-chat-system" :class="{ offline: !isAuthorOnline }">
              <template v-if="chatConversation">匿名会话已建立，新的回复会继续保存在这里</template>
              <template v-else>{{ isAuthorOnline ? '你将以匿名访客身份开始实时对话' : '作者当前不在线，发送内容将作为留言保存' }}</template>
            </p>

            <article
              v-for="message in chatConversation?.messages || []"
              :key="message.id"
              class="contact-chat-row contact-chat-message-row"
              :class="message.sender === 'AUTHOR' ? 'contact-chat-row--author' : 'contact-chat-row--visitor'"
            >
              <span v-if="message.sender === 'AUTHOR'" class="contact-chat-avatar contact-chat-avatar--author">
                <img
                  v-if="avatarUrl"
                  :src="avatarUrl"
                  :alt="`${displayName}的头像`"
                  width="40"
                  height="40"
                  decoding="async"
                />
                <span v-else role="img" :aria-label="`${displayName}的头像占位符`">{{ profileInitial }}</span>
              </span>
              <div
                class="contact-chat-bubble"
                :class="message.sender === 'AUTHOR' ? 'contact-chat-bubble--author' : 'contact-chat-bubble--visitor'"
              >
                <strong>{{ message.sender === 'AUTHOR' ? displayName : '匿名访客' }}</strong>
                <p>{{ message.content }}</p>
                <small>
                  {{ message.deliveryMode === 'LEAVE_MESSAGE' ? '离线留言' : message.sender === 'AUTHOR' ? '作者回复' : '在线消息' }}
                  · {{ formatChatTime(message.createdAt) }}
                </small>
              </div>
              <span
                v-if="message.sender === 'VISITOR'"
                class="contact-chat-avatar contact-chat-avatar--visitor"
                role="img"
                aria-label="匿名访客头像"
              >
                <UserRound :size="22" aria-hidden="true" />
              </span>
            </article>

            <div v-if="chatConversation" class="contact-chat-code-card">
              <KeyRound :size="15" aria-hidden="true" />
              <span>会话码</span>
              <code>{{ formattedConversationCode }}</code>
              <button type="button" title="复制会话码" aria-label="复制会话码" @click="copyConversationCode">
                <Copy :size="14" aria-hidden="true" />
              </button>
            </div>

            <div v-else class="contact-chat-recovery">
              <button type="button" class="contact-chat-recovery-toggle" @click="recoveryOpen = !recoveryOpen">
                <KeyRound :size="14" aria-hidden="true" />
                {{ recoveryOpen ? '收起会话找回' : '已有会话？使用会话码找回' }}
              </button>
              <div v-if="recoveryOpen" class="contact-chat-recovery-form">
                <label for="contact-recovery-code">会话码</label>
                <input
                  id="contact-recovery-code"
                  v-model="recoveryCode"
                  name="conversationCode"
                  type="text"
                  inputmode="text"
                  autocomplete="off"
                  placeholder="XXXX-XXXX-XXXX-XXXX…"
                  :disabled="chatLoading"
                  @keydown.enter.prevent="recoverConversation"
                />
                <button type="button" :disabled="chatLoading" @click="recoverConversation">
                  {{ chatLoading ? '查找中…' : '找回' }}
                </button>
              </div>
            </div>
          </div>

          <label class="contact-chat-context" for="contact-related-post">
            <Link2 :size="15" aria-hidden="true" />
            <span>聊天上下文</span>
            <select
              id="contact-related-post"
              v-model="selectedRelatedPostSlug"
              name="relatedPostSlug"
              autocomplete="off"
              :disabled="relatedPosts.length === 0 || Boolean(chatConversation)"
            >
              <option value="">{{ relatedPosts.length ? '不关联具体博客' : '暂无可关联博客' }}</option>
              <option v-for="post in relatedPosts" :key="post.id" :value="post.slug">
                {{ post.title }}
              </option>
            </select>
          </label>

          <div class="contact-chat-row contact-chat-row--visitor">
            <label class="contact-chat-composer" for="contact-message">
              <span class="contact-chat-composer-title">匿名访客</span>
              <textarea
                id="contact-message"
                ref="contactMessageRef"
                v-model="contactDraft"
                name="message"
                autocomplete="off"
                :placeholder="contactPlaceholder"
                maxlength="2000"
                :disabled="chatSending || chatLoading"
                :aria-invalid="contactError ? 'true' : 'false'"
                :aria-describedby="contactError ? 'contact-message-error' : undefined"
                rows="4"
                @input="contactError = ''; contactNotice = ''"
              />
            </label>
            <span class="contact-chat-avatar contact-chat-avatar--visitor" role="img" aria-label="匿名访客头像">
              <UserRound :size="22" aria-hidden="true" />
            </span>
          </div>
          <p v-if="contactError" id="contact-message-error" class="contact-dialog-error" role="alert">
            {{ contactError }}
          </p>
          <p v-else-if="contactNotice" class="contact-dialog-success" role="status">
            {{ contactNotice }}
          </p>
          <footer class="contact-chat-actions">
            <span class="contact-chat-delivery-note">
              <CheckCircle2 :size="15" aria-hidden="true" />
              {{ contactDeliveryHint }}
            </span>
            <button type="submit" class="primary-button contact-chat-send" :disabled="chatSending || chatLoading">
              <CheckCircle2 v-if="chatSending" :size="16" aria-hidden="true" />
              <Send v-else-if="isAuthorOnline" :size="16" aria-hidden="true" />
              <PencilLine v-else :size="16" aria-hidden="true" />
              {{ chatSending ? '发送中…' : contactSubmitLabel }}
            </button>
          </footer>
        </form>
      </section>
    </div>
  </div>
</template>
