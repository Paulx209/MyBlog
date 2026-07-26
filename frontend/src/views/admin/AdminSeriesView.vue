<script setup lang="ts">
import {
  ArrowDown,
  ArrowUp,
  BookOpen,
  ExternalLink,
  ImagePlus,
  LoaderCircle,
  Plus,
  Save,
  Trash2,
  Unlink,
} from '@lucide/vue'
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { onBeforeRouteLeave, RouterLink } from 'vue-router'

import {
  api,
  ApiError,
  type AdminSeriesDetailResponse,
  type AdminSeriesSummaryResponse,
  type PostSummaryResponse,
  type SeriesProgressStatus,
  type SeriesRequest,
} from '@/services/api'
import { slugify } from '@/services/slug'

interface Feedback {
  kind: 'success' | 'error'
  text: string
}

const seriesItems = ref<AdminSeriesSummaryResponse[]>([])
const selectedId = ref<number | null>(null)
const detail = ref<AdminSeriesDetailResponse | null>(null)
const availablePosts = ref<PostSummaryResponse[]>([])
const selectedPostId = ref<number | ''>('')
const loading = ref(true)
const detailLoading = ref(false)
const busyAction = ref('')
const feedback = ref<Feedback | null>(null)
const savedFormSnapshot = ref('')
let detailRequestId = 0

const form = reactive({
  title: '',
  slug: '',
  description: '',
  coverUrl: '',
  progressStatus: 'ONGOING' as SeriesProgressStatus,
})
savedFormSnapshot.value = formSnapshot()

const isCreating = computed(() => selectedId.value === null)
const isDirty = computed(() => formSnapshot() !== savedFormSnapshot.value)
const selectedSummary = computed(() => seriesItems.value.find((item) => item.id === selectedId.value) || null)
const chapterCountText = computed(() => {
  if (!detail.value) {
    return '0 章'
  }
  return `${detail.value.publishedChapterCount} / ${detail.value.totalChapterCount} 章已发布`
})

function errorText(error: unknown, fallback: string) {
  return error instanceof ApiError && error.message ? error.message : fallback
}

function formSnapshot() {
  return JSON.stringify({
    title: form.title,
    slug: form.slug,
    description: form.description,
    coverUrl: form.coverUrl,
    progressStatus: form.progressStatus,
  })
}

function markFormSaved() {
  savedFormSnapshot.value = formSnapshot()
}

function confirmDiscardChanges() {
  return !isDirty.value || window.confirm('专栏信息还有未保存修改，确定放弃吗？')
}

function requireSavedForm() {
  if (!isDirty.value) {
    return true
  }
  feedback.value = { kind: 'error', text: '请先保存专栏基本信息，再调整发布状态或章节。' }
  return false
}

function resetForm() {
  Object.assign(form, {
    title: '',
    slug: '',
    description: '',
    coverUrl: '',
    progressStatus: 'ONGOING' as SeriesProgressStatus,
  })
  markFormSaved()
}

function applyDetail(value: AdminSeriesDetailResponse) {
  detail.value = value
  selectedId.value = value.id
  Object.assign(form, {
    title: value.title,
    slug: value.slug,
    description: value.description || '',
    coverUrl: value.coverUrl || '',
    progressStatus: value.progressStatus,
  })
  markFormSaved()
}

function beginCreate() {
  if (!confirmDiscardChanges()) {
    return
  }
  detailRequestId += 1
  selectedId.value = null
  detail.value = null
  availablePosts.value = []
  selectedPostId.value = ''
  feedback.value = null
  resetForm()
}

async function refreshList() {
  seriesItems.value = await api.seriesList()
}

async function selectSeries(id: number) {
  if (selectedId.value === id && detail.value) {
    return
  }
  if (!confirmDiscardChanges()) {
    return
  }
  const requestId = ++detailRequestId
  selectedId.value = id
  detailLoading.value = true
  feedback.value = null
  try {
    const [seriesDetail, posts] = await Promise.all([
      api.series(id),
      api.availableSeriesPosts(),
    ])
    if (requestId !== detailRequestId) {
      return
    }
    applyDetail(seriesDetail)
    availablePosts.value = posts
    selectedPostId.value = ''
  } catch (error) {
    if (requestId === detailRequestId) {
      feedback.value = { kind: 'error', text: errorText(error, '专栏详情加载失败，请重试。') }
    }
  } finally {
    if (requestId === detailRequestId) {
      detailLoading.value = false
    }
  }
}

function syncSlug() {
  if (!form.slug.trim()) {
    form.slug = slugify(form.title)
  }
}

function requestBody(): SeriesRequest {
  return {
    title: form.title.trim(),
    slug: form.slug.trim(),
    description: form.description.trim(),
    coverUrl: form.coverUrl.trim(),
    status: detail.value?.status || 'DRAFT',
    progressStatus: form.progressStatus,
  }
}

async function saveSeries() {
  syncSlug()
  if (!form.title.trim() || !form.slug.trim()) {
    feedback.value = { kind: 'error', text: '请填写专栏名称和 Slug。' }
    return
  }

  busyAction.value = 'save'
  feedback.value = null
  const creating = isCreating.value
  try {
    const saved = creating
      ? await api.createSeries(requestBody())
      : await api.updateSeries(selectedId.value as number, requestBody())
    applyDetail(saved)
    await refreshList()
    availablePosts.value = await api.availableSeriesPosts()
    feedback.value = { kind: 'success', text: creating ? '专栏已创建' : '专栏已保存' }
  } catch (error) {
    feedback.value = { kind: 'error', text: errorText(error, '专栏保存失败，请重试。') }
  } finally {
    busyAction.value = ''
  }
}

async function togglePublication() {
  if (!detail.value || !requireSavedForm()) {
    return
  }
  const publishing = detail.value.status === 'DRAFT'
  busyAction.value = 'publication'
  feedback.value = null
  try {
    const updated = publishing
      ? await api.publishSeries(detail.value.id)
      : await api.unpublishSeries(detail.value.id)
    applyDetail(updated)
    await refreshList()
    feedback.value = { kind: 'success', text: publishing ? '专栏已发布' : '专栏已转为草稿' }
  } catch (error) {
    feedback.value = { kind: 'error', text: errorText(error, publishing ? '专栏发布失败。' : '专栏下线失败。') }
  } finally {
    busyAction.value = ''
  }
}

async function uploadCover(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) {
    return
  }
  busyAction.value = 'upload'
  feedback.value = null
  try {
    const uploaded = await api.uploadImage(file)
    form.coverUrl = uploaded.url
    feedback.value = { kind: 'success', text: '封面已上传，保存专栏后生效。' }
  } catch (error) {
    feedback.value = { kind: 'error', text: errorText(error, '封面上传失败，请重试。') }
  } finally {
    busyAction.value = ''
  }
}

async function addChapter() {
  if (!detail.value || selectedPostId.value === '' || !requireSavedForm()) {
    return
  }
  busyAction.value = 'chapter'
  feedback.value = null
  try {
    const updated = await api.addSeriesChapter(detail.value.id, selectedPostId.value)
    applyDetail(updated)
    availablePosts.value = await api.availableSeriesPosts()
    selectedPostId.value = ''
    await refreshList()
    feedback.value = { kind: 'success', text: '章节已加入专栏' }
  } catch (error) {
    feedback.value = { kind: 'error', text: errorText(error, '添加章节失败，请重试。') }
  } finally {
    busyAction.value = ''
  }
}

async function removeChapter(postId: number, title: string) {
  if (!requireSavedForm()) {
    return
  }
  if (!detail.value || !window.confirm(`确认将《${title}》移出这个专栏吗？文章本身不会被删除。`)) {
    return
  }
  busyAction.value = `remove-${postId}`
  feedback.value = null
  try {
    const updated = await api.removeSeriesChapter(detail.value.id, postId)
    applyDetail(updated)
    availablePosts.value = await api.availableSeriesPosts()
    await refreshList()
    feedback.value = { kind: 'success', text: '章节已移出专栏' }
  } catch (error) {
    feedback.value = { kind: 'error', text: errorText(error, '移除章节失败，请重试。') }
  } finally {
    busyAction.value = ''
  }
}

async function moveChapter(index: number, direction: -1 | 1) {
  if (!detail.value || !requireSavedForm()) {
    return
  }
  const target = index + direction
  if (target < 0 || target >= detail.value.chapters.length) {
    return
  }
  const ordered = [...detail.value.chapters]
  ;[ordered[index], ordered[target]] = [ordered[target], ordered[index]]
  busyAction.value = `order-${ordered[target].post.id}`
  feedback.value = null
  try {
    const updated = await api.reorderSeriesChapters(detail.value.id, ordered.map((chapter) => chapter.post.id))
    applyDetail(updated)
    feedback.value = { kind: 'success', text: '章节顺序已更新' }
  } catch (error) {
    feedback.value = { kind: 'error', text: errorText(error, '章节排序失败，请重试。') }
  } finally {
    busyAction.value = ''
  }
}

async function deleteCurrentSeries() {
  if (!detail.value || !window.confirm(`确认永久删除专栏《${detail.value.title}》吗？专栏内文章不会被删除。`)) {
    return
  }
  busyAction.value = 'delete'
  try {
    await api.deleteSeries(detail.value.id)
    await refreshList()
    if (seriesItems.value[0]) {
      await selectSeries(seriesItems.value[0].id)
    } else {
      beginCreate()
    }
  } catch (error) {
    feedback.value = { kind: 'error', text: errorText(error, '删除专栏失败，请重试。') }
  } finally {
    busyAction.value = ''
  }
}

onMounted(async () => {
  window.addEventListener('beforeunload', handleBeforeUnload)
  try {
    await refreshList()
    if (seriesItems.value[0]) {
      await selectSeries(seriesItems.value[0].id)
    } else {
      beginCreate()
    }
  } catch (error) {
    feedback.value = { kind: 'error', text: errorText(error, '专栏列表加载失败，请重试。') }
  } finally {
    loading.value = false
  }
})

function handleBeforeUnload(event: BeforeUnloadEvent) {
  if (!isDirty.value) {
    return
  }
  event.preventDefault()
  event.returnValue = ''
}

onBeforeUnmount(() => {
  window.removeEventListener('beforeunload', handleBeforeUnload)
})

onBeforeRouteLeave(() => confirmDiscardChanges())
</script>

<template>
  <div class="admin-series-page">
    <aside class="admin-card series-admin-index">
      <div class="series-admin-index-head">
        <div>
          <span>内容结构</span>
          <h2>专栏</h2>
        </div>
        <button class="series-add-button" type="button" @click="beginCreate">
          <Plus :size="16" aria-hidden="true" />
          新建
        </button>
      </div>

      <div class="series-admin-list" :aria-busy="loading">
        <p v-if="loading" class="series-admin-state" role="status">正在读取专栏…</p>
        <p v-else-if="seriesItems.length === 0" class="series-admin-state">还没有专栏，从一个清晰的主题开始。</p>
        <button
          v-for="item in seriesItems"
          :key="item.id"
          type="button"
          class="series-admin-list-item"
          :class="{ active: item.id === selectedId }"
          :aria-pressed="item.id === selectedId"
          @click="selectSeries(item.id)"
        >
          <span class="series-admin-list-icon"><BookOpen :size="16" aria-hidden="true" /></span>
          <span>
            <strong>{{ item.title }}</strong>
            <small>{{ item.totalChapterCount }} 章 · {{ item.status === 'PUBLISHED' ? '已发布' : '草稿' }}</small>
          </span>
        </button>
      </div>
    </aside>

    <section class="admin-card series-admin-workspace" :aria-busy="detailLoading">
      <div class="series-admin-workspace-head">
        <div>
          <span>{{ isCreating ? 'NEW SERIES' : selectedSummary?.status === 'PUBLISHED' ? 'PUBLISHED' : 'DRAFT' }}</span>
          <h2>{{ isCreating ? '创建专栏' : '编辑专栏' }}</h2>
          <p>{{ isCreating ? '把相关文章组织为一条连续的阅读路径。' : chapterCountText }}</p>
          <small v-if="isDirty" class="series-unsaved-note" role="status">基本信息有未保存修改</small>
        </div>
        <div v-if="detail" class="series-admin-head-actions">
          <RouterLink
            v-if="detail.status === 'PUBLISHED'"
            class="secondary-button"
            :to="`/series/${detail.slug}`"
            target="_blank"
          >
            <ExternalLink :size="15" aria-hidden="true" />
            预览
          </RouterLink>
          <button
            class="secondary-button"
            type="button"
            :disabled="Boolean(busyAction) || isDirty"
            :title="isDirty ? '请先保存基本信息' : ''"
            @click="togglePublication"
          >
            {{ detail.status === 'PUBLISHED' ? '转为草稿' : '发布专栏' }}
          </button>
          <button class="icon-button danger" type="button" :disabled="Boolean(busyAction)" aria-label="删除专栏" title="删除专栏" @click="deleteCurrentSeries">
            <Trash2 :size="16" aria-hidden="true" />
          </button>
        </div>
      </div>

      <div v-if="detailLoading" class="series-admin-loading" role="status">
        <LoaderCircle :size="20" class="spin" aria-hidden="true" />
        正在打开专栏…
      </div>

      <template v-else>
        <p
          v-if="feedback"
          :class="feedback.kind === 'error' ? 'form-error' : 'form-success'"
          :role="feedback.kind === 'error' ? 'alert' : 'status'"
          aria-live="polite"
        >
          {{ feedback.text }}
        </p>

        <form class="series-editor-form" @submit.prevent="saveSeries">
          <div class="series-editor-grid">
            <label>
              <span>专栏名称</span>
              <input v-model="form.title" name="seriesTitle" autocomplete="off" required maxlength="180" placeholder="例如：从零构建个人博客…" @blur="syncSlug" />
            </label>
            <label>
              <span>Slug</span>
              <input v-model="form.slug" name="seriesSlug" autocomplete="off" spellcheck="false" required maxlength="220" placeholder="build-a-blog…" />
            </label>
          </div>

          <label>
            <span>简介</span>
            <textarea v-model="form.description" name="seriesDescription" autocomplete="off" rows="4" maxlength="2000" placeholder="用一句清晰的话说明读者会沿着这条路径学到什么…" />
          </label>

          <div class="series-editor-grid series-editor-media-row">
            <label>
              <span>封面地址</span>
              <input v-model="form.coverUrl" name="seriesCoverUrl" autocomplete="off" spellcheck="false" maxlength="500" placeholder="/uploads/… 或 https://…" />
            </label>
            <label class="series-cover-upload">
              <span>上传封面</span>
              <input name="seriesCoverFile" type="file" accept="image/png,image/jpeg,image/webp" :disabled="busyAction === 'upload'" @change="uploadCover" />
              <span class="series-cover-upload-button">
                <ImagePlus :size="16" aria-hidden="true" />
                {{ busyAction === 'upload' ? '上传中…' : '选择图片' }}
              </span>
            </label>
          </div>

          <div class="series-editor-footer">
            <label>
              <span>更新状态</span>
              <select v-model="form.progressStatus" name="seriesProgressStatus">
                <option value="ONGOING">持续更新</option>
                <option value="COMPLETED">已完结</option>
              </select>
            </label>
            <button class="primary-button" type="submit" :disabled="Boolean(busyAction)">
              <LoaderCircle v-if="busyAction === 'save'" :size="16" class="spin" aria-hidden="true" />
              <Save v-else :size="16" aria-hidden="true" />
              {{ busyAction === 'save' ? '保存中…' : isCreating ? '创建专栏' : '保存信息' }}
            </button>
          </div>
        </form>

        <section v-if="detail" class="series-chapter-editor" aria-labelledby="series-chapter-editor-title">
          <div class="series-chapter-editor-head">
            <div>
              <span>阅读顺序</span>
              <h3 id="series-chapter-editor-title">章节目录</h3>
            </div>
            <form class="series-chapter-add" @submit.prevent="addChapter">
              <label for="series-available-post">加入文章</label>
              <select id="series-available-post" v-model="selectedPostId" name="seriesPostId" :disabled="availablePosts.length === 0 || isDirty">
                <option value="">{{ availablePosts.length ? '选择尚未归入专栏的文章' : '没有可加入的文章' }}</option>
                <option v-for="post in availablePosts" :key="post.id" :value="post.id">
                  {{ post.title }} · {{ post.status === 'PUBLISHED' ? '已发布' : '草稿' }}
                </option>
              </select>
              <button class="secondary-button" type="submit" :disabled="selectedPostId === '' || Boolean(busyAction) || isDirty">
                <Plus :size="15" aria-hidden="true" />
                加入
              </button>
            </form>
          </div>

          <ol v-if="detail.chapters.length" class="series-chapter-editor-list">
            <li v-for="(chapter, index) in detail.chapters" :key="chapter.post.id">
              <span class="series-chapter-order">{{ String(index + 1).padStart(2, '0') }}</span>
              <span class="series-chapter-admin-copy">
                <strong>{{ chapter.post.title }}</strong>
                <small>{{ chapter.post.status === 'PUBLISHED' ? '已发布' : '草稿' }} · /{{ chapter.post.slug }}</small>
              </span>
              <span class="series-chapter-admin-actions">
                <button type="button" :disabled="index === 0 || Boolean(busyAction) || isDirty" aria-label="上移章节" title="上移" @click="moveChapter(index, -1)">
                  <ArrowUp :size="15" aria-hidden="true" />
                </button>
                <button type="button" :disabled="index === detail.chapters.length - 1 || Boolean(busyAction) || isDirty" aria-label="下移章节" title="下移" @click="moveChapter(index, 1)">
                  <ArrowDown :size="15" aria-hidden="true" />
                </button>
                <button type="button" :disabled="Boolean(busyAction) || isDirty" aria-label="移出专栏" title="移出专栏" @click="removeChapter(chapter.post.id, chapter.post.title)">
                  <Unlink :size="15" aria-hidden="true" />
                </button>
              </span>
            </li>
          </ol>
          <p v-else class="series-chapter-empty">先加入一篇文章。至少有一篇已发布文章后，专栏才能公开。</p>
        </section>
      </template>
    </section>
  </div>
</template>
