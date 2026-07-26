<script setup lang="ts">
import { ChevronDown, LoaderCircle, MessageCircle, Reply, RotateCw, Send, X } from '@lucide/vue'
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'

import {
  api,
  ApiError,
  type CommentRequest,
  type PublicCommentResponse,
} from '@/services/api'

interface CommentDraft {
  authorName: string
  authorEmail: string
  content: string
}

interface Feedback {
  type: 'success' | 'error'
  message: string
}

const props = defineProps<{
  slug: string
}>()

const expanded = ref(false)
const loading = ref(false)
const loaded = ref(false)
const comments = ref<PublicCommentResponse[]>([])
const loadError = ref('')
const feedback = ref<Feedback | null>(null)
const activeReplyId = ref<number | null>(null)
const submittingKey = ref<number | 'root' | null>(null)
let postVersion = 0
let loadRequestId = 0
let loadController: AbortController | null = null
let submitController: AbortController | null = null

const rootDraft = reactive<CommentDraft>({
  authorName: '',
  authorEmail: '',
  content: '',
})

const replyDraft = reactive<CommentDraft>({
  authorName: '',
  authorEmail: '',
  content: '',
})

const panelId = computed(() => `post-comments-${props.slug.replace(/[^a-z0-9_-]/gi, '-')}`)
const sectionTitleId = computed(() => `${panelId.value}-title`)
const totalCount = computed(() => countComments(comments.value))

const commentTimeFormatter = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
})

function countComments(items: PublicCommentResponse[]): number {
  return items.reduce((total, item) => total + 1 + countComments(item.replies), 0)
}

function formatCommentTime(value?: string | null) {
  if (!value) {
    return ''
  }
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : commentTimeFormatter.format(date)
}

function resetForPost() {
  postVersion += 1
  loadController?.abort()
  submitController?.abort()
  loadController = null
  submitController = null
  expanded.value = false
  loading.value = false
  loaded.value = false
  comments.value = []
  loadError.value = ''
  feedback.value = null
  activeReplyId.value = null
  submittingKey.value = null
  rootDraft.content = ''
  replyDraft.content = ''
}

async function loadComments(force = false) {
  if ((loading.value && !force) || (loaded.value && !force)) {
    return
  }

  loadController?.abort()
  const controller = new AbortController()
  loadController = controller
  const slug = props.slug
  const version = postVersion
  const requestId = ++loadRequestId
  loading.value = true
  loadError.value = ''
  try {
    const result = await api.publicComments(slug, controller.signal)
    if (controller.signal.aborted || version !== postVersion || slug !== props.slug || requestId !== loadRequestId) {
      return
    }
    comments.value = result
    loaded.value = true
  } catch (error: unknown) {
    if (controller.signal.aborted || version !== postVersion || slug !== props.slug) {
      return
    }
    loadError.value = error instanceof ApiError ? error.message : '评论加载失败，请稍后再试。'
  } finally {
    if (version === postVersion && slug === props.slug && requestId === loadRequestId) {
      loading.value = false
    }
    if (loadController === controller) {
      loadController = null
    }
  }
}

async function toggleComments() {
  expanded.value = !expanded.value
  if (expanded.value) {
    await loadComments()
  }
}

function beginReply(commentId: number) {
  feedback.value = null
  activeReplyId.value = commentId
  replyDraft.authorName = replyDraft.authorName || rootDraft.authorName
  replyDraft.authorEmail = replyDraft.authorEmail || rootDraft.authorEmail
  replyDraft.content = ''
}

function cancelReply() {
  activeReplyId.value = null
  replyDraft.content = ''
}

function submissionKey(parentId?: number | null) {
  return parentId ?? 'root'
}

async function submitComment(draft: CommentDraft, parentId?: number | null) {
  const payload: CommentRequest = {
    parentId: parentId ?? null,
    authorName: draft.authorName.trim(),
    authorEmail: draft.authorEmail.trim(),
    content: draft.content.trim(),
  }

  if (!payload.authorName || !payload.authorEmail || payload.content.length < 2) {
    feedback.value = {
      type: 'error',
      message: '请填写昵称、邮箱，并输入至少 2 个字的评论内容。',
    }
    return
  }

  const key = submissionKey(parentId)
  submitController?.abort()
  const controller = new AbortController()
  submitController = controller
  const slug = props.slug
  const version = postVersion
  submittingKey.value = key
  feedback.value = null
  try {
    const result = await api.submitComment(slug, payload, controller.signal)
    if (controller.signal.aborted || version !== postVersion || slug !== props.slug) {
      return
    }
    feedback.value = {
      type: result.status === 'REJECTED' ? 'error' : 'success',
      message: result.message,
    }

    rootDraft.authorName = payload.authorName
    rootDraft.authorEmail = payload.authorEmail
    replyDraft.authorName = payload.authorName
    replyDraft.authorEmail = payload.authorEmail
    draft.content = ''

    if (parentId) {
      activeReplyId.value = null
    }
    if (result.status === 'APPROVED') {
      await loadComments(true)
    }
  } catch (error: unknown) {
    if (controller.signal.aborted || version !== postVersion || slug !== props.slug) {
      return
    }
    feedback.value = {
      type: 'error',
      message: error instanceof ApiError ? error.message : '评论提交失败，请稍后再试。',
    }
  } finally {
    if (version === postVersion && slug === props.slug) {
      submittingKey.value = null
    }
    if (submitController === controller) {
      submitController = null
    }
  }
}

watch(() => props.slug, resetForPost)

onBeforeUnmount(() => {
  postVersion += 1
  loadController?.abort()
  submitController?.abort()
})
</script>

<template>
  <section class="post-comments" :aria-labelledby="sectionTitleId">
    <button
      class="comments-toggle"
      type="button"
      :aria-controls="panelId"
      :aria-expanded="expanded"
      @click="toggleComments"
    >
      <span class="comments-toggle-icon" aria-hidden="true">
        <MessageCircle :size="16" />
      </span>
      <span>评论</span>
      <small>{{ loaded ? `${totalCount} 条讨论` : '展开讨论' }}</small>
      <ChevronDown :size="15" class="comments-toggle-chevron" :class="{ open: expanded }" />
    </button>

    <div v-if="expanded" :id="panelId" class="comments-panel">
      <div class="comments-panel-head">
        <div>
          <strong :id="sectionTitleId">文章讨论</strong>
          <span>{{ loaded ? `${totalCount} 条公开评论` : '正在读取评论' }}</span>
        </div>
        <button
          v-if="loaded"
          class="comment-refresh"
          type="button"
          :disabled="loading"
          aria-label="刷新评论"
          title="刷新评论"
          @click="loadComments(true)"
        >
          <LoaderCircle v-if="loading" :size="15" class="spin" />
          <RotateCw v-else :size="15" />
        </button>
      </div>

      <p
        v-if="feedback"
        class="comment-feedback"
        :class="feedback.type"
        :role="feedback.type === 'error' ? 'alert' : 'status'"
        aria-live="polite"
      >
        {{ feedback.message }}
      </p>

      <div v-if="loading && !loaded" class="comments-loading" aria-live="polite">
        <LoaderCircle :size="18" class="spin" />
        正在加载讨论…
      </div>

      <div v-else-if="loadError" class="comments-load-error" role="alert">
        <span>{{ loadError }}</span>
        <button type="button" @click="loadComments(true)">重新加载</button>
      </div>

      <template v-else-if="loaded">
        <div v-if="comments.length === 0" class="comments-empty">
          暂时还没有公开评论，来留下第一条讨论吧。
        </div>

        <div v-else class="comment-thread-list">
          <article v-for="comment in comments" :key="comment.id" class="comment-item">
            <header>
              <strong>{{ comment.authorName }}</strong>
              <span>{{ comment.ipDisplay }}</span>
              <small>{{ formatCommentTime(comment.createdAt) }}</small>
            </header>
            <p>{{ comment.content }}</p>
            <button class="comment-reply-button" type="button" @click="beginReply(comment.id)">
              <Reply :size="14" />
              回复
            </button>

            <form
              v-if="activeReplyId === comment.id"
              class="comment-form reply-form"
              @submit.prevent="submitComment(replyDraft, comment.id)"
            >
              <div class="comment-form-head">
                <div>
                  <strong>回复 {{ comment.authorName }}</strong>
                  <small>审核通过后会显示在这条评论下方。</small>
                </div>
                <button type="button" aria-label="取消回复" title="取消回复" @click="cancelReply">
                  <X :size="16" />
                </button>
              </div>
              <div class="comment-form-grid">
                <label>
                  <span>昵称</span>
                  <input
                    v-model="replyDraft.authorName"
                    name="replyAuthorName"
                    autocomplete="name"
                    required
                    maxlength="64"
                    placeholder="怎么称呼你…"
                  />
                </label>
                <label>
                  <span>邮箱</span>
                  <input
                    v-model="replyDraft.authorEmail"
                    name="replyAuthorEmail"
                    type="email"
                    autocomplete="email"
                    required
                    maxlength="160"
                    placeholder="仅用于审核，不会公开…"
                  />
                </label>
              </div>
              <label>
                <span>回复内容</span>
                <textarea
                  v-model="replyDraft.content"
                  name="replyContent"
                  rows="4"
                  required
                  minlength="2"
                  maxlength="1000"
                  placeholder="写下你的回复…"
                />
              </label>
              <button
                class="comment-submit"
                type="submit"
                :disabled="submittingKey === comment.id"
              >
                <LoaderCircle v-if="submittingKey === comment.id" :size="15" class="spin" />
                <Send v-else :size="15" />
                {{ submittingKey === comment.id ? '提交中…' : '提交回复' }}
              </button>
            </form>

            <div v-if="comment.replies.length" class="comment-replies">
              <article
                v-for="reply in comment.replies"
                :key="reply.id"
                class="comment-item reply"
              >
                <header>
                  <strong>{{ reply.authorName }}</strong>
                  <span>{{ reply.ipDisplay }}</span>
                  <small>{{ formatCommentTime(reply.createdAt) }}</small>
                </header>
                <p>{{ reply.content }}</p>
              </article>
            </div>
          </article>
        </div>

        <form class="comment-form comment-form--root" @submit.prevent="submitComment(rootDraft)">
          <div class="comment-form-head">
            <div>
              <strong>加入讨论</strong>
              <small>邮箱只用于审核与识别，不会在页面公开。</small>
            </div>
          </div>
          <div class="comment-form-grid">
            <label>
              <span>昵称</span>
              <input
                v-model="rootDraft.authorName"
                name="authorName"
                autocomplete="name"
                required
                maxlength="64"
                placeholder="怎么称呼你…"
              />
            </label>
            <label>
              <span>邮箱</span>
              <input
                v-model="rootDraft.authorEmail"
                name="authorEmail"
                type="email"
                autocomplete="email"
                required
                maxlength="160"
                placeholder="you@example.com…"
              />
            </label>
          </div>
          <label>
            <span>评论内容</span>
            <textarea
              v-model="rootDraft.content"
              name="content"
              rows="5"
              required
              minlength="2"
              maxlength="1000"
              placeholder="分享你的想法、问题或补充…"
            />
          </label>
          <div class="comment-form-actions">
            <small>评论会经过内容审核，通过后公开展示。</small>
            <button class="comment-submit" type="submit" :disabled="submittingKey === 'root'">
              <LoaderCircle v-if="submittingKey === 'root'" :size="15" class="spin" />
              <Send v-else :size="15" />
              {{ submittingKey === 'root' ? '提交中…' : '提交评论' }}
            </button>
          </div>
        </form>
      </template>
    </div>
  </section>
</template>
