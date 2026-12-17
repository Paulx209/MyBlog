<script setup lang="ts">
import { articleMarkdown } from '@/services/sideNotes'
import { visit } from '@/services/keepsakes'
import { useSideNotes } from '@/composables/useSideNotes'
import { ArrowLeft, ArrowRight, BookOpen, ChevronDown, X } from '@lucide/vue'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'

import PostComments from '@/components/PostComments.vue'
import { articleScrollBehavior, useArticleToc, useReadingProgress } from '@/composables/useArticleToc'
import { DEFAULT_SITE_PROFILE } from '@/config/site'
import {
  api,
  ApiError,
  type PostDetailResponse,
  type SiteProfileResponse,
} from '@/services/api'
import { articleCoverUrl, formatFullDate, postDate, readingMinutes } from '@/services/format'
import { absoluteUrl, setPageMeta } from '@/services/seo'

interface TocItem {
  id: string
  level: 2 | 3
  text: string
}

interface LightboxImage {
  src: string
  alt: string
  width?: number
  height?: number
}

const route = useRoute()
const post = ref<PostDetailResponse | null>(null)
const profile = ref<SiteProfileResponse | null>(null)
const loading = ref(true)
const missing = ref(false)
const loadError = ref('')
const lightboxImage = ref<LightboxImage | null>(null)
const zoomed = ref(false)
const lightboxCloseRef = ref<HTMLButtonElement | null>(null)
const zoomRef = ref<HTMLElement | null>(null)
const lightboxReturnFocus = ref<HTMLElement | null>(null)
const postContentRef = ref<HTMLElement | null>(null)
let loadRequestId = 0

const {
  tocOpen,
  tocControlRef,
  tocTriggerRef,
  toggleToc,
  closeTocFromOutside,
  closeTocFromEscape,
  resetToc,
} = useArticleToc()

const md = articleMarkdown()

const defaultImageRenderer = md.renderer.rules.image
md.renderer.rules.image = (tokens, idx, options, env, self) => {
  const token = tokens[idx]
  token.attrSet('loading', 'lazy')
  token.attrSet('decoding', 'async')
  token.attrSet('tabindex', '0')
  token.attrSet('role', 'button')
  token.attrSet('aria-haspopup', 'dialog')
  token.attrSet('aria-label', token.content ? `查看大图：${token.content}` : '查看正文图片大图')
  return defaultImageRenderer ? defaultImageRenderer(tokens, idx, options, env, self) : self.renderToken(tokens, idx, options)
}

const cleanMarkdown = computed(() =>
  stripLeadingDuplicateContent(post.value?.contentMarkdown || '', post.value?.title || '', post.value?.coverUrl || ''),
)

const renderedContent = computed(() => renderMarkdown(cleanMarkdown.value))
const html = computed(() => renderedContent.value.html)
useSideNotes(postContentRef, html)
const tocItems = computed(() => renderedContent.value.toc)
const { activeHeadingId, readingProgress, tocPanelRef } = useReadingProgress(postContentRef, tocOpen)
watch(postContentRef, (body, _, cleanup) => {
  const id = post.value?.id
  const end = body?.querySelector('.article-end-marker')
  if (!end || !id) return
  const observer = new IntersectionObserver(([entry]) => {
    if (!entry.isIntersecting) return
    visit('read', new Date(), null, id)
    observer.disconnect()
  })
  observer.observe(end)
  cleanup(() => observer.disconnect())
}, { flush: 'post' })
const minutes = computed(() => readingMinutes(cleanMarkdown.value))

function normalizeText(value: string) {
  return value.replace(/\s+/g, ' ').trim().toLowerCase()
}

function normalizeUrl(value: string) {
  return value.trim().replace(/^<|>$/g, '')
}

function markdownImageUrl(line: string) {
  const match = line.match(/^\s*!\[[^\]]*]\((<[^>]+>|[^\s)]+)(?:\s+["'][^"']*["'])?\)\s*$/)
  return match ? normalizeUrl(match[1]) : ''
}

function stripLeadingDuplicateContent(markdown: string, title: string, coverUrl: string) {
  const lines = markdown.replace(/\r\n/g, '\n').split('\n')
  let index = firstContentLine(lines)

  if (index >= 0) {
    const heading = lines[index].match(/^\s*#\s+(.+?)\s*#*\s*$/)
    if (heading && normalizeText(heading[1]) === normalizeText(title)) {
      lines.splice(index, 1)
    }
  }

  index = firstContentLine(lines)
  if (index >= 0 && coverUrl && markdownImageUrl(lines[index]) === normalizeUrl(coverUrl)) {
    lines.splice(index, 1)
  }

  return lines.join('\n').trimStart()
}

function firstContentLine(lines: string[]) {
  return lines.findIndex((line) => line.trim().length > 0)
}

function renderMarkdown(markdown: string): { html: string; toc: TocItem[] } {
  const tokens = md.parse(markdown, {})
  const toc: TocItem[] = []

  const end = tokens.findIndex(token => token.type === 'footnote_block_open')
  tokens.forEach((token, index) => {
    if (end !== -1 && index >= end) return
    if (token.type !== 'heading_open' || (token.tag !== 'h2' && token.tag !== 'h3')) {
      return
    }

    const inlineToken = tokens[index + 1]
    const text = inlineToken?.type === 'inline' ? inlineToken.content.replace(/\[\^[^\]]+\]/g, '').trim() : ''
    if (!text) {
      return
    }

    const id = `section-${toc.length + 1}`
    token.attrSet('id', id)
    token.attrSet('tabindex', '-1')
    toc.push({ id, level: token.tag === 'h2' ? 2 : 3, text })
  })

  return {
    html: md.renderer.render(tokens, md.options, {}),
    toc,
  }
}

function articleDescription(item: PostDetailResponse) {
  if (item.summary?.trim()) {
    return item.summary.trim()
  }
  return cleanMarkdown.value.replace(/[#>*_`[\]()]/g, '').replace(/\s+/g, ' ').trim().slice(0, 150) || item.title
}

function setArticleMeta(item: PostDetailResponse) {
  const siteName = profile.value?.siteName?.trim()
    || profile.value?.displayName?.trim()
    || DEFAULT_SITE_PROFILE.siteName
  setPageMeta({
    title: `${item.title} - ${siteName}`,
    description: articleDescription(item),
    type: 'article',
    url: absoluteUrl(`/posts/${item.slug}`),
    image: articleCoverUrl(item),
  })
}

function preferredScrollBehavior(): ScrollBehavior {
  return articleScrollBehavior(window.matchMedia('(prefers-reduced-motion: reduce)').matches)
}

function returnToTop() {
  window.history.replaceState(window.history.state, '', window.location.pathname + window.location.search)
  document.getElementById('post-title')?.focus({ preventScroll: true })
  window.scrollTo({ top: 0, behavior: preferredScrollBehavior() })
}

// 分享链接里的中文锚点是百分号编码的，且残缺序列会让 decodeURIComponent 抛错
function decodeHashId(hash: string) {
  const raw = hash.slice(1)
  if (!raw) {
    return ''
  }
  try {
    return decodeURIComponent(raw)
  } catch {
    return raw
  }
}

function scrollToHeading(id: string, updateHash = true) {
  // 标题 id 可能来自 URL hash，未转义直接拼进选择器会让 querySelector 抛 SyntaxError
  const heading = postContentRef.value?.querySelector<HTMLElement>(`#${CSS.escape(id)}`)
  if (!heading) {
    return
  }
  if (updateHash) {
    window.history.replaceState(window.history.state, '', `#${id}`)
  }
  heading.focus({ preventScroll: true })
  heading.scrollIntoView({
    behavior: preferredScrollBehavior(),
    block: 'start',
  })
}

function handleTocLinkClick(event: MouseEvent, id: string) {
  if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) {
    return
  }
  event.preventDefault()
  tocOpen.value = false
  scrollToHeading(id)
}

function handleDocumentPointerDown(event: PointerEvent) {
  closeTocFromOutside(event.target)
}

function openLightboxFromEvent(event: MouseEvent | KeyboardEvent) {
  const target = event.target
  if (!(target instanceof HTMLImageElement)) {
    return
  }
  if (event instanceof KeyboardEvent && event.key !== 'Enter' && event.key !== ' ') {
    return
  }
  event.preventDefault()

  lightboxReturnFocus.value = target
  zoomed.value = false
  lightboxImage.value = {
    src: target.currentSrc || target.src,
    alt: target.alt || '正文图片',
    width: target.naturalWidth || undefined,
    height: target.naturalHeight || undefined,
  }
  void nextTick(() => lightboxCloseRef.value?.focus())
}

function closeLightbox() {
  const returnFocus = lightboxReturnFocus.value
  lightboxImage.value = null
  lightboxReturnFocus.value = null
  void nextTick(() => returnFocus?.focus())
}

function keepLightboxFocus(event: KeyboardEvent) {
  event.preventDefault()
  const next = event.target === lightboxCloseRef.value ? zoomRef.value : lightboxCloseRef.value
  next?.focus()
}

function handleKeydown(event: KeyboardEvent) {
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
    resetToc()
    if (lightboxImage.value) event.preventDefault()
    return
  }
  if (event.key !== 'Escape') {
    return
  }
  if (lightboxImage.value) {
    closeLightbox()
    return
  }
  if (closeTocFromEscape()) {
    event.preventDefault()
  }
}

async function load() {
  const requestId = ++loadRequestId
  const slug = String(route.params.slug)
  loading.value = true
  missing.value = false
  loadError.value = ''
  resetToc()
  lightboxImage.value = null
  try {
    const [postData, profileData] = await Promise.all([
      api.publicPost(slug),
      profile.value ? Promise.resolve(profile.value) : api.publicSiteProfile().catch(() => null),
    ])
    if (requestId !== loadRequestId) {
      return
    }
    post.value = postData
    profile.value = profileData
    setArticleMeta(postData)
    loading.value = false
    await nextTick()
    if (requestId !== loadRequestId) {
      return
    }
    const hashHeadingId = decodeHashId(route.hash)
    if (hashHeadingId) {
      scrollToHeading(hashHeadingId, false)
    }
  } catch (error) {
    if (requestId !== loadRequestId) {
      return
    }
    if (error instanceof ApiError && error.status === 404) {
      missing.value = true
      post.value = null
      return
    }
    post.value = null
    loadError.value = error instanceof Error ? error.message : '文章暂时加载失败，请稍后重试。'
  } finally {
    if (requestId === loadRequestId) {
      loading.value = false
    }
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown, true)
  document.addEventListener('pointerdown', handleDocumentPointerDown)
  void load()
})

onBeforeUnmount(() => {
  loadRequestId += 1
  window.removeEventListener('keydown', handleKeydown, true)
  document.removeEventListener('pointerdown', handleDocumentPointerDown)
})

watch(() => route.params.slug, load)
</script>

<template>
  <div v-if="loading" class="public-empty is-loading" role="status">正在打开文章…</div>
  <div v-else-if="loadError" class="public-empty is-error" role="alert">
    <strong>文章暂时无法打开</strong>
    <span>{{ loadError }}</span>
    <button class="public-state-action" type="button" @click="load()">重新加载</button>
  </div>
  <div v-else-if="missing || !post" class="public-empty is-empty">
    <strong>没有找到这篇文章</strong>
    <span>它可能尚未发布，或者地址已经发生变化。</span>
    <RouterLink class="public-state-action" to="/">返回首页</RouterLink>
  </div>
  <div v-else class="post-detail-shell">
    <aside
      v-if="tocItems.length"
      ref="tocControlRef"
      class="article-toc-dock"
      :class="{ open: tocOpen }"
      aria-label="文章目录控件"
    >
      <strong class="article-toc-title">文章目录</strong>
      <button
        ref="tocTriggerRef"
        type="button"
        class="article-toc-trigger"
        :aria-expanded="tocOpen"
        aria-controls="article-toc-panel"
        aria-label="文章目录"
        title="文章目录"
        @click="toggleToc"
      >
        文章目录 <ChevronDown :size="17" aria-hidden="true" />
      </button>
      <nav ref="tocPanelRef" id="article-toc-panel" class="article-toc-links" aria-label="文章目录">
        <a
          v-for="item in tocItems"
          :key="item.id"
          :href="`#${item.id}`"
          :class="['toc-link', `level-${item.level}`, { active: activeHeadingId === item.id }]"
          :aria-current="activeHeadingId === item.id ? 'location' : undefined"
          @click="handleTocLinkClick($event, item.id)"
        >
          {{ item.text }}
        </a>
      </nav>
      <div class="reading-progress">
        <progress aria-label="阅读进度" max="100" :value="readingProgress"></progress>
        <span>{{ readingProgress }}%</span>
      </div>
    </aside>

    <article class="post-detail" aria-labelledby="post-title">
    <header class="post-detail-head">
      <RouterLink
        v-if="post.seriesContext"
        class="series-post-breadcrumb"
        :to="`/series/${post.seriesContext.slug}`"
      >
        <BookOpen :size="14" aria-hidden="true" />
        <span>{{ post.seriesContext.title }}</span>
        <small>第 {{ post.seriesContext.currentChapterNumber }} / {{ post.seriesContext.chapterCount }} 章</small>
      </RouterLink>
      <h1 id="post-title" tabindex="-1">{{ post.title }}</h1>
      <div class="post-meta" aria-label="文章信息">
        <span>{{ formatFullDate(postDate(post)) }}</span>
        <span>{{ post.category?.name || '未分类' }}</span>
        <span>约 {{ minutes }} 分钟</span>
      </div>
      <p v-if="post.summary" class="article-lead">{{ post.summary }}</p>
    </header>

    <section class="post-content-column" aria-label="文章正文">
      <div
        ref="postContentRef"
        class="markdown-body post-content"
        @click="openLightboxFromEvent"
        @keydown="openLightboxFromEvent"
      >
        <div v-html="html"></div>
        <div class="article-end-marker" aria-hidden="true"></div>
      </div>
    </section>

    <nav v-if="post.seriesContext" class="series-post-navigation" aria-label="专栏章节导航">
      <RouterLink
        v-if="post.seriesContext.previousChapter"
        :to="`/posts/${post.seriesContext.previousChapter.slug}`"
        class="series-post-previous"
      >
        <ArrowLeft :size="15" aria-hidden="true" />
        <span>
          <small>上一章 · {{ post.seriesContext.previousChapter.number }}</small>
          <strong>{{ post.seriesContext.previousChapter.title }}</strong>
        </span>
      </RouterLink>
      <span v-else class="series-post-navigation-placeholder"></span>
      <RouterLink class="series-post-directory" :to="`/series/${post.seriesContext.slug}`">
        <BookOpen :size="15" aria-hidden="true" />
        返回目录
      </RouterLink>
      <RouterLink
        v-if="post.seriesContext.nextChapter"
        :to="`/posts/${post.seriesContext.nextChapter.slug}`"
        class="series-post-next"
      >
        <span>
          <small>下一章 · {{ post.seriesContext.nextChapter.number }}</small>
          <strong>{{ post.seriesContext.nextChapter.title }}</strong>
        </span>
        <ArrowRight :size="15" aria-hidden="true" />
      </RouterLink>
      <span v-else class="series-post-navigation-placeholder"></span>
    </nav>

    <footer v-if="profile" class="post-detail-footer">
      <section class="post-author-card" aria-labelledby="post-author-heading">
        <img
          v-if="profile.avatarUrl"
          :src="profile.avatarUrl"
          :alt="`${profile.displayName} 的头像`"
          width="64"
          height="64"
          loading="lazy"
          decoding="async"
        />
        <div class="post-author-copy">
          <small>关于作者</small>
          <h2 id="post-author-heading">{{ profile.displayName }}</h2>
          <p v-if="profile.bio || profile.slogan">{{ profile.bio || profile.slogan }}</p>
        </div>
        <RouterLink class="post-author-link" to="/about" :aria-label="`查看作者：${profile.displayName}`">
          查看作者
        </RouterLink>
      </section>
    </footer>

    <PostComments v-if="post.commentsEnabled" :slug="post.slug" />

    <nav class="article-end" aria-label="阅读导航">
      <RouterLink to="/">← 返回首页</RouterLink>
      <button type="button" @click="returnToTop">回到顶部 ↑</button>
    </nav>

      <Teleport to="body">
      <div
        v-if="lightboxImage"
        class="markdown-lightbox"
        role="dialog"
        aria-modal="true"
        aria-label="正文图片预览"
        aria-describedby="markdown-lightbox-caption"
        @click.self="closeLightbox"
        @keydown.tab="keepLightboxFocus"
      >
        <button ref="lightboxCloseRef" type="button" aria-label="关闭图片预览" title="关闭图片预览" @click="closeLightbox">
          <X :size="22" aria-hidden="true" />
        </button>
        <div class="lightbox-viewport" :class="{ 'is-zoomed': zoomed }">
          <img
            ref="zoomRef"
            role="button"
            tabindex="0"
            :aria-label="zoomed ? '缩小图片' : '放大图片'"
            :src="lightboxImage.src"
            :alt="lightboxImage.alt"
            :width="lightboxImage.width"
            :height="lightboxImage.height"
            decoding="async"
            @click="zoomed = !zoomed"
            @keydown.enter.prevent="zoomed = !zoomed"
            @keydown.space.prevent="zoomed = !zoomed"
          />
        </div>
        <span id="markdown-lightbox-caption">{{ lightboxImage.alt }}</span>
      </div>
      </Teleport>
    </article>
  </div>
</template>
