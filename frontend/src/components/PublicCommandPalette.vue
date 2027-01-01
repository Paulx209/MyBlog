<script setup lang="ts">
import {
  Check,
  Code2,
  Feather,
  FileText,
  Home,
  LibraryBig,
  Moon,
  Rss,
  Search,
  Sun,
  UserRound,
  X,
} from '@lucide/vue'
import { computed, nextTick, onBeforeUnmount, ref, watch, type Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import type { PublicThemeMode } from '@/composables/usePublicTheme'
import { articleScrollBehavior } from '@/composables/useArticleToc'
import { api, type PostSummaryResponse } from '@/services/api'
import { postDate } from '@/services/format'
import { journalDate } from '@/services/journal'

const props = defineProps<{
  open: boolean
  themeMode: PublicThemeMode
  githubUrl?: string | null
  rssUrl?: string | null
}>()

const emit = defineEmits<{
  close: []
  setTheme: [mode: PublicThemeMode]
}>()

type CommandGroupId = 'passages' | 'navigate' | 'appearance' | 'external'

interface PaletteCommand {
  id: string
  group: CommandGroupId
  label: string
  keywords: string[]
  icon: Component
  current?: boolean
  run: () => void | Promise<void>
}

interface CommandEntry {
  kind: 'command'
  key: string
  command: PaletteCommand
}

interface PostEntry {
  kind: 'post'
  key: string
  post: PostSummaryResponse
}

type PaletteEntry = CommandEntry | PostEntry

interface VisibleCommandGroup {
  id: CommandGroupId
  label: string
  entries: CommandEntry[]
}

const route = useRoute()
const router = useRouter()
const panelRef = ref<HTMLElement | null>(null)
const inputRef = ref<HTMLInputElement | null>(null)
const query = ref('')
const postResults = ref<PostSummaryResponse[]>([])
const searchLoading = ref(false)
const searchError = ref('')
const activeIndex = ref(0)
let searchTimer: number | undefined
let searchRequestId = 0
let restoreFocusTarget: HTMLElement | null = null

const trimmedQuery = computed(() => query.value.trim())

const passages = computed(() => {
  if (!props.open || route.name !== 'post-detail') return []
  const nodes = document.querySelectorAll<HTMLElement>(
    '.post-content > div > :is(h1, h2, h3, h4, p, pre, blockquote), .post-content li, .post-content tr',
  )
  return Array.from(nodes, (node) => ({ node, text: node.innerText.trim() }))
})

function passageEntries(): CommandEntry[] {
  const keyword = trimmedQuery.value.toLowerCase()
  const entries: CommandEntry[] = []
  passages.value.forEach(({ node, text }, index) => {
    if (!text || (!keyword && !node.matches('h2,h3'))) return
    const match = text.toLowerCase().indexOf(keyword)
    if (match < 0) return
    const start = Math.max(0, match - 12)
    const label = (start ? '…' : '') + text.slice(start, start + 70)
    entries.push({
      kind: 'command',
      key: `passage:${index}`,
      command: {
        id: `passage-${index}`, group: 'passages', label, keywords: [], icon: FileText,
        run() {
          requestAnimationFrame(() => {
            if (!node.isConnected) return
            node.tabIndex = -1
            node.focus({ preventScroll: true })
            const behavior = articleScrollBehavior(window.matchMedia('(prefers-reduced-motion: reduce)').matches)
            node.scrollIntoView({ block: 'center', behavior })
          })
        },
      },
    })
  })
  return entries
}

const commandGroups = computed(() => {
  const groups: Array<{ id: CommandGroupId; label: string }> = [
    { id: 'navigate', label: '页面' },
    { id: 'appearance', label: '主题' },
    { id: 'external', label: '链接' },
  ]
  const commands: PaletteCommand[] = [
    routeCommand('home', '首页', ['home', '主页', '卡片'], Home, '/'),
    routeCommand('notes', '小记', ['notes', '随笔', '灵感', '感悟', '收获'], Feather, '/notes'),
    routeCommand('books', '书架', ['books', '藏书', '书籍'], LibraryBig, '/books'),
    routeCommand('about', '关于', ['about', '作者'], UserRound, '/about'),
    {
      id: 'theme-light',
      group: 'appearance',
      label: '浅色主题',
      keywords: ['light', '浅色', '白天', '主题'],
      icon: Sun,
      current: props.themeMode === 'light',
      run: () => emit('setTheme', 'light'),
    },
    {
      id: 'theme-dark',
      group: 'appearance',
      label: '暗色主题',
      keywords: ['dark', '暗色', '夜间', '主题'],
      icon: Moon,
      current: props.themeMode === 'dark',
      run: () => emit('setTheme', 'dark'),
    },
  ]

  if (props.githubUrl) {
    commands.push(externalCommand(
      'github',
      'GitHub',
      ['github', '代码', '仓库'],
      Code2,
      props.githubUrl,
    ))
  }
  if (props.rssUrl) {
    commands.push(externalCommand(
      'rss',
      'RSS',
      ['rss', '订阅', 'feed'],
      Rss,
      props.rssUrl,
    ))
  }

  const keyword = normalized(trimmedQuery.value)
  const visible = groups
    .map<VisibleCommandGroup>((group) => ({
      ...group,
      entries: commands
        .filter((command) => command.group === group.id && commandMatches(command, keyword))
        .map((command) => ({ kind: 'command', key: `command:${command.id}`, command })),
    }))
    .filter((group) => group.entries.length > 0)
  const entries = passageEntries()
  if (entries.length) visible.unshift({ id: 'passages', label: '当前文章', entries })
  return visible
})

const articleEntries = computed<PostEntry[]>(() => postResults.value.map((post) => ({
  kind: 'post',
  key: `post:${post.id}`,
  post,
})))

const selectableEntries = computed<PaletteEntry[]>(() => [
  ...commandGroups.value.flatMap((group) => group.entries),
  ...articleEntries.value,
])

const activeEntryId = computed(() => {
  const entry = selectableEntries.value[activeIndex.value]
  return entry ? entryId(entry) : undefined
})

const resultStatus = computed(() => {
  if (!trimmedQuery.value) {
    return `可用 ${selectableEntries.value.length} 个命令`
  }
  if (searchLoading.value) {
    return '正在检索文章'
  }
  if (searchError.value) {
    return searchError.value
  }
  const commandCount = commandGroups.value.reduce((total, group) => total + group.entries.length, 0)
  return `找到 ${commandCount} 个命令和 ${articleEntries.value.length} 篇文章`
})

function routeCommand(
  id: string,
  label: string,
  keywords: string[],
  icon: Component,
  to: string,
): PaletteCommand {
  return {
    id,
    group: 'navigate',
    label,
    keywords,
    icon,
    current: route.fullPath === to,
    run: async () => {
      await router.push(to)
    },
  }
}

function externalCommand(
  id: string,
  label: string,
  keywords: string[],
  icon: Component,
  href: string,
): PaletteCommand {
  return {
    id,
    group: 'external',
    label,
    keywords,
    icon,
    run: () => {
      const opened = window.open(href, '_blank', 'noopener,noreferrer')
      if (opened) {
        opened.opener = null
      }
    },
  }
}

function normalized(value: string) {
  return value.toLocaleLowerCase('zh-CN')
}

function commandMatches(command: PaletteCommand, keyword: string) {
  if (!keyword) {
    return true
  }
  return normalized([
    command.label,
    ...command.keywords,
  ].join(' ')).includes(keyword)
}

function entryId(entry: PaletteEntry) {
  return `public-command-entry-${entry.key.replace(':', '-')}`
}

function entryIndex(entry: PaletteEntry) {
  return selectableEntries.value.findIndex((candidate) => candidate.key === entry.key)
}

function setActiveEntry(entry: PaletteEntry) {
  const index = entryIndex(entry)
  if (index >= 0) {
    activeIndex.value = index
  }
}

function moveActiveEntry(direction: number) {
  const count = selectableEntries.value.length
  if (count === 0) {
    return
  }
  activeIndex.value = (activeIndex.value + direction + count) % count
  void nextTick(() => {
    panelRef.value
      ?.querySelector<HTMLElement>(`[data-palette-index="${activeIndex.value}"]`)
      ?.scrollIntoView({ block: 'nearest' })
  })
}

async function executeEntry(entry: PaletteEntry) {
  if (entry.kind === 'post') {
    await router.push({ name: 'post-detail', params: { slug: entry.post.slug } })
  } else {
    await entry.command.run()
  }
  emit('close')
}

function executeActiveEntry() {
  const entry = selectableEntries.value[activeIndex.value]
  if (entry) {
    void executeEntry(entry)
  }
}

function handlePanelKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') {
    event.preventDefault()
    emit('close')
    return
  }
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    moveActiveEntry(1)
    return
  }
  if (event.key === 'ArrowUp') {
    event.preventDefault()
    moveActiveEntry(-1)
    return
  }
  if (event.key === 'Enter' && event.target === inputRef.value) {
    event.preventDefault()
    executeActiveEntry()
    return
  }
  if (event.key === 'Tab') {
    trapFocus(event)
  }
}

function trapFocus(event: KeyboardEvent) {
  const focusable = Array.from(panelRef.value?.querySelectorAll<HTMLElement>(
    'button:not([disabled]), input:not([disabled]), a[href]',
  ) ?? []).filter((element) => element.offsetParent !== null)
  const first = focusable[0]
  const last = focusable.at(-1)
  if (!first || !last) {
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

function postMeta(post: PostSummaryResponse) {
  return [
    journalDate(postDate(post), true),
    post.category?.name,
  ].filter(Boolean).join(' · ')
}

function clearPendingSearch() {
  if (searchTimer !== undefined) {
    window.clearTimeout(searchTimer)
    searchTimer = undefined
  }
  searchRequestId += 1
}

function resetPalette() {
  clearPendingSearch()
  query.value = ''
  postResults.value = []
  searchLoading.value = false
  searchError.value = ''
  activeIndex.value = 0
}

watch(query, (value) => {
  clearPendingSearch()
  searchError.value = ''
  const keyword = value.trim()
  if (!props.open || !keyword) {
    postResults.value = []
    searchLoading.value = false
    return
  }

  searchLoading.value = true
  const requestId = ++searchRequestId
  searchTimer = window.setTimeout(async () => {
    try {
      const results = await api.publicSearch(keyword)
      if (requestId === searchRequestId) {
        postResults.value = results
      }
    } catch (error) {
      if (requestId === searchRequestId) {
        postResults.value = []
        searchError.value = error instanceof Error ? error.message : '搜索失败，请稍后重试'
      }
    } finally {
      if (requestId === searchRequestId) {
        searchLoading.value = false
      }
    }
  }, 220)
})

watch(
  () => selectableEntries.value.map((entry) => entry.key),
  (entries) => {
    activeIndex.value = entries.length === 0 ? -1 : 0
  },
)

watch(
  () => props.open,
  async (open) => {
    if (open) {
      restoreFocusTarget = document.activeElement instanceof HTMLElement
        ? document.activeElement
        : null
      resetPalette()
      await nextTick()
      inputRef.value?.focus()
      return
    }

    resetPalette()
    const target = restoreFocusTarget
    restoreFocusTarget = null
    await nextTick()
    target?.focus()
  },
)

onBeforeUnmount(clearPendingSearch)
</script>

<template>
  <div
    v-if="open"
    class="public-command-backdrop"
    data-engineering-blank="ignore"
    @click.self="emit('close')"
  >
    <section
      id="public-command-palette"
      ref="panelRef"
      class="public-command-panel"
      role="dialog"
      aria-modal="true"
      aria-labelledby="public-command-title"
      @keydown="handlePanelKeydown"
    >
      <h2 id="public-command-title" class="visually-hidden">搜索与快捷操作</h2>
      <button
        class="public-command-close"
        type="button"
        aria-label="关闭搜索面板"
        title="关闭"
        @click="emit('close')"
      >
        <X :size="17" />
      </button>

      <label class="public-command-input">
        <Search :size="19" aria-hidden="true" />
        <input
          id="public-command-input"
          ref="inputRef"
          v-model="query"
          type="text"
          role="searchbox"
          inputmode="search"
          name="command-query"
          autocomplete="off"
          spellcheck="false"
          :placeholder="route.name === 'post-detail' ? '搜索本文、其他文章或页面…' : '搜索文章或页面…'"
          aria-label="搜索文章或命令"
          aria-controls="public-command-results"
          :aria-activedescendant="activeEntryId"
        />
      </label>

      <div
        id="public-command-results"
        class="public-command-results"
        :aria-busy="searchLoading"
      >
        <section
          v-for="group in commandGroups"
          :key="group.id"
          class="public-command-group"
          :aria-labelledby="`public-command-group-${group.id}`"
        >
          <header :id="`public-command-group-${group.id}`">
            <strong>{{ group.label }}</strong>
          </header>
          <button
            v-for="entry in group.entries"
            :id="entryId(entry)"
            :key="entry.key"
            type="button"
            class="public-command-entry"
            :class="{
              'is-selected': activeIndex === entryIndex(entry),
              'is-current': entry.command.current,
            }"
            :data-palette-index="entryIndex(entry)"
            @mouseenter="setActiveEntry(entry)"
            @click="executeEntry(entry)"
          >
            <span class="public-command-entry-icon"><component :is="entry.command.icon" :size="17" /></span>
            <span class="public-command-entry-copy">
              <strong>{{ entry.command.label }}</strong>
            </span>
            <span v-if="entry.command.current" class="public-command-current" aria-label="当前选项">
              <Check :size="14" aria-hidden="true" />
            </span>
          </button>
        </section>

        <section v-if="trimmedQuery" class="public-command-group public-command-articles" aria-labelledby="public-command-article-label">
          <header id="public-command-article-label">
            <strong>文章</strong>
            <small v-if="searchLoading">搜索中…</small>
            <small v-else>{{ articleEntries.length }} 篇</small>
          </header>

          <p v-if="searchError" class="public-command-state is-error">{{ searchError }}</p>
          <button
            v-for="entry in articleEntries"
            v-else
            :id="entryId(entry)"
            :key="entry.key"
            type="button"
            class="public-command-entry public-command-article"
            :class="{ 'is-selected': activeIndex === entryIndex(entry) }"
            :data-palette-index="entryIndex(entry)"
            @mouseenter="setActiveEntry(entry)"
            @click="executeEntry(entry)"
          >
            <span class="public-command-entry-icon"><FileText :size="17" /></span>
            <span class="public-command-entry-copy">
              <strong>{{ entry.post.title }}</strong>
              <small>{{ postMeta(entry.post) }}</small>
            </span>
          </button>

          <p
            v-if="!searchLoading && !searchError && articleEntries.length === 0"
            class="public-command-state"
          >
            文章索引中没有匹配项
          </p>
        </section>
      </div>

      <p class="visually-hidden" role="status" aria-live="polite" aria-atomic="true">
        {{ resultStatus }}
      </p>
    </section>
  </div>
</template>
