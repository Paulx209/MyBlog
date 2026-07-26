<script setup lang="ts">
import MarkdownIt from 'markdown-it'
import { ArrowLeft, ArrowRight, Bookmark, BookOpen, CalendarDays, CheckCircle2, Clock, FolderOpen, ListTree, RotateCcw, X } from '@lucide/vue'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'

import PostComments from '@/components/PostComments.vue'
import ReadingCup from '@/components/ReadingCup.vue'
import ReadingModeSwitch from '@/components/ReadingModeSwitch.vue'
import { useReadingState } from '@/composables/useReadingState'
import { DEFAULT_SITE_PROFILE } from '@/config/site'
import {
  api,
  ApiError,
  type PostDetailResponse,
  type SiteProfileResponse,
} from '@/services/api'
import { formatFullDate, postDate, readingMinutes } from '@/services/format'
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
const tocOpen = ref(false)
const activeHeadingId = ref('')
const lightboxImage = ref<LightboxImage | null>(null)
const lightboxCloseRef = ref<HTMLButtonElement | null>(null)
const lightboxReturnFocus = ref<HTMLElement | null>(null)
const postContentRef = ref<HTMLElement | null>(null)
const liveReadingProgress = ref(0)
const cupPouring = ref(false)
let headingObserver: IntersectionObserver | null = null
let readingProgressTimer: number | undefined
let cupSettleTimer: number | undefined
let readingProgressFrame: number | undefined
let loadRequestId = 0
const { progressFor, isSaved, isRead, updateProgress, toggleSaved, markRead } = useReadingState()

const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
})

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
const tocItems = computed(() => renderedContent.value.toc)
const minutes = computed(() => readingMinutes(cleanMarkdown.value))
const storedReadingProgress = computed(() => (post.value ? progressFor(post.value.slug) : 0))
const currentReadingProgress = computed(() => Math.round(Math.max(storedReadingProgress.value, liveReadingProgress.value)))
const currentPostSaved = computed(() => (post.value ? isSaved(post.value.slug) : false))
const currentPostRead = computed(() => currentReadingProgress.value >= 95 || (post.value ? isRead(post.value.slug) : false))
const canContinueReading = computed(() => currentReadingProgress.value >= 5 && currentReadingProgress.value < 95)
const cupStatusText = computed(() => {
  if (currentPostRead.value) {
    return '本篇已读完'
  }
  if (cupPouring.value) {
    return '正在注入进度'
  }
  return currentReadingProgress.value > 0 ? '继续阅读' : '开始阅读'
})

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

  tokens.forEach((token, index) => {
    if (token.type !== 'heading_open' || (token.tag !== 'h2' && token.tag !== 'h3')) {
      return
    }

    const inlineToken = tokens[index + 1]
    const text = inlineToken?.type === 'inline' ? inlineToken.content.trim() : ''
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
    image: item.coverUrl || null,
  })
}

function setupHeadingObserver() {
  headingObserver?.disconnect()
  activeHeadingId.value = tocItems.value[0]?.id || ''

  if (!postContentRef.value || tocItems.value.length === 0) {
    return
  }

  const headings = tocItems.value
    .map((item) => postContentRef.value?.querySelector<HTMLElement>(`#${item.id}`))
    .filter((element): element is HTMLElement => Boolean(element))

  headingObserver = new IntersectionObserver(
    (entries) => {
      const visible = entries
        .filter((entry) => entry.isIntersecting)
        .sort((left, right) => left.boundingClientRect.top - right.boundingClientRect.top)

      if (visible[0]) {
        activeHeadingId.value = visible[0].target.id
      }
    },
    {
      rootMargin: '-18% 0px -68% 0px',
      threshold: [0, 1],
    },
  )

  headings.forEach((heading) => headingObserver?.observe(heading))
}

function preferredScrollBehavior(): ScrollBehavior {
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth'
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
  scrollToHeading(id)
}

function getCurrentArticleProgress() {
  const element = postContentRef.value
  if (!element) {
    return 0
  }

  const pageBottom = Math.max(document.documentElement.scrollHeight - window.innerHeight, 1)
  const start = Math.max(element.offsetTop - window.innerHeight * 0.45, 0)
  const end = Math.max(pageBottom, start + 1)
  const current = Math.min(Math.max(window.scrollY - start, 0), end - start)
  return Math.min(100, (current / (end - start)) * 100)
}

function persistCurrentReadingProgress() {
  if (!post.value) {
    return
  }
  const nextProgress = Math.max(liveReadingProgress.value, getCurrentArticleProgress())
  liveReadingProgress.value = nextProgress
  updateProgress(post.value.slug, nextProgress)
}

function showCupPouring() {
  cupPouring.value = true
  window.clearTimeout(cupSettleTimer)
  cupSettleTimer = window.setTimeout(() => {
    cupPouring.value = false
  }, 460)
}

function updateLiveReadingProgress() {
  readingProgressFrame = undefined
  const nextProgress = getCurrentArticleProgress()
  if (nextProgress <= liveReadingProgress.value + 0.2) {
    return
  }
  liveReadingProgress.value = nextProgress
  showCupPouring()
}

function handleReadingScroll() {
  if (readingProgressFrame === undefined) {
    readingProgressFrame = window.requestAnimationFrame(updateLiveReadingProgress)
  }
  window.clearTimeout(readingProgressTimer)
  readingProgressTimer = window.setTimeout(persistCurrentReadingProgress, 120)
}

function toggleCurrentSaved() {
  if (post.value) {
    toggleSaved(post.value.slug)
  }
}

function markCurrentPostRead() {
  if (post.value) {
    liveReadingProgress.value = 100
    markRead(post.value.slug)
    showCupPouring()
  }
}

function continueReading() {
  const element = postContentRef.value
  if (!element) {
    return
  }

  const pageBottom = Math.max(document.documentElement.scrollHeight - window.innerHeight, 1)
  const start = Math.max(element.offsetTop - window.innerHeight * 0.45, 0)
  const end = Math.max(pageBottom, start + 1)
  const targetTop = start + ((end - start) * currentReadingProgress.value) / 100
  window.scrollTo({
    top: Math.max(targetTop, 0),
    behavior: preferredScrollBehavior(),
  })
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
  lightboxCloseRef.value?.focus()
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') {
    closeLightbox()
  }
}

async function load() {
  const requestId = ++loadRequestId
  const slug = String(route.params.slug)
  liveReadingProgress.value = 0
  cupPouring.value = false
  window.clearTimeout(cupSettleTimer)
  if (readingProgressFrame !== undefined) {
    window.cancelAnimationFrame(readingProgressFrame)
    readingProgressFrame = undefined
  }
  loading.value = true
  missing.value = false
  loadError.value = ''
  tocOpen.value = false
  lightboxImage.value = null
  headingObserver?.disconnect()
  try {
    const [postData, profileData] = await Promise.all([
      api.publicPost(slug),
      profile.value ? Promise.resolve(profile.value) : api.publicSiteProfile().catch(() => null),
    ])
    if (requestId !== loadRequestId) {
      return
    }
    post.value = postData
    liveReadingProgress.value = progressFor(postData.slug)
    profile.value = profileData
    setArticleMeta(postData)
    await nextTick()
    if (requestId !== loadRequestId) {
      return
    }
    setupHeadingObserver()
    persistCurrentReadingProgress()
    const hashHeadingId = decodeHashId(route.hash)
    if (hashHeadingId) {
      scrollToHeading(hashHeadingId, false)
    } else if (route.query.resume === '1' && progressFor(postData.slug) >= 5) {
      window.requestAnimationFrame(continueReading)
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
  window.addEventListener('keydown', handleKeydown)
  window.addEventListener('scroll', handleReadingScroll, { passive: true })
  void load()
})

onBeforeUnmount(() => {
  persistCurrentReadingProgress()
  loadRequestId += 1
  window.clearTimeout(readingProgressTimer)
  window.clearTimeout(cupSettleTimer)
  if (readingProgressFrame !== undefined) {
    window.cancelAnimationFrame(readingProgressFrame)
  }
  headingObserver?.disconnect()
  window.removeEventListener('keydown', handleKeydown)
  window.removeEventListener('scroll', handleReadingScroll)
})

watch(() => route.params.slug, load)
watch(
  () => tocItems.value.map((item) => item.id).join('|'),
  () => {
    void nextTick(setupHeadingObserver)
  },
  { flush: 'post' },
)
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
  <article
    v-else
    class="post-detail"
    aria-labelledby="post-title"
  >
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
      <h1 id="post-title">{{ post.title }}</h1>
      <blockquote v-if="post.summary" class="post-summary-quote">{{ post.summary }}</blockquote>
      <div class="post-meta" aria-label="文章信息">
        <span><CalendarDays :size="15" /> {{ formatFullDate(postDate(post)) }}</span>
        <span><FolderOpen :size="15" /> {{ post.category?.name || '未分类' }}</span>
        <span><Clock :size="15" /> 约 {{ minutes }} 分钟</span>
      </div>
    </header>

    <div class="post-detail-layout">
      <section class="post-content-column" aria-label="文章正文">
        <div
          ref="postContentRef"
          class="markdown-body post-content"
          @click="openLightboxFromEvent"
          @keydown="openLightboxFromEvent"
        >
          <div v-html="html"></div>
        </div>
      </section>

      <aside class="article-side-rail" aria-label="文章辅助信息">
        <section class="reading-state-rail reading-cup-rail" aria-labelledby="reading-state-heading">
          <div class="rail-card-heading">
            <span class="reading-cup-label-mark" aria-hidden="true"></span>
            <h2 id="reading-state-heading">阅读杯</h2>
          </div>
          <div class="reading-cup-rail-visual">
            <ReadingCup
              :progress="currentReadingProgress"
              size="rail"
              :pouring="cupPouring"
              show-value
            />
            <p aria-live="polite">{{ cupStatusText }}</p>
          </div>
          <ReadingModeSwitch />
          <div class="reading-actions">
            <button
              type="button"
              class="reading-action-button"
              :class="{ active: currentPostSaved }"
              :aria-pressed="currentPostSaved"
              @click="toggleCurrentSaved"
            >
              <Bookmark :size="15" aria-hidden="true" />
              <span>{{ currentPostSaved ? '已稍后读' : '稍后读' }}</span>
            </button>
            <button
              type="button"
              class="reading-action-button"
              :class="{ active: currentPostRead }"
              :aria-pressed="currentPostRead"
              @click="markCurrentPostRead"
            >
              <CheckCircle2 :size="15" aria-hidden="true" />
              <span>{{ currentPostRead ? '已读' : '标记已读' }}</span>
            </button>
            <button v-if="canContinueReading" type="button" class="reading-action-button" @click="continueReading">
              <RotateCcw :size="15" aria-hidden="true" />
              <span>继续阅读</span>
            </button>
          </div>
        </section>

        <section v-if="tocItems.length" class="article-toc-card" :class="{ open: tocOpen }" aria-labelledby="article-toc-heading">
          <button
            id="article-toc-heading"
            type="button"
            class="article-toc-toggle"
            :aria-expanded="tocOpen"
            aria-controls="article-toc-panel"
            @click="tocOpen = !tocOpen"
          >
            <ListTree :size="17" aria-hidden="true" />
            <span>文章目录</span>
          </button>
          <nav v-show="tocOpen" id="article-toc-panel" class="article-toc-panel" aria-label="文章目录">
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
        </section>

      </aside>
    </div>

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

    <Teleport to="body">
      <div
        v-if="lightboxImage"
        class="markdown-lightbox"
        role="dialog"
        aria-modal="true"
        aria-label="正文图片预览"
        aria-describedby="markdown-lightbox-caption"
        @click.self="closeLightbox"
        @keydown.esc="closeLightbox"
        @keydown.tab="keepLightboxFocus"
      >
        <button ref="lightboxCloseRef" type="button" aria-label="关闭图片预览" title="关闭图片预览" @click="closeLightbox">
          <X :size="22" aria-hidden="true" />
        </button>
        <img
          :src="lightboxImage.src"
          :alt="lightboxImage.alt"
          :width="lightboxImage.width"
          :height="lightboxImage.height"
          decoding="async"
        />
        <span id="markdown-lightbox-caption">{{ lightboxImage.alt }}</span>
      </div>
    </Teleport>
  </article>
</template>
