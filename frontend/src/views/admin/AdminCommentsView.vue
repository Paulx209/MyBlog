<script setup lang="ts">
import { Check, EyeOff, Filter, MessageCircle, Trash2, XCircle } from '@lucide/vue'
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'

import { api, type AdminCommentResponse, type CommentStatus } from '@/services/api'

type CommentAction = 'approve' | 'hide' | 'reject' | 'delete'

interface Feedback {
  kind: 'success' | 'error'
  text: string
}

const statusOptions: Array<{ label: string; value: CommentStatus | '' }> = [
  { label: '全部', value: '' },
  { label: '待审', value: 'PENDING' },
  { label: '已通过', value: 'APPROVED' },
  { label: '已隐藏', value: 'HIDDEN' },
  { label: '已拒绝', value: 'REJECTED' },
]

const comments = ref<AdminCommentResponse[]>([])
const statusFilter = ref<CommentStatus | ''>('PENDING')
const loading = ref(true)
const loadError = ref('')
const busyId = ref<number | null>(null)
const feedback = ref<Feedback | null>(null)

const filteredComments = computed(() => comments.value.filter((comment) =>
  !statusFilter.value || comment.status === statusFilter.value))
const pendingCount = computed(() => comments.value.filter((comment) => comment.status === 'PENDING').length)
const pendingCountText = computed(() => loading.value || loadError.value ? '—' : String(pendingCount.value))

const statusActions = {
  approve: api.approveComment,
  hide: api.hideComment,
  reject: api.rejectComment,
} satisfies Record<Exclude<CommentAction, 'delete'>, (id: number) => Promise<AdminCommentResponse>>

const actionLabels = {
  approve: '评论已通过',
  hide: '评论已隐藏',
  reject: '评论已拒绝',
  delete: '评论已删除',
} satisfies Record<CommentAction, string>

function statusLabel(status: CommentStatus) {
  return {
    PENDING: '待审',
    APPROVED: '已通过',
    HIDDEN: '已隐藏',
    REJECTED: '已拒绝',
  }[status]
}

function formatDate(value?: string | null) {
  if (!value) {
    return '-'
  }
  return value.replace('T', ' ').slice(0, 16)
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    comments.value = await api.comments()
  } catch (error: unknown) {
    comments.value = []
    loadError.value = errorText(error, '评论列表加载失败，请稍后重试。')
  } finally {
    loading.value = false
  }
}

async function runAction(comment: AdminCommentResponse, action: CommentAction) {
  if (action === 'delete' && !window.confirm(
    `确认永久删除 ${comment.authorName} 在《${comment.postTitle}》下的评论吗？此操作不可恢复。`,
  )) {
    return
  }
  busyId.value = comment.id
  feedback.value = null
  try {
    if (action === 'delete') {
      await api.deleteComment(comment.id)
      comments.value = comments.value.filter((item) => item.id !== comment.id)
    } else {
      const updated = await statusActions[action](comment.id)
      comments.value = comments.value.map((item) => item.id === updated.id ? updated : item)
    }
    feedback.value = { kind: 'success', text: actionLabels[action] }
  } catch (error: unknown) {
    feedback.value = {
      kind: 'error',
      text: errorText(error, `${actionLabels[action]}失败，请重试。`),
    }
  } finally {
    busyId.value = null
  }
}

function errorText(error: unknown, fallback: string) {
  return error instanceof Error && error.message.trim() ? error.message : fallback
}

onMounted(() => {
  void load()
})
</script>

<template>
  <div class="admin-list-page comments-admin-page">
    <section class="admin-card comments-admin-head">
      <div>
        <span class="section-kicker"><MessageCircle :size="16" aria-hidden="true" /> 评论管理</span>
        <h2>审核读者评论</h2>
        <p>模型会先给出分流结果，人工操作始终优先。</p>
      </div>
      <label class="comments-filter" for="comment-status-filter">
        <Filter :size="16" aria-hidden="true" />
        <span class="visually-hidden">按评论状态筛选</span>
        <select id="comment-status-filter" v-model="statusFilter" name="commentStatus" aria-controls="admin-comments-table">
          <option v-for="option in statusOptions" :key="option.value || 'ALL'" :value="option.value">{{ option.label }}</option>
        </select>
      </label>
    </section>

    <section class="admin-card table-card">
      <div class="panel-heading">
        <h2>评论列表</h2>
        <span>{{ pendingCountText }} 条待处理</span>
      </div>
      <p
        v-if="feedback"
        :class="feedback.kind === 'error' ? 'form-error' : 'form-success'"
        :role="feedback.kind === 'error' ? 'alert' : 'status'"
      >
        {{ feedback.text }}
      </p>
      <table id="admin-comments-table" class="admin-table comments-table" :aria-busy="loading">
        <caption class="visually-hidden">评论审核列表</caption>
        <thead>
          <tr>
            <th>文章</th>
            <th>评论人</th>
            <th>内容</th>
            <th>模型审核</th>
            <th>状态</th>
            <th>提交时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="loading">
            <td colspan="7" role="status">正在加载评论…</td>
          </tr>
          <tr v-else-if="loadError">
            <td colspan="7">
              <p class="admin-inline-error" role="alert">{{ loadError }}</p>
              <button class="inline-action" type="button" @click="load">重新加载</button>
            </td>
          </tr>
          <tr v-else-if="filteredComments.length === 0">
            <td colspan="7">
              <template v-if="comments.length === 0">暂无评论。</template>
              <template v-else>
                当前筛选条件下没有评论。
                <button class="inline-action" type="button" @click="statusFilter = ''">查看全部</button>
              </template>
            </td>
          </tr>
          <template v-else>
            <tr v-for="comment in filteredComments" :key="comment.id" :aria-busy="busyId === comment.id">
              <td>
                <RouterLink
                  :to="`/posts/${comment.postSlug}`"
                  target="_blank"
                  rel="noopener noreferrer"
                  :aria-label="`在新窗口查看文章：${comment.postTitle}`"
                >
                  {{ comment.postTitle }}
                </RouterLink>
                <small v-if="comment.parentId">回复 #{{ comment.parentId }}</small>
              </td>
              <td>
                <strong>{{ comment.authorName }}</strong>
                <small>{{ comment.authorEmail }}</small>
                <small>{{ comment.ipAddress }}</small>
              </td>
              <td class="comment-summary-cell">{{ comment.content }}</td>
              <td>
                <strong>{{ comment.moderationVerdict || 'REVIEW' }}</strong>
                <small>{{ comment.moderationRiskLevel || 'UNKNOWN' }} · {{ comment.moderationProvider || '-' }}</small>
                <small>{{ comment.moderationReason || '-' }}</small>
              </td>
              <td>
                <span class="status-pill" :class="`comment-${comment.status.toLowerCase()}`">{{ statusLabel(comment.status) }}</span>
                <small v-if="comment.manualOverride">人工改判</small>
              </td>
              <td>{{ formatDate(comment.createdAt) }}</td>
              <td>
                <div class="table-actions">
                  <button class="ghost-icon" type="button" title="通过" :aria-label="`通过 ${comment.authorName} 的评论`" :disabled="busyId !== null" @click="runAction(comment, 'approve')">
                    <Check :size="16" aria-hidden="true" />
                  </button>
                  <button class="ghost-icon" type="button" title="隐藏" :aria-label="`隐藏 ${comment.authorName} 的评论`" :disabled="busyId !== null" @click="runAction(comment, 'hide')">
                    <EyeOff :size="16" aria-hidden="true" />
                  </button>
                  <button class="ghost-icon" type="button" title="拒绝" :aria-label="`拒绝 ${comment.authorName} 的评论`" :disabled="busyId !== null" @click="runAction(comment, 'reject')">
                    <XCircle :size="16" aria-hidden="true" />
                  </button>
                  <button class="ghost-icon danger" type="button" title="删除" :aria-label="`删除 ${comment.authorName} 的评论`" :disabled="busyId !== null" @click="runAction(comment, 'delete')">
                    <Trash2 :size="16" aria-hidden="true" />
                  </button>
                </div>
              </td>
            </tr>
          </template>
        </tbody>
      </table>
    </section>
  </div>
</template>
