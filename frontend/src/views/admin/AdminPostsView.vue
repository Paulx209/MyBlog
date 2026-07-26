<script setup lang="ts">
import {
  CheckCircle2,
  FilePlus2,
  LoaderCircle,
  PencilLine,
  Send,
  Trash2,
  XCircle,
} from '@lucide/vue'
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'

import { api, type PostStatus, type PostSummaryResponse } from '@/services/api'

type PostFilter = 'ALL' | PostStatus

interface Feedback {
  kind: 'success' | 'error'
  text: string
}

const posts = ref<PostSummaryResponse[]>([])
const loading = ref(true)
const actingId = ref<number | null>(null)
const filter = ref<PostFilter>('ALL')
const loadError = ref('')
const feedback = ref<Feedback | null>(null)

const filteredPosts = computed(() =>
  posts.value.filter((post) => filter.value === 'ALL' || post.status === filter.value),
)

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    posts.value = await api.posts()
  } catch (error: unknown) {
    posts.value = []
    loadError.value = errorText(error, '文章列表加载失败，请稍后重试。')
  } finally {
    loading.value = false
  }
}

async function togglePublish(post: PostSummaryResponse) {
  actingId.value = post.id
  feedback.value = null
  try {
    const updated = post.status === 'PUBLISHED'
      ? await api.unpublishPost(post.id)
      : await api.publishPost(post.id)
    posts.value = posts.value.map((item) => item.id === updated.id ? updated : item)
    feedback.value = {
      kind: 'success',
      text: updated.status === 'PUBLISHED' ? '文章已发布' : '文章已下架',
    }
  } catch (error: unknown) {
    feedback.value = { kind: 'error', text: errorText(error, '文章状态更新失败，请重试。') }
  } finally {
    actingId.value = null
  }
}

async function deletePost(post: PostSummaryResponse) {
  if (!window.confirm(`确认永久删除《${post.title}》吗？此操作不可恢复。`)) {
    return
  }
  actingId.value = post.id
  feedback.value = null
  try {
    await api.deletePost(post.id)
    posts.value = posts.value.filter((item) => item.id !== post.id)
    feedback.value = { kind: 'success', text: '文章已删除' }
  } catch (error: unknown) {
    feedback.value = { kind: 'error', text: errorText(error, '文章删除失败，请重试。') }
  } finally {
    actingId.value = null
  }
}

function errorText(error: unknown, fallback: string) {
  return error instanceof Error && error.message.trim() ? error.message : fallback
}

function formatDate(value?: string | null) {
  if (!value) {
    return '-'
  }
  return value.replace('T', ' ').slice(0, 16)
}

onMounted(() => {
  void load()
})
</script>

<template>
  <section class="admin-card posts-list-page">
    <div class="panel-heading">
      <div>
        <h2>文章管理</h2>
        <p>管理草稿和已发布文章；写作在独立页面完成。</p>
      </div>
      <div class="post-list-actions">
        <div class="segmented" role="group" aria-label="按文章状态筛选">
          <button :class="{ active: filter === 'ALL' }" type="button" :aria-pressed="filter === 'ALL'" @click="filter = 'ALL'">全部</button>
          <button :class="{ active: filter === 'PUBLISHED' }" type="button" :aria-pressed="filter === 'PUBLISHED'" @click="filter = 'PUBLISHED'">已发布</button>
          <button :class="{ active: filter === 'DRAFT' }" type="button" :aria-pressed="filter === 'DRAFT'" @click="filter = 'DRAFT'">草稿</button>
        </div>
        <RouterLink class="primary-button" to="/admin/posts/new">
          <FilePlus2 :size="17" aria-hidden="true" />
          写一篇文章
        </RouterLink>
      </div>
    </div>

    <p
      v-if="feedback"
      :class="feedback.kind === 'error' ? 'form-error' : 'form-success'"
      :role="feedback.kind === 'error' ? 'alert' : 'status'"
    >
      {{ feedback.text }}
    </p>

    <table class="admin-table" :aria-busy="loading">
      <caption class="visually-hidden">文章管理列表</caption>
      <thead>
        <tr>
          <th>标题</th>
          <th>分类</th>
          <th>状态</th>
          <th>更新时间</th>
          <th>操作</th>
        </tr>
      </thead>
      <tbody>
        <tr v-if="loading">
          <td colspan="5" role="status">正在加载文章…</td>
        </tr>
        <tr v-else-if="loadError">
          <td colspan="5">
            <p class="admin-inline-error" role="alert">{{ loadError }}</p>
            <button class="inline-action" type="button" @click="load">重新加载</button>
          </td>
        </tr>
        <tr v-else-if="filteredPosts.length === 0">
          <td colspan="5">
            <template v-if="posts.length === 0">
              还没有文章。
              <RouterLink class="inline-action" to="/admin/posts/new">写第一篇文章</RouterLink>
            </template>
            <template v-else>
              当前筛选下暂无文章。
              <button class="inline-action" type="button" @click="filter = 'ALL'">查看全部</button>
            </template>
          </td>
        </tr>
        <template v-else>
          <tr v-for="post in filteredPosts" :key="post.id">
            <td>
              <strong>{{ post.title }}</strong>
              <small>{{ post.slug }}</small>
            </td>
            <td>{{ post.category?.name || '-' }}</td>
            <td>
              <span class="status-pill" :class="post.status.toLowerCase()">
                {{ post.status === 'PUBLISHED' ? '已发布' : '草稿' }}
              </span>
            </td>
            <td>{{ formatDate(post.updatedAt || post.createdAt) }}</td>
            <td>
              <div class="table-actions">
                <RouterLink class="inline-action" :to="`/admin/posts/${post.id}/edit`">
                  <PencilLine :size="16" aria-hidden="true" />
                  编辑
                </RouterLink>
                <button class="inline-action" type="button" :disabled="actingId !== null" @click="togglePublish(post)">
                  <LoaderCircle v-if="actingId === post.id" :size="16" class="spin" aria-hidden="true" />
                  <XCircle v-else-if="post.status === 'PUBLISHED'" :size="16" aria-hidden="true" />
                  <CheckCircle2 v-else :size="16" aria-hidden="true" />
                  {{ post.status === 'PUBLISHED' ? '下架' : '发布' }}
                </button>
                <button class="inline-action danger" type="button" :disabled="actingId !== null" @click="deletePost(post)">
                  <Trash2 :size="16" aria-hidden="true" />
                  删除
                </button>
              </div>
            </td>
          </tr>
        </template>
      </tbody>
    </table>
  </section>
</template>
