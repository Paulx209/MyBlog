<script setup lang="ts">
import MarkdownIt from 'markdown-it'
import {
  ArrowLeft,
  Bold,
  CircleHelp,
  Code2,
  Expand,
  FileUp,
  Heading2,
  ImagePlus,
  Italic,
  Link as LinkIcon,
  List,
  LoaderCircle,
  MessageCircle,
  Minimize2,
  PencilLine,
  Quote,
  Send,
  Table,
  UploadCloud,
  X,
} from '@lucide/vue'
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, RouterLink, useRoute, useRouter } from 'vue-router'

import {
  api,
  ApiError,
  type CategoryResponse,
  type PostRequest,
  type TagResponse,
} from '@/services/api'
import {
  importMarkdownFile,
  MarkdownImportError,
  type MarkdownImportWarning,
} from '@/services/markdownImport'
import { slugify } from '@/services/slug'

const route = useRoute()
const router = useRouter()

const categories = ref<CategoryResponse[]>([])
const tags = ref<TagResponse[]>([])
const loading = ref(true)
const loadError = ref('')
const saving = ref(false)
const uploadingBody = ref(false)
const uploadingCover = ref(false)
const expanded = ref(false)
const message = ref('')
const errorMessage = ref('')
const coverFailed = ref(false)
const contentInput = ref<HTMLTextAreaElement | null>(null)
const lineNumbersEl = ref<HTMLElement | null>(null)
const bodyUploadInput = ref<HTMLInputElement | null>(null)
const coverUploadInput = ref<HTMLInputElement | null>(null)
const markdownImportInput = ref<HTMLInputElement | null>(null)
const markdownTipsOpen = ref(false)
const publishDialogOpen = ref(false)
const dialogErrorMessage = ref('')
const tagInput = ref('')
const creatingTag = ref(false)
const hydrated = ref(false)
const cleanSignature = ref('')
const publishDialogRef = ref<HTMLFormElement | null>(null)
const publishTitleRef = ref<HTMLInputElement | null>(null)
const publishDialogReturnFocus = ref<HTMLElement | null>(null)
const importingMarkdown = ref(false)
const markdownImportError = ref('')
const importedMarkdownName = ref('')
const markdownImportWarnings = ref<MarkdownImportWarning[]>([])

type MarkdownTipAction =
  | 'h1'
  | 'h2'
  | 'ordered-list'
  | 'horizontal-rule'
  | 'italic'
  | 'strike'
  | 'quote'
  | 'bold'
  | 'code-block'

interface MarkdownTip {
  label: string
  syntax: string
  action: MarkdownTipAction
}

type SaveStatus = 'DRAFT' | 'PUBLISHED'

const IMAGE_EXTENSION_PATTERN = /\.(?:avif|jpe?g|png|webp|gif)$/i
const DIRECT_IMAGE_HOSTS = new Set([
  'images.unsplash.com',
  'plus.unsplash.com',
  'source.unsplash.com',
  'picsum.photos',
  'i.picsum.photos',
  'i.imgur.com',
])
const DIALOG_FOCUSABLE_SELECTOR = [
  'button:not([disabled])',
  'input:not([disabled])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  '[href]',
  '[tabindex]:not([tabindex="-1"])',
].join(',')

const pendingStatus = ref<SaveStatus>('PUBLISHED')

const form = reactive<PostRequest>({
  title: '',
  slug: '',
  summary: '',
  contentMarkdown: '',
  coverUrl: '',
  status: 'DRAFT',
  commentsEnabled: false,
  categoryId: null,
  tagIds: [],
})

const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
})

const postId = computed(() => Number(route.params.id))
const isEditing = computed(() => route.name === 'admin-post-edit' && Number.isFinite(postId.value))
const previewHtml = computed(() => md.render(form.contentMarkdown || ''))
const lineCount = computed(() => Math.max(1, form.contentMarkdown.split('\n').length))
const wordCount = computed(() => form.contentMarkdown.replace(/\s/g, '').length)
const lineNumbers = computed(() => Array.from({ length: lineCount.value }, (_, index) => index + 1).join('\n'))
const coverPreview = computed(() => form.coverUrl?.trim() || '')
const dialogTitle = computed(() => pendingStatus.value === 'PUBLISHED' ? '发布文章' : '保存草稿')
const dialogActionText = computed(() => pendingStatus.value === 'PUBLISHED' ? '确认发布' : '保存草稿')
const selectedTags = computed(() =>
  form.tagIds.reduce<TagResponse[]>((selected, tagId) => {
    const tag = tags.value.find((item) => item.id === tagId)
    if (tag) {
      selected.push(tag)
    }
    return selected
  }, []),
)
const isDirty = computed(() => hydrated.value && draftSignature() !== cleanSignature.value)
const saveStateText = computed(() => {
  if (saving.value) {
    return '正在保存…'
  }
  if (isDirty.value) {
    return '有未保存修改'
  }
  if (message.value) {
    return message.value
  }
  return '实时同步预览'
})

const markdownTips: MarkdownTip[] = [
  { label: '一级标题', syntax: '# 标题', action: 'h1' },
  { label: '二级标题', syntax: '## 标题', action: 'h2' },
  { label: '有序列表', syntax: '1. 列表项', action: 'ordered-list' },
  { label: '水平线', syntax: '---', action: 'horizontal-rule' },
  { label: '斜体', syntax: '_斜体_', action: 'italic' },
  { label: '删除线', syntax: '~~删除线~~', action: 'strike' },
  { label: '引用', syntax: '> 引用', action: 'quote' },
  { label: '粗体', syntax: '**粗体**', action: 'bold' },
  { label: '代码块', syntax: '```text', action: 'code-block' },
]

async function load() {
  loading.value = true
  loadError.value = ''
  hydrated.value = false
  try {
    const [categoryData, tagData] = await Promise.all([api.categories(), api.tags()])
    categories.value = categoryData
    tags.value = tagData

    if (isEditing.value) {
      const post = await api.post(postId.value)
      Object.assign(form, {
        title: post.title,
        slug: post.slug,
        summary: post.summary || '',
        contentMarkdown: post.contentMarkdown,
        coverUrl: post.coverUrl || '',
        status: post.status,
        commentsEnabled: post.commentsEnabled,
        categoryId: post.category?.id ?? null,
        tagIds: post.tags.map((tag) => tag.id),
      })
    }
    markClean()
  } catch (error: unknown) {
    loadError.value = error instanceof ApiError ? error.message : '写作页加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

function draftSignature() {
  return JSON.stringify({
    title: form.title,
    slug: form.slug,
    summary: form.summary,
    contentMarkdown: form.contentMarkdown,
    coverUrl: form.coverUrl,
    status: form.status,
    commentsEnabled: form.commentsEnabled,
    categoryId: form.categoryId,
    tagIds: [...form.tagIds].sort((left, right) => left - right),
    pendingTag: tagInput.value.trim(),
  })
}

function markClean() {
  cleanSignature.value = draftSignature()
  hydrated.value = true
}

function makeSlug() {
  if (!form.title || form.slug) {
    return
  }
  form.slug = slugify(form.title)
}

function selectTag(tagId: number) {
  if (!form.tagIds.includes(tagId)) {
    form.tagIds.push(tagId)
  }
}

function chooseMarkdownImport() {
  markdownImportInput.value?.click()
}

async function handleMarkdownImport(event: Event) {
  const input = event.target
  if (!(input instanceof HTMLInputElement)) {
    return
  }

  const file = input.files?.[0]
  input.value = ''
  if (!file || isEditing.value) {
    return
  }
  if (isDirty.value && !window.confirm('当前新建文章已有未保存内容，导入 Markdown 将覆盖这些内容，是否继续？')) {
    return
  }

  importingMarkdown.value = true
  markdownImportError.value = ''
  importedMarkdownName.value = ''
  markdownImportWarnings.value = []
  try {
    const result = await importMarkdownFile(file, {
      categories: categories.value,
      tags: tags.value,
    })
    Object.assign(form, {
      ...result.draft,
      status: 'DRAFT' as const,
    })
    tagInput.value = ''
    coverFailed.value = false
    importedMarkdownName.value = file.name
    markdownImportWarnings.value = result.warnings
    message.value = 'Markdown 已导入，保存草稿后才会写入博客'
    errorMessage.value = ''
    await nextTick()
    contentInput.value?.focus()
  } catch (error: unknown) {
    markdownImportError.value = error instanceof MarkdownImportError || error instanceof Error
      ? error.message
      : 'Markdown 导入失败，请检查文件后重试。'
  } finally {
    importingMarkdown.value = false
  }
}

function removeTag(tagId: number) {
  form.tagIds = form.tagIds.filter((id) => id !== tagId)
}

function removeLastTagOnBackspace() {
  if (!tagInput.value && form.tagIds.length > 0) {
    form.tagIds = form.tagIds.slice(0, -1)
  }
}

function syncTagInputValue(event: Event) {
  if (event.target instanceof HTMLInputElement) {
    tagInput.value = event.target.value
  }
}

function preventTagFormSubmit(event: KeyboardEvent) {
  if (!event.isComposing) {
    event.preventDefault()
  }
}

async function handleTagEnter(event: KeyboardEvent) {
  event.preventDefault()
  await nextTick()
  syncTagInputValue(event)
  await commitTagInput()
}

async function commitTagInput() {
  if (creatingTag.value) {
    return false
  }

  const name = tagInput.value.trim()
  if (!name) {
    return true
  }

  const slug = slugify(name) || `tag-${Date.now()}`
  const existing = tags.value.find(
    (tag) => tag.name.toLowerCase() === name.toLowerCase() || tag.slug.toLowerCase() === slug.toLowerCase(),
  )
  if (existing) {
    selectTag(existing.id)
    tagInput.value = ''
    return true
  }

  creatingTag.value = true
  dialogErrorMessage.value = ''
  try {
    const created = await api.createTag({ name, slug })
    tags.value = [...tags.value, created].sort((left, right) => left.name.localeCompare(right.name, 'zh-CN'))
    selectTag(created.id)
    tagInput.value = ''
    return true
  } catch (error) {
    if (error instanceof ApiError && error.status === 409) {
      const refreshedTags = await api.tags()
      tags.value = refreshedTags
      const refreshed = refreshedTags.find(
        (tag) => tag.name.toLowerCase() === name.toLowerCase() || tag.slug.toLowerCase() === slug.toLowerCase(),
      )
      if (refreshed) {
        selectTag(refreshed.id)
        tagInput.value = ''
        return true
      }
    }
    dialogErrorMessage.value = error instanceof ApiError ? error.message : '标签创建失败'
    return false
  } finally {
    creatingTag.value = false
  }
}

function openPublishDialog(status: SaveStatus) {
  publishDialogReturnFocus.value = document.activeElement instanceof HTMLElement ? document.activeElement : null
  pendingStatus.value = status
  dialogErrorMessage.value = ''
  errorMessage.value = ''
  if (!form.slug) {
    makeSlug()
  }
  publishDialogOpen.value = true
  void nextTick(() => publishTitleRef.value?.focus())
}

function closePublishDialog() {
  if (saving.value) {
    return
  }
  const returnFocus = publishDialogReturnFocus.value
  publishDialogOpen.value = false
  publishDialogReturnFocus.value = null
  dialogErrorMessage.value = ''
  void nextTick(() => returnFocus?.focus())
}

function trapPublishDialogFocus(event: KeyboardEvent) {
  const dialog = publishDialogRef.value
  if (!dialog) {
    return
  }
  const controls = Array.from(dialog.querySelectorAll<HTMLElement>(DIALOG_FOCUSABLE_SELECTOR))
    .filter((element) => element.offsetParent !== null)
  const first = controls[0]
  const last = controls[controls.length - 1]
  if (!first || !last) {
    event.preventDefault()
    return
  }
  if (event.shiftKey && document.activeElement === first) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && document.activeElement === last) {
    event.preventDefault()
    first.focus()
  }
}

async function submitPostDialog() {
  if (!form.slug) {
    makeSlug()
  }
  if (!(await commitTagInput())) {
    return
  }

  form.title = form.title.trim()
  form.slug = form.slug.trim()
  if (!form.title) {
    dialogErrorMessage.value = '请填写标题'
    return
  }
  if (!form.slug) {
    dialogErrorMessage.value = '请填写 Slug'
    return
  }
  if (pendingStatus.value === 'PUBLISHED' && form.coverUrl && coverFailed.value) {
    dialogErrorMessage.value = '封面图加载失败，请修正或清空后再发布'
    return
  }

  const saved = await persistPost(pendingStatus.value)
  if (saved) {
    closePublishDialog()
  }
}

async function persistPost(status: SaveStatus) {
  saving.value = true
  message.value = ''
  errorMessage.value = ''
  dialogErrorMessage.value = ''
  try {
    const payload = { ...form, status }
    const saved = isEditing.value
      ? await api.updatePost(postId.value, payload)
      : await api.createPost(payload)

    Object.assign(form, {
      title: saved.title,
      slug: saved.slug,
      summary: saved.summary || '',
      contentMarkdown: saved.contentMarkdown,
      coverUrl: saved.coverUrl || '',
      status: saved.status,
      commentsEnabled: saved.commentsEnabled,
      categoryId: saved.category?.id ?? null,
      tagIds: saved.tags.map((tag) => tag.id),
    })
    markClean()
    message.value = status === 'PUBLISHED' ? '文章已发布' : '草稿已保存'

    if (!isEditing.value) {
      await router.replace(`/admin/posts/${saved.id}/edit`)
    }
    return true
  } catch (error) {
    const saveError = error instanceof ApiError ? error.message : '保存失败'
    errorMessage.value = saveError
    dialogErrorMessage.value = saveError
    return false
  } finally {
    saving.value = false
  }
}

function wrapSelection(before: string, after = before, placeholder = '文字') {
  const textarea = contentInput.value
  if (!textarea) {
    form.contentMarkdown += `${before}${placeholder}${after}`
    return
  }

  const start = textarea.selectionStart
  const end = textarea.selectionEnd
  const selected = form.contentMarkdown.slice(start, end) || placeholder
  form.contentMarkdown =
    form.contentMarkdown.slice(0, start) +
    before +
    selected +
    after +
    form.contentMarkdown.slice(end)

  nextTick(() => {
    textarea.focus()
    textarea.setSelectionRange(start + before.length, start + before.length + selected.length)
  })
}

function insertBlock(prefix: string, placeholder: string) {
  const textarea = contentInput.value
  const insert = `${prefix}${placeholder}`
  if (!textarea) {
    form.contentMarkdown += `${form.contentMarkdown.endsWith('\n') || !form.contentMarkdown ? '' : '\n'}${insert}`
    return
  }

  const start = textarea.selectionStart
  const lineStart = form.contentMarkdown.lastIndexOf('\n', start - 1) + 1
  form.contentMarkdown =
    form.contentMarkdown.slice(0, lineStart) +
    insert +
    form.contentMarkdown.slice(lineStart)

  nextTick(() => {
    textarea.focus()
    textarea.setSelectionRange(lineStart + prefix.length, lineStart + insert.length)
  })
}

function insertAtCursor(text: string) {
  const textarea = contentInput.value
  if (!textarea) {
    form.contentMarkdown += `${form.contentMarkdown.endsWith('\n') || !form.contentMarkdown ? '' : '\n'}${text}`
    return
  }

  const start = textarea.selectionStart
  const end = textarea.selectionEnd
  const spacer = start > 0 && !form.contentMarkdown.slice(0, start).endsWith('\n') ? '\n' : ''
  const value = spacer + text
  form.contentMarkdown =
    form.contentMarkdown.slice(0, start) +
    value +
    form.contentMarkdown.slice(end)

  nextTick(() => {
    const nextPosition = start + value.length
    textarea.focus()
    textarea.setSelectionRange(nextPosition, nextPosition)
  })
}

function normalizePastedUrl(value: string) {
  const trimmed = value.trim()
  if (trimmed.startsWith('<') && trimmed.endsWith('>')) {
    return trimmed.slice(1, -1).trim()
  }
  return trimmed
}

function isLikelyImageUrl(value: string) {
  const candidate = normalizePastedUrl(value)
  if (!candidate || /\s/.test(candidate)) {
    return false
  }

  if (candidate.startsWith('/uploads/')) {
    return IMAGE_EXTENSION_PATTERN.test(candidate.split(/[?#]/, 1)[0])
  }

  try {
    const parsed = new URL(candidate)
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
      return false
    }
    return IMAGE_EXTENSION_PATTERN.test(parsed.pathname) || DIRECT_IMAGE_HOSTS.has(parsed.hostname.toLowerCase())
  } catch {
    return false
  }
}

function getPastedImageUrls(value: string) {
  const lines = value
    .split(/\r?\n/)
    .map(normalizePastedUrl)
    .filter(Boolean)

  if (lines.length === 0 || lines.some((line) => !isLikelyImageUrl(line))) {
    return []
  }
  return lines
}

function sanitizeImageAlt(value: string) {
  return value.replace(/[\[\]\r\n]/g, ' ').trim() || '图片'
}

function imageAltFromUrl(value: string) {
  try {
    const parsed = new URL(value, window.location.origin)
    const lastSegment = parsed.pathname.split('/').filter(Boolean).pop() || ''
    const decoded = decodeURIComponent(lastSegment).replace(/\.[^.]+$/, '')
    return sanitizeImageAlt(decoded)
  } catch {
    return '图片'
  }
}

function insertTable() {
  insertAtCursor('| 标题 | 说明 |\n| --- | --- |\n| 内容 | 备注 |')
}

function insertLink() {
  wrapSelection('[', '](https://)', '链接文字')
}

function formatItalic() {
  wrapSelection('_', '_', '斜体文字')
}

function insertMarkdownTip(action: MarkdownTipAction) {
  switch (action) {
    case 'h1':
      insertBlock('# ', '一级标题')
      break
    case 'h2':
      insertBlock('## ', '二级标题')
      break
    case 'ordered-list':
      insertAtCursor('1. 第一项\n2. 第二项')
      break
    case 'horizontal-rule':
      insertAtCursor('---')
      break
    case 'italic':
      formatItalic()
      break
    case 'strike':
      wrapSelection('~~', '~~', '删除线文字')
      break
    case 'quote':
      insertBlock('> ', '引用内容')
      break
    case 'bold':
      wrapSelection('**', '**', '粗体文字')
      break
    case 'code-block':
      insertAtCursor('```text\n代码内容\n```')
      break
  }
}

function insertImageMarkdown(originalFilename: string, url: string) {
  const alt = sanitizeImageAlt(originalFilename.replace(/\.[^.]+$/, ''))
  insertAtCursor(`![${alt}](${url})`)
}

function imageMarkdownFromUrl(url: string) {
  return `![${imageAltFromUrl(url)}](${url})`
}

function chooseBodyImage() {
  bodyUploadInput.value?.click()
}

function chooseCoverImage() {
  coverUploadInput.value?.click()
}

async function uploadBodyFiles(files: FileList | File[]) {
  const images = Array.from(files).filter((file) => file.type.startsWith('image/'))
  if (images.length === 0) {
    errorMessage.value = '请选择图片文件'
    return
  }

  uploadingBody.value = true
  errorMessage.value = ''
  try {
    for (const file of images) {
      const uploaded = await api.uploadImage(file)
      insertImageMarkdown(uploaded.originalFilename, uploaded.url)
    }
    message.value = images.length > 1 ? '图片已上传' : '图片已插入正文'
  } catch (error) {
    errorMessage.value = error instanceof ApiError ? error.message : '图片上传失败'
  } finally {
    uploadingBody.value = false
    if (bodyUploadInput.value) {
      bodyUploadInput.value.value = ''
    }
  }
}

async function uploadCoverFile(file?: File) {
  if (!file) {
    return
  }
  uploadingCover.value = true
  errorMessage.value = ''
  try {
    const uploaded = await api.uploadImage(file)
    form.coverUrl = uploaded.url
    coverFailed.value = false
    message.value = '封面图已上传'
  } catch (error) {
    errorMessage.value = error instanceof ApiError ? error.message : '封面上传失败'
  } finally {
    uploadingCover.value = false
    if (coverUploadInput.value) {
      coverUploadInput.value.value = ''
    }
  }
}

function handleBodyInput(event: Event) {
  const input = event.target as HTMLInputElement
  if (input.files) {
    uploadBodyFiles(input.files)
  }
}

function handleCoverInput(event: Event) {
  const input = event.target as HTMLInputElement
  uploadCoverFile(input.files?.[0])
}

function handleDrop(event: DragEvent) {
  if (event.dataTransfer?.files?.length) {
    uploadBodyFiles(event.dataTransfer.files)
  }
}

function handlePaste(event: ClipboardEvent) {
  const files = Array.from(event.clipboardData?.items || [])
    .filter((item) => item.kind === 'file' && item.type.startsWith('image/'))
    .map((item) => item.getAsFile())
    .filter((file): file is File => Boolean(file))

  if (files.length > 0) {
    event.preventDefault()
    uploadBodyFiles(files)
    return
  }

  const imageUrls = getPastedImageUrls(event.clipboardData?.getData('text/plain') || '')
  if (imageUrls.length > 0) {
    event.preventDefault()
    insertAtCursor(imageUrls.map(imageMarkdownFromUrl).join('\n'))
    message.value = imageUrls.length > 1 ? '图片 URL 已插入正文' : '图片 URL 已转换为图片语法'
    errorMessage.value = ''
  }
}

function clearCover() {
  form.coverUrl = ''
  coverFailed.value = false
}

function previewCover() {
  if (!coverPreview.value || coverFailed.value) {
    return
  }
  window.open(coverPreview.value, '_blank', 'noopener,noreferrer')
}

function syncLineScroll(event: Event) {
  if (lineNumbersEl.value) {
    lineNumbersEl.value.scrollTop = (event.target as HTMLTextAreaElement).scrollTop
  }
}

watch(() => form.coverUrl, () => {
  coverFailed.value = false
})

function handleBeforeUnload(event: BeforeUnloadEvent) {
  if (!isDirty.value) {
    return
  }
  event.preventDefault()
  event.returnValue = ''
}

onBeforeRouteLeave(() => {
  if (!isDirty.value) {
    return true
  }
  return window.confirm('当前文章还有未保存修改，确定离开吗？')
})

onMounted(() => {
  window.addEventListener('beforeunload', handleBeforeUnload)
  void load()
})

onBeforeUnmount(() => {
  window.removeEventListener('beforeunload', handleBeforeUnload)
})
</script>

<template>
  <div class="post-editor-page" :class="{ 'is-expanded': expanded }">
    <div class="editor-topline">
      <RouterLink class="back-link" to="/admin/posts">
        <ArrowLeft :size="18" />
        {{ expanded ? '写一篇文章' : '返回文章列表' }}
      </RouterLink>
      <RouterLink v-if="expanded" class="primary-button compact" to="/admin/posts">
        返回文章列表
      </RouterLink>
    </div>

    <div v-if="loading" class="admin-card editor-load-state" role="status">正在加载写作页…</div>
    <div v-else-if="loadError" class="admin-card editor-load-state is-error" role="alert">
      <span>{{ loadError }}</span>
      <button class="secondary-button" type="button" @click="load">重新加载</button>
    </div>

    <section v-else-if="!expanded" class="admin-card post-compose-card">
      <div class="panel-heading editor-title-row">
        <div class="editor-title-copy">
          <span class="editor-title-icon"><PencilLine :size="25" /></span>
          <div>
            <h2>{{ isEditing ? '编辑文章' : '写一篇文章' }}</h2>
            <p>使用 Markdown 编辑文章内容，左侧编辑，右侧实时预览，所见即所得。</p>
          </div>
        </div>
        <div v-if="!isEditing" class="editor-title-actions">
          <button
            class="secondary-button compact"
            type="button"
            :disabled="importingMarkdown"
            :aria-busy="importingMarkdown"
            @click="chooseMarkdownImport"
          >
            <LoaderCircle v-if="importingMarkdown" :size="16" class="spin" aria-hidden="true" />
            <FileUp v-else :size="16" aria-hidden="true" />
            {{ importingMarkdown ? '正在导入…' : '导入 Markdown' }}
          </button>
        </div>
      </div>

      <div v-if="markdownImportError" class="markdown-import-feedback is-error" role="alert">
        <strong>Markdown 导入失败</strong>
        <span>{{ markdownImportError }}</span>
      </div>
      <section
        v-else-if="importedMarkdownName"
        class="markdown-import-feedback"
        aria-labelledby="markdown-import-result-title"
        aria-live="polite"
      >
        <div>
          <strong id="markdown-import-result-title">已导入 {{ importedMarkdownName }}</strong>
          <span>文章标题：{{ form.title }}。内容已填入当前草稿，尚未写入博客。</span>
        </div>
        <ul v-if="markdownImportWarnings.length">
          <li v-for="warning in markdownImportWarnings" :key="`${warning.code}-${warning.message}`">
            {{ warning.message }}
          </li>
        </ul>
      </section>

      <div class="editor-form">
        <div class="editor-setup-grid">
          <label class="summary-field">
            <span>摘要</span>
            <textarea v-model="form.summary" name="summary" rows="1" placeholder="给文章列表和详情页的一段引导文案…" />
          </label>
          <label class="cover-url-field">
            <span>封面图 URL</span>
            <div class="cover-url-control">
              <input v-model="form.coverUrl" name="coverUrl" autocomplete="off" spellcheck="false" placeholder="/uploads/2026/07/cover.jpg 或 https://…" />
              <div class="cover-url-thumb" :class="{ empty: !coverPreview, failed: coverFailed }">
                <img v-if="coverPreview" :src="coverPreview" alt="封面预览" width="140" height="62" decoding="async" @error="coverFailed = true" @load="coverFailed = false" />
                <ImagePlus v-else :size="20" />
                <button v-if="coverPreview" type="button" aria-label="清空封面" title="清空封面" @click="clearCover">
                  <X :size="13" />
                </button>
              </div>
              <button class="secondary-button square" type="button" :disabled="uploadingCover" @click="chooseCoverImage">
                <LoaderCircle v-if="uploadingCover" :size="17" class="spin" />
                <ImagePlus v-else :size="17" />
                上传封面
              </button>
              <button class="secondary-button square" type="button" :disabled="!coverPreview || coverFailed" @click="previewCover">
                <Expand :size="17" />
                预览
              </button>
            </div>
            <small v-if="coverFailed" class="cover-url-hint failed">封面图加载失败，请修正 URL 或清空封面。</small>
          </label>
        </div>

        <label class="post-comments-setting">
          <span class="post-comments-setting-copy">
            <span class="post-comments-setting-icon" aria-hidden="true">
              <MessageCircle :size="19" />
            </span>
            <span>
              <strong>文章评论</strong>
              <small>默认关闭；开启后，读者可以在文章末尾提交评论和回复。</small>
            </span>
          </span>
          <span class="post-comments-setting-control">
            <input v-model="form.commentsEnabled" type="checkbox" name="commentsEnabled" />
            <span class="post-comments-setting-switch" aria-hidden="true"></span>
            <strong>{{ form.commentsEnabled ? '已开启' : '已关闭' }}</strong>
          </span>
        </label>

        <label class="visually-hidden" for="cover-upload-input">上传封面</label>
        <input
          v-if="!isEditing"
          id="markdown-import-input"
          ref="markdownImportInput"
          hidden
          type="file"
          name="markdownImport"
          accept=".md,.markdown,text/markdown"
          @change="handleMarkdownImport"
        />
        <input
          id="cover-upload-input"
          ref="coverUploadInput"
          class="visually-hidden"
          type="file"
          name="coverUpload"
          aria-label="上传封面"
          accept="image/jpeg,image/png,image/webp"
          @change="handleCoverInput"
        />
        <label class="visually-hidden" for="body-upload-input">上传正文图片</label>
        <input
          id="body-upload-input"
          ref="bodyUploadInput"
          class="visually-hidden"
          type="file"
          name="bodyUpload"
          aria-label="上传正文图片"
          accept="image/jpeg,image/png,image/webp"
          multiple
          @change="handleBodyInput"
        />

        <div class="writer-grid">
          <section class="writer-pane">
            <div class="writer-pane-heading">
              <div>
                <strong>Markdown 内容</strong>
                <span><span class="status-dot"></span>{{ saveStateText }}</span>
              </div>
              <button class="secondary-button compact" type="button" @click="expanded = true">
                <Expand :size="16" />
                放大
              </button>
            </div>

            <div class="markdown-toolbar" aria-label="Markdown 工具栏">
              <button type="button" title="粗体" aria-label="粗体" @click="wrapSelection('**', '**', '粗体文字')"><Bold :size="16" /></button>
              <button type="button" title="斜体" aria-label="斜体" @click="formatItalic"><Italic :size="16" /></button>
              <button type="button" title="标题" aria-label="标题" @click="insertBlock('## ', '小标题')"><Heading2 :size="16" /></button>
              <button type="button" title="列表" aria-label="列表" @click="insertBlock('- ', '列表项')"><List :size="16" /></button>
              <button type="button" title="引用" aria-label="引用" @click="insertBlock('> ', '引用内容')"><Quote :size="16" /></button>
              <button type="button" title="代码" aria-label="代码" @click="wrapSelection('`', '`', 'code')"><Code2 :size="16" /></button>
              <button type="button" title="链接" aria-label="链接" @click="insertLink"><LinkIcon :size="16" /></button>
              <button type="button" title="表格" aria-label="表格" @click="insertTable"><Table :size="16" /></button>
              <button type="button" title="上传图片" aria-label="上传图片" :disabled="uploadingBody" @click="chooseBodyImage">
                <LoaderCircle v-if="uploadingBody" :size="16" class="spin" />
                <UploadCloud v-else :size="16" />
              </button>
              <button type="button" title="Markdown 提示" aria-label="Markdown 提示" @click="markdownTipsOpen = !markdownTipsOpen">
                <CircleHelp :size="16" />
              </button>
            </div>

            <label class="visually-hidden" for="content-markdown-input">Markdown 内容</label>
            <div class="editor-textarea-shell" @dragover.prevent @drop.prevent="handleDrop">
              <pre ref="lineNumbersEl" class="line-numbers">{{ lineNumbers }}</pre>
              <textarea
                id="content-markdown-input"
                ref="contentInput"
                v-model="form.contentMarkdown"
                name="contentMarkdown"
                aria-label="Markdown 内容"
                placeholder="# 标题&#10;&#10;正文内容…"
                @paste="handlePaste"
                @scroll="syncLineScroll"
              />
            </div>

            <div class="markdown-tips">
              <button
                class="markdown-tips-toggle"
                type="button"
                :aria-expanded="markdownTipsOpen"
                @click="markdownTipsOpen = !markdownTipsOpen"
              >
                <CircleHelp :size="15" />
                Markdown 快捷方式
              </button>
              <div v-if="markdownTipsOpen" class="markdown-tips-panel">
                <button
                  v-for="tip in markdownTips"
                  :key="tip.action"
                  class="markdown-tip-item"
                  type="button"
                  @click="insertMarkdownTip(tip.action)"
                >
                  <span>{{ tip.label }}</span>
                  <code>{{ tip.syntax }}</code>
                </button>
              </div>
            </div>
          </section>

          <section class="writer-pane preview-pane">
            <div class="writer-pane-heading">
              <strong>预览</strong>
              <span>实时渲染</span>
            </div>
            <article class="editor-preview markdown-body" v-html="previewHtml"></article>
          </section>
        </div>

        <div class="editor-footbar">
          <span>字数：{{ wordCount }}</span>
          <span>行数：{{ lineCount }}</span>
          <p v-if="errorMessage" class="form-error">{{ errorMessage }}</p>
          <p v-else-if="message" class="form-success">{{ message }}</p>
          <div class="form-actions">
            <RouterLink class="secondary-button" to="/admin/posts">取消</RouterLink>
            <button class="secondary-button" type="button" :disabled="saving" @click="openPublishDialog('DRAFT')">
              <LoaderCircle v-if="saving" :size="17" class="spin" />
              <PencilLine v-else :size="17" />
              保存草稿
            </button>
            <button class="primary-button" type="button" :disabled="saving" @click="openPublishDialog('PUBLISHED')">
              <Send :size="17" />
              发布文章
            </button>
          </div>
        </div>
      </div>
    </section>

    <div v-else class="expanded-editor-layout">
      <section class="writer-pane expanded-write-pane">
        <div class="writer-pane-heading expanded-heading">
          <div>
            <strong>Markdown 编辑</strong>
            <span>{{ saveStateText }} <span class="status-dot"></span></span>
          </div>
          <button class="secondary-button compact" type="button" @click="expanded = false">
            <Minimize2 :size="16" />
            退出放大
          </button>
        </div>

        <div class="expanded-cover-row">
          <label>
            <span>封面图 URL</span>
            <input v-model="form.coverUrl" name="coverUrl" autocomplete="off" spellcheck="false" placeholder="/uploads/2026/07/cover.jpg…" />
          </label>
          <button class="ghost-icon" type="button" title="上传封面" aria-label="上传封面" :disabled="uploadingCover" @click="chooseCoverImage">
            <LoaderCircle v-if="uploadingCover" :size="17" class="spin" />
            <ImagePlus v-else :size="17" />
          </button>
          <div class="expanded-cover-thumb" :class="{ failed: coverFailed }">
            <img v-if="coverPreview" :src="coverPreview" alt="封面预览" width="108" height="58" decoding="async" @error="coverFailed = true" @load="coverFailed = false" />
            <ImagePlus v-else :size="20" />
          </div>
        </div>

        <div class="markdown-toolbar compact-toolbar" aria-label="Markdown 工具栏">
          <button type="button" title="粗体" aria-label="粗体" @click="wrapSelection('**', '**', '粗体文字')"><Bold :size="16" /></button>
          <button type="button" title="斜体" aria-label="斜体" @click="formatItalic"><Italic :size="16" /></button>
          <button type="button" title="标题" aria-label="标题" @click="insertBlock('## ', '小标题')"><Heading2 :size="16" /></button>
          <button type="button" title="列表" aria-label="列表" @click="insertBlock('- ', '列表项')"><List :size="16" /></button>
          <button type="button" title="引用" aria-label="引用" @click="insertBlock('> ', '引用内容')"><Quote :size="16" /></button>
          <button type="button" title="代码" aria-label="代码" @click="wrapSelection('`', '`', 'code')"><Code2 :size="16" /></button>
          <button type="button" title="链接" aria-label="链接" @click="insertLink"><LinkIcon :size="16" /></button>
          <button type="button" title="表格" aria-label="表格" @click="insertTable"><Table :size="16" /></button>
          <button type="button" title="上传图片" aria-label="上传图片" :disabled="uploadingBody" @click="chooseBodyImage">
            <LoaderCircle v-if="uploadingBody" :size="16" class="spin" />
            <UploadCloud v-else :size="16" />
          </button>
        </div>

        <label class="visually-hidden" for="content-markdown-input">Markdown 内容</label>
        <div class="editor-textarea-shell expanded-shell" @dragover.prevent @drop.prevent="handleDrop">
          <pre ref="lineNumbersEl" class="line-numbers">{{ lineNumbers }}</pre>
          <textarea
            id="content-markdown-input"
            ref="contentInput"
            v-model="form.contentMarkdown"
            name="contentMarkdown"
            aria-label="Markdown 内容"
            placeholder="# 标题&#10;&#10;正文内容…"
            @paste="handlePaste"
            @scroll="syncLineScroll"
          />
        </div>

        <div class="markdown-tips compact-tips">
          <button
            class="markdown-tips-toggle"
            type="button"
            :aria-expanded="markdownTipsOpen"
            @click="markdownTipsOpen = !markdownTipsOpen"
          >
            <CircleHelp :size="15" />
            Markdown 快捷方式
          </button>
          <div v-if="markdownTipsOpen" class="markdown-tips-panel">
            <button
              v-for="tip in markdownTips"
              :key="tip.action"
              class="markdown-tip-item"
              type="button"
              @click="insertMarkdownTip(tip.action)"
            >
              <span>{{ tip.label }}</span>
              <code>{{ tip.syntax }}</code>
            </button>
          </div>
        </div>

        <div class="editor-footbar compact-footbar">
          <span>字数：{{ wordCount }}</span>
          <span>行数：{{ lineCount }}</span>
          <div class="form-actions">
            <button class="secondary-button" type="button" :disabled="saving" @click="openPublishDialog('DRAFT')">
              <PencilLine :size="17" />
              保存草稿
            </button>
            <button class="primary-button" type="button" :disabled="saving" @click="openPublishDialog('PUBLISHED')">
              <Send :size="17" />
              发布文章
            </button>
          </div>
        </div>
      </section>

      <section class="writer-pane expanded-preview-pane">
        <div class="writer-pane-heading">
          <strong>预览</strong>
          <span v-if="errorMessage">{{ errorMessage }}</span>
        </div>
        <article class="editor-preview markdown-body" v-html="previewHtml"></article>
      </section>
    </div>

    <div v-if="publishDialogOpen" class="publish-dialog-backdrop" @click.self="closePublishDialog">
      <form
        ref="publishDialogRef"
        class="publish-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="publish-dialog-title"
        @submit.prevent="submitPostDialog"
        @keydown.esc.prevent.stop="closePublishDialog"
        @keydown.tab="trapPublishDialogFocus"
      >
        <header class="publish-dialog-header">
          <div class="publish-dialog-title">
            <span class="publish-dialog-icon"><PencilLine :size="20" /></span>
            <div>
              <h3 id="publish-dialog-title">{{ dialogTitle }}</h3>
              <p>补全文章信息后继续。</p>
            </div>
          </div>
          <button class="ghost-icon" type="button" aria-label="关闭" title="关闭" @click="closePublishDialog">
            <X :size="18" />
          </button>
        </header>

        <div class="publish-dialog-grid">
          <label>
            <span>标题 *</span>
            <input ref="publishTitleRef" v-model="form.title" name="title" autocomplete="off" placeholder="再谈费曼学习法：如何让知识真正属于你…" @blur="makeSlug" />
          </label>
          <label>
            <span>Slug *</span>
            <input v-model="form.slug" name="slug" autocomplete="off" spellcheck="false" placeholder="feynman-learning…" />
          </label>
          <label>
            <span>分类</span>
            <select v-model="form.categoryId" name="categoryId">
              <option :value="null">未分类</option>
              <option v-for="category in categories" :key="category.id" :value="category.id">
                {{ category.name }}
              </option>
            </select>
          </label>
          <div class="publish-dialog-field tag-entry-field">
            <span>标签</span>
            <div class="tag-entry-control">
              <div class="tag-chip-list" aria-label="已选标签">
                <button
                  v-for="tag in selectedTags"
                  :key="tag.id"
                  class="tag-chip"
                  type="button"
                  :aria-label="`移除标签 ${tag.name}`"
                  @click="removeTag(tag.id)"
                >
                  {{ tag.name }}
                  <X :size="14" />
                </button>
                <input
                  v-model="tagInput"
                  name="tagInput"
                  autocomplete="off"
                  :disabled="creatingTag"
                  placeholder="输入标签后按回车添加…"
                  aria-label="输入标签后按回车添加"
                  @input="syncTagInputValue"
                  @compositionend="syncTagInputValue"
                  @keydown.enter="preventTagFormSubmit"
                  @keyup.enter="handleTagEnter"
                  @keydown.backspace="removeLastTagOnBackspace"
                />
              </div>
              <LoaderCircle v-if="creatingTag" :size="17" class="spin tag-entry-spinner" />
            </div>
          </div>
        </div>

        <footer class="publish-dialog-actions">
          <p v-if="dialogErrorMessage" class="form-error" role="alert">{{ dialogErrorMessage }}</p>
          <button class="secondary-button" type="button" :disabled="saving" @click="closePublishDialog">取消</button>
          <button class="primary-button" type="submit" :disabled="saving">
            <LoaderCircle v-if="saving" :size="17" class="spin" />
            <Send v-else-if="pendingStatus === 'PUBLISHED'" :size="17" />
            <PencilLine v-else :size="17" />
            {{ dialogActionText }}
          </button>
        </footer>
      </form>
    </div>
  </div>
</template>
