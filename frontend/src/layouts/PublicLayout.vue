<script setup lang="ts">
import { Check, Code2, Moon, Palette, Rss, Search, Send, Sun } from '@lucide/vue'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch, type CSSProperties } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'

import FogBrandMark from '@/components/FogBrandMark.vue'
import PublicBootCover from '@/components/PublicBootCover.vue'
import GitHubMark from '@/components/GitHubMark.vue'
import PublicCommandPalette from '@/components/PublicCommandPalette.vue'
import RainReadingBackdrop from '@/components/RainReadingBackdrop.vue'
import ReadingModeSwitch from '@/components/ReadingModeSwitch.vue'
import homeAmbientImageUrl from '@/assets/home-coder-studio.png'
import { usePublicTheme, type PublicThemeMode } from '@/composables/usePublicTheme'
import { useReadingMode } from '@/composables/useReadingMode'
import { DEFAULT_SITE_PROFILE } from '@/config/site'
import {
  api,
  type CategoryResponse,
  type PostSummaryResponse,
  type PresenceStatusResponse,
  type SiteProfileResponse,
  type TagResponse,
} from '@/services/api'
import { setPageMeta } from '@/services/seo'

const route = useRoute()
const router = useRouter()
const BOOT_SESSION_KEY = 'taoge-blog-home-boot-seen'
const profile = ref<SiteProfileResponse | null>(null)
const posts = ref<PostSummaryResponse[]>([])
const categories = ref<CategoryResponse[]>([])
const tags = ref<TagResponse[]>([])
const commandOpen = ref(false)
const themeOpen = ref(false)
const themeTrigger = ref<HTMLButtonElement | null>(null)
const themeRoot = ref<HTMLElement | null>(null)
const publicShellRef = ref<HTMLElement | null>(null)
const bootPresence = ref<PresenceStatusResponse | null>(null)
const bootPresenceUnavailable = ref(false)
const bootPresenceLoading = ref(false)
const bootCoverVisible = ref(route.name === 'home' && !hasSeenBootCover())
const bootCoverEntered = ref(false)
const showBootScene = ref(typeof window !== 'undefined' && window.matchMedia('(min-width: 761px)').matches)
const showAmbientScene = ref(typeof window !== 'undefined' && window.matchMedia('(min-width: 1366px)').matches)
let bootSceneMedia: MediaQueryList | null = null
let ambientSceneMedia: MediaQueryList | null = null

const {
  accentPresets,
  themeMode,
  selectedAccentId,
  customAccentInput,
  publicThemeStyle,
  setThemeMode,
  setAccentPreset,
  setCustomAccent,
  resetArticleCoverAccent,
} = usePublicTheme()
const { readingMode, setReadingMode } = useReadingMode()

const navItems = [
  { label: '首页', to: '/' },
  { label: '专栏', to: '/series' },
  { label: '探索', to: '/explore' },
  { label: '项目', to: '/projects' },
  { label: '关于', to: '/about' },
]

const siteName = computed(() => profile.value?.siteName?.trim() || DEFAULT_SITE_PROFILE.siteName)
const displayName = computed(() => profile.value?.displayName?.trim() || DEFAULT_SITE_PROFILE.displayName)
const slogan = computed(() => profile.value?.slogan?.trim() || '')
const avatarUrl = computed(() => profile.value?.avatarUrl?.trim() || DEFAULT_SITE_PROFILE.avatarUrl)
const homeSceneImageUrl = computed(() => profile.value?.bootCoverImageUrl?.trim() || homeAmbientImageUrl)
const bootSceneImageUrl = computed(() => showBootScene.value ? homeSceneImageUrl.value : '')
const homeAmbientStyle = computed<CSSProperties>(() => ({
  '--public-home-ambient-image': `url(${JSON.stringify(homeSceneImageUrl.value)})`,
}))
const currentYear = new Date().getFullYear()
const isArticleRoute = computed(() => route.name === 'post-detail')
const isWideRoute = computed(() => isArticleRoute.value || route.name === 'about')

function isActive(path: string) {
  return path === '/' ? route.path === '/' : route.path.startsWith(path)
}

function hasSeenBootCover() {
  if (typeof window === 'undefined') {
    return true
  }
  try {
    return window.sessionStorage.getItem(BOOT_SESSION_KEY) === '1'
  } catch {
    return false
  }
}

function markBootCoverSeen() {
  bootCoverEntered.value = true
  try {
    window.sessionStorage.setItem(BOOT_SESSION_KEY, '1')
  } catch {
    // The cover remains usable when session storage is unavailable.
  }
}

async function loadBootPresence() {
  if (bootPresenceLoading.value || bootPresence.value) {
    return
  }
  bootPresenceLoading.value = true
  bootPresenceUnavailable.value = false
  try {
    bootPresence.value = await api.publicPresence()
  } catch {
    bootPresenceUnavailable.value = true
  } finally {
    bootPresenceLoading.value = false
  }
}

function syncBootCoverForRoute() {
  if (route.name !== 'home') {
    bootCoverVisible.value = false
    return
  }
  if (hasSeenBootCover()) {
    bootCoverVisible.value = false
    return
  }
  bootCoverVisible.value = true
  bootCoverEntered.value = false
  void loadBootPresence()
}

function enterBlog() {
  markBootCoverSeen()
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  publicShellRef.value?.scrollIntoView({
    behavior: reducedMotion ? 'auto' : 'smooth',
    block: 'start',
  })
}

function handleBootScroll() {
  if (bootCoverVisible.value && route.name === 'home' && window.scrollY > 20) {
    markBootCoverSeen()
  }
}

function handleBootKeydown(event: KeyboardEvent) {
  if (!bootCoverVisible.value || route.name !== 'home' || event.defaultPrevented) {
    return
  }
  const target = event.target
  if (target instanceof Element && target.closest('a, button, input, textarea, select, [contenteditable="true"]')) {
    return
  }
  if (event.key === 'Enter' || event.key === 'PageDown') {
    event.preventDefault()
    enterBlog()
  }
}

async function openCommandPalette() {
  closeThemePanel(false)
  commandOpen.value = true
  await nextTick()
}

function closeCommandPalette() {
  commandOpen.value = false
}

function handleCommandShortcut(event: KeyboardEvent) {
  if (event.defaultPrevented || event.repeat || event.altKey) {
    return
  }
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
    event.preventDefault()
    if (commandOpen.value) {
      closeCommandPalette()
    } else {
      void openCommandPalette()
    }
  }
}

function closeThemePanel(restoreFocus = false) {
  themeOpen.value = false
  if (restoreFocus) {
    void nextTick(() => themeTrigger.value?.focus())
  }
}

function toggleThemePanel() {
  const willOpen = !themeOpen.value
  if (willOpen) {
    closeCommandPalette()
  }
  themeOpen.value = willOpen
}

function handleThemeFocusOut() {
  window.setTimeout(() => {
    const root = themeRoot.value
    if (themeOpen.value && root && !root.contains(document.activeElement)) {
      closeThemePanel(false)
    }
  }, 0)
}

function chooseThemeMode(mode: PublicThemeMode) {
  if (mode === 'light' && readingMode.value === 'rain-night') {
    setReadingMode('default')
  }
  setThemeMode(mode)
}

function handleCustomAccent(event: Event) {
  const target = event.target as HTMLInputElement
  setCustomAccent(target.value)
}

function handleDocumentClick(event: MouseEvent) {
  const target = event.target as Node
  if (themeOpen.value && themeRoot.value && !themeRoot.value.contains(target)) {
    closeThemePanel(false)
  }
}

function syncSceneMedia() {
  showBootScene.value = bootSceneMedia?.matches ?? false
  showAmbientScene.value = ambientSceneMedia?.matches ?? false
}

function routeMeta() {
  const currentSiteName = siteName.value
  const description = profile.value?.slogan || profile.value?.bio || DEFAULT_SITE_PROFILE.bio
  const titleMap: Record<string, string> = {
    home: currentSiteName,
    series: `专栏 - ${currentSiteName}`,
    'series-detail': `专栏 - ${currentSiteName}`,
    explore: `探索 - ${currentSiteName}`,
    projects: `项目 - ${currentSiteName}`,
    about: `关于 - ${currentSiteName}`,
    'not-found': `页面未找到 - ${currentSiteName}`,
  }
  const routeName = String(route.name || '')
  if (routeName === 'post-detail' || routeName === 'series-detail') {
    return
  }
  const routeDescriptions: Record<string, string> = {
    series: '按章节阅读完整的专题与系列文章。',
    'series-detail': '浏览专栏目录与章节阅读进度。',
    explore: '按分类与标签探索博客内容。',
    projects: '查看作者持续维护的 GitHub 项目。',
    about: '关于作者和这个博客。',
    'not-found': '当前访问的页面不存在或已经移动。',
  }
  setPageMeta({
    title: titleMap[routeName] || currentSiteName,
    description: routeDescriptions[routeName] || description,
  })
}


watch(() => route.fullPath, () => {
  closeCommandPalette()
  closeThemePanel(false)
  syncBootCoverForRoute()
  if (route.name !== 'post-detail') {
    resetArticleCoverAccent()
  }
  routeMeta()
})

watch(profile, routeMeta)

onMounted(async () => {
  bootSceneMedia = window.matchMedia('(min-width: 761px)')
  ambientSceneMedia = window.matchMedia('(min-width: 1366px)')
  syncSceneMedia()
  bootSceneMedia.addEventListener('change', syncSceneMedia)
  ambientSceneMedia.addEventListener('change', syncSceneMedia)
  document.addEventListener('click', handleDocumentClick)
  window.addEventListener('scroll', handleBootScroll, { passive: true })
  window.addEventListener('keydown', handleBootKeydown)
  window.addEventListener('keydown', handleCommandShortcut)
  syncBootCoverForRoute()
  const [profileResult, postResult, categoryResult, tagResult] = await Promise.allSettled([
    api.publicSiteProfile(),
    api.publicPosts(),
    api.publicCategories(),
    api.publicTags(),
  ])
  if (profileResult.status === 'fulfilled') {
    profile.value = profileResult.value
  }
  if (postResult.status === 'fulfilled') {
    posts.value = postResult.value
  }
  if (categoryResult.status === 'fulfilled') {
    categories.value = categoryResult.value
  }
  if (tagResult.status === 'fulfilled') {
    tags.value = tagResult.value
  }
  routeMeta()
})

onBeforeUnmount(() => {
  bootSceneMedia?.removeEventListener('change', syncSceneMedia)
  ambientSceneMedia?.removeEventListener('change', syncSceneMedia)
  document.removeEventListener('click', handleDocumentClick)
  window.removeEventListener('scroll', handleBootScroll)
  window.removeEventListener('keydown', handleBootKeydown)
  window.removeEventListener('keydown', handleCommandShortcut)
})
</script>

<template>
  <PublicBootCover
    v-if="bootCoverVisible"
    :site-name="siteName"
    :theme="themeMode"
    :background-image-url="bootSceneImageUrl"
    :presence="bootPresence"
    :presence-unavailable="bootPresenceUnavailable"
    :entered="bootCoverEntered"
    :data-theme="themeMode"
    :style="publicThemeStyle"
    @enter="enterBlog"
  />

  <div
    v-if="showAmbientScene && (route.name === 'home' || route.name === 'explore')"
    class="public-home-ambient"
    :class="{ 'public-home-ambient--explore': route.name === 'explore' }"
    :data-theme="themeMode"
    :style="homeAmbientStyle"
    aria-hidden="true"
  ></div>

  <a class="public-skip-link" href="#public-main-content">跳到正文</a>

  <div
    id="public-home-content"
    ref="publicShellRef"
    class="public-shell"
    :class="{
      'public-shell--wide': isWideRoute,
      'public-shell--article': isArticleRoute,
      'public-shell--about': route.name === 'about',
      'public-shell--home': route.name === 'home',
      'public-shell--explore': route.name === 'explore',
      'public-shell--series': route.name === 'series' || route.name === 'series-detail',
      'public-shell--projects': route.name === 'projects',
    }"
    :data-theme="themeMode"
    :data-reading-mode="isArticleRoute ? readingMode : undefined"
    :style="publicThemeStyle"
  >
    <RainReadingBackdrop v-if="isArticleRoute && readingMode === 'rain-night'" />
    <aside v-if="!isWideRoute" class="public-sidebar">
      <section class="public-profile">
        <img :src="avatarUrl" :alt="displayName" width="86" height="86" loading="lazy" decoding="async" />
        <FogBrandMark :label="siteName" :theme="themeMode" />
        <p v-if="slogan">{{ slogan }}</p>
        <div class="public-socials">
          <a v-if="profile?.githubUrl" :href="profile.githubUrl" target="_blank" rel="noreferrer" aria-label="GitHub"><GitHubMark :size="17" /></a>
          <a v-if="profile?.twitterUrl" :href="profile.twitterUrl" target="_blank" rel="noreferrer" aria-label="Twitter"><Send :size="17" /></a>
          <a v-if="profile?.rssUrl" :href="profile.rssUrl" target="_blank" rel="noreferrer" aria-label="RSS"><Rss :size="17" /></a>
        </div>
      </section>

      <dl class="public-stats">
        <div>
          <dt>{{ posts.length }}</dt>
          <dd>日志</dd>
        </div>
        <div>
          <dt>{{ categories.length }}</dt>
          <dd>分类</dd>
        </div>
        <div>
          <dt>{{ tags.length }}</dt>
          <dd>标签</dd>
        </div>
      </dl>

      <nav class="public-side-nav" aria-label="前台导航">
        <RouterLink
          v-for="item in navItems"
          :key="item.to"
          :to="item.to"
          :class="{ active: isActive(item.to) }"
        >
          {{ item.label }}
        </RouterLink>
      </nav>

      <footer class="public-copyright">
        <span>© {{ currentYear }} {{ siteName }}</span>
      </footer>
    </aside>

    <main id="public-main-content" class="public-main" tabindex="-1">
      <header class="public-topbar">
        <RouterLink v-if="isWideRoute" class="public-topbar-brand" to="/">
          <span class="brand-mark"><Code2 :size="16" /></span>
          <span>
            <strong>{{ siteName }}</strong>
            <small v-if="slogan">{{ slogan }}</small>
          </span>
        </RouterLink>
        <nav v-if="isWideRoute" aria-label="顶部导航">
          <RouterLink
            v-for="item in navItems"
            :key="item.to"
            :to="item.to"
            :class="{ active: isActive(item.to) }"
          >
            {{ item.label }}
          </RouterLink>
        </nav>
        <div class="public-actions" :class="{ 'public-actions--only': !isWideRoute }">
          <div
            ref="themeRoot"
            class="public-theme"
            @focusout="handleThemeFocusOut"
            @keydown.esc.stop.prevent="closeThemePanel(true)"
          >
            <button
              ref="themeTrigger"
              type="button"
              class="public-theme-trigger"
              :aria-expanded="themeOpen"
              aria-controls="public-theme-panel"
              aria-label="主题设置"
              title="主题设置"
              @click.stop="toggleThemePanel"
            >
              <Sun v-if="themeMode === 'light'" :size="17" />
              <Moon v-else :size="17" />
            </button>
            <div v-if="themeOpen" id="public-theme-panel" class="public-theme-panel" aria-label="主题设置">
              <div class="theme-mode-switch" role="group" aria-label="明暗模式">
                <button type="button" :class="{ active: themeMode === 'light' }" @click="chooseThemeMode('light')">
                  <Sun :size="15" />
                  <span>浅色</span>
                </button>
                <button type="button" :class="{ active: themeMode === 'dark' }" @click="chooseThemeMode('dark')">
                  <Moon :size="15" />
                  <span>暗色</span>
                </button>
              </div>
              <ReadingModeSwitch v-if="isArticleRoute" compact />
              <div class="theme-swatches" role="group" aria-label="强调色">
                <button
                  v-for="preset in accentPresets"
                  :key="preset.id"
                  type="button"
                  :class="{ active: selectedAccentId === preset.id }"
                  :style="{ backgroundColor: preset.color }"
                  :aria-label="preset.label"
                  :title="preset.label"
                  @click="setAccentPreset(preset.id)"
                >
                  <Check v-if="selectedAccentId === preset.id" :size="14" />
                </button>
              </div>
              <label class="theme-custom-control">
                <Palette :size="15" />
                <span>自定义</span>
                <input :value="customAccentInput" name="customAccent" type="color" aria-label="自定义强调色" @input="handleCustomAccent" />
              </label>
            </div>
          </div>
          <button
            type="button"
            class="public-command-trigger"
            aria-controls="public-command-palette"
            aria-haspopup="dialog"
            :aria-expanded="commandOpen"
            aria-label="打开命令面板（CTRL K）"
            aria-keyshortcuts="Control+K Meta+K"
            title="命令面板（Ctrl / Cmd + K）"
            @click.stop="openCommandPalette"
          >
            <Search :size="17" />
            <span aria-hidden="true">CTRL K</span>
          </button>
        </div>
      </header>

      <RouterView />
      <PublicCommandPalette
        :open="commandOpen"
        :theme-mode="themeMode"
        :github-url="profile?.githubUrl"
        :rss-url="profile?.rssUrl"
        @close="closeCommandPalette"
        @set-theme="chooseThemeMode"
      />
    </main>
  </div>
</template>
