<script setup lang="ts">
import '@fontsource/caveat/latin-600.css'
import { ArrowUpRight, BookOpen, Hand, Mail, MapPin, Rss, Send, UsersRound } from '@lucide/vue'
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import KeepsakeAlbum from '@/components/KeepsakeAlbum.vue'
import { journalDate } from '@/services/journal'
import { visit } from '@/services/keepsakes'
import CardActivity from '@/components/CardActivity.vue'
import CardDesk from '@/components/CardDesk.vue'
import CardJournal from '@/components/CardJournal.vue'
import CardClock from '@/components/CardClock.vue'
import CardLandscape from '@/components/CardLandscape.vue'
import GitHubMark from '@/components/GitHubMark.vue'
import { api, ApiError, type PostSummaryResponse, type PresenceStatusResponse, type SiteProfileResponse } from '@/services/api'
import { blogDays, cardSky } from '@/services/authorCard'

const profile = ref<SiteProfileResponse | null>(null)
const presence = ref<PresenceStatusResponse | null>(null)
const posts = ref<PostSummaryResponse[]>([])
const profileError = ref('')
const presenceError = ref('')
const postError = ref(false)
const loaded = ref(false)
const brokenImage = ref(false)
const displayName = computed(() => profile.value?.displayName?.trim() || '博客作者')
const avatar = computed(() => {
  const url=profile.value?.avatarUrl?.trim()
  return !url || brokenImage.value || url.startsWith('https://avatars.githubusercontent.com/u/163737429?') ? '/avatar.jpg' : url
})
const slogan = computed(() => profile.value?.slogan?.trim())
const bio = computed(() => profile.value?.bio?.trim())
const signature = computed(() => (slogan.value || bio.value)?.replace(/([a-z])，\s*(?=[a-z])/gi, '$1, '))
const sky = ref(cardSky(new Date()))
const days = ref(0)
const back = ref(false)
const deskOpen = ref(false)
const body = ref<HTMLElement>()

async function closeDesk() {
  deskOpen.value = false
  await nextTick()
  body.value?.querySelector<HTMLButtonElement>('.desk-trigger')?.focus({ preventScroll: true })
}
const frontButton = ref<HTMLButtonElement>()
const backButton = ref<HTMLButtonElement>()
const keepsakes = ref<InstanceType<typeof KeepsakeAlbum>>()
const greeting = ref('')
const waveState = ref<'idle' | 'sending' | 'sent' | 'limited' | 'failed'>('idle')
const waveLabels = { idle: '打个招呼', sending: '发送中…', sent: '已挥手', limited: '刚打过招呼', failed: '重试挥手' }
let waveTimer: number

async function wave() {
  if (!['idle', 'failed'].includes(waveState.value)) return
  waveState.value = 'sending'
  try {
    await api.wave(visitorId())
    if (disposed) return
    waveState.value = 'sent'
    const gift = visit('wave', new Date(), presence.value)
    void keepsakes.value?.open(gift)
  } catch (error) {
    if (disposed) return
    waveState.value = error instanceof ApiError && error.status === 429 ? 'limited' : 'failed'
    showGreeting(waveState.value === 'limited' ? '刚打过招呼，过会儿再来吧。' : '没发出去，稍后再试试。')
  }
  waveTimer = window.setTimeout(() => { waveState.value = 'idle' }, 5000)
}
let taps = 0
let greetingTimer: number
let viewerTimer: number
let disposed = false

function sayHello() {
  const hour = (new Date().getUTCHours() + 8) % 24
  const first = hour < 6 ? '这么晚，你也没睡呀？'
    : hour < 12 ? '早上好，今天写点什么？'
      : hour < 18 ? '下午好，来杯咖啡吗？' : '晚上好，今天过得怎么样？'
  const lines = [first, '你好呀，欢迎来串门！', '再戳一下试试？', '别戳啦，在写 Bug 呢！']
  showGreeting(lines[taps++ % lines.length])
}

function showGreeting(text: string) {
  greeting.value = text
  clearTimeout(greetingTimer)
  greetingTimer = window.setTimeout(() => { greeting.value = '' }, 3500)
}

async function flip() {
  deskOpen.value = false
  greeting.value = ''
  back.value = !back.value
  await nextTick()
  const target = back.value ? backButton : frontButton
  target.value?.focus({ preventScroll: true })
}

function tilt(event: PointerEvent) {
  if (back.value || event.pointerType !== 'mouse' || matchMedia('(prefers-reduced-motion: reduce)').matches) return
  const stage = event.currentTarget as HTMLElement
  const bounds = stage.getBoundingClientRect()
  const x = (event.clientX - bounds.left) / bounds.width
  const y = (event.clientY - bounds.top) / bounds.height
  stage.style.setProperty('--tilt', 'rotateX(' + (0.5 - y) * 4 + 'deg) rotateY(' + (x - 0.5) * 5 + 'deg)')
  stage.style.setProperty('--shine', (x * 100) + '% ' + (y * 100) + '%')
}

function resetTilt(event: PointerEvent) {
  const stage = event.currentTarget as HTMLElement
  stage.style.removeProperty('--tilt')
  stage.style.removeProperty('--shine')
}

let pageVisitor = ''
function visitorId() {
  if (pageVisitor) return pageVisitor
  const key = 'my-blog-presence-visitor-id'
  const fallback = crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random().toString(16).slice(2)}`
  try {
    const existing = localStorage.getItem(key)
    pageVisitor = existing || fallback
    if (!existing) localStorage.setItem(key, pageVisitor)
  } catch {
    pageVisitor = fallback
  }
  return pageVisitor
}

async function readPresence() {
  try {
    return await api.presenceViewerHeartbeat(visitorId())
  } catch {
    return api.publicPresence()
  }
}

async function refresh() {
  try {
    presence.value = await readPresence()
    presenceError.value = ''
  } catch {
    presence.value = null
    presenceError.value = '状态暂时不可用'
  }
  days.value = blogDays(profile.value?.blogSince, new Date())
  if (!disposed) viewerTimer = window.setTimeout(refresh, 60000)
}

onMounted(() => {
  void refresh()
  api.publicSiteProfile().then(data => {
    profile.value = data
    days.value = blogDays(data.blogSince, new Date())
  }).catch(() => { profileError.value = '个人资料暂时未能加载' })
  api.publicPosts().then(data => { posts.value = data })
    .catch(() => { postError.value = true })
    .finally(() => { loaded.value = true })
})

onUnmounted(() => {
  disposed = true
  clearTimeout(viewerTimer)
  clearTimeout(waveTimer)
  clearTimeout(greetingTimer)
})
</script>

<template>
  <div class="author-stage" @pointermove="tilt" @pointerleave="resetTilt" @keydown.esc="deskOpen ? closeDesk() : back && flip()">
    <div class="author-tilt" :class="{ 'showing-back': back }">
      <div class="author-card" :class="{ 'is-flipped': back }">
        <section class="card-face card-front" :inert="back" aria-labelledby="card-name">
          <div class="card-art">
            <span class="card-imprint"><Send :size="16" aria-hidden="true" /> etge</span>
            <CardLandscape :sky="sky" />
            <button type="button" class="card-avatar" aria-label="戳一戳头像打招呼" @click="sayHello">
              <img v-if="avatar" :src="avatar" alt="" width="175" height="175" @error="brokenImage = true" />
              <span v-else>{{ displayName.slice(0, 1).toUpperCase() }}</span>
              <Hand class="card-hand" :size="30" aria-hidden="true" />
            </button>
            <span class="card-bubble" role="status">{{ greeting }}</span>
          </div>
          <div class="card-paper">
            <CardClock
              v-if="profile"
              :beijing="/^北京市?$/.test(profile.location?.trim() || '')"
              @sky-change="sky = $event"
            />
            <div ref="body" class="card-body" :class="{ 'desk-open': deskOpen }">
              <div class="card-signature">
                <h1 id="card-name">{{ displayName }}</h1>
                <span v-if="signature">{{ signature }}</span>
              </div>
              <p v-if="slogan && bio && bio !== slogan">{{ bio }}</p>
              <p v-if="profileError">{{ profileError }}</p>
              <div class="card-contact">
                <span v-if="profile?.location"><MapPin :size="16" aria-hidden="true" />{{ profile.location }}</span>
                <a v-if="profile?.email" :href="'mailto:' + profile.email"><Mail :size="16" aria-hidden="true" />{{ profile.email }}</a>
              </div>
              <CardActivity :status="presence" :error="presenceError" @open="deskOpen = true" />
              <nav class="card-social" aria-label="作者的公开链接">
                <a v-if="profile?.githubUrl" :href="profile.githubUrl" target="_blank" rel="noreferrer"><GitHubMark :size="17" />GitHub</a>
                <a v-if="profile?.twitterUrl" :href="profile.twitterUrl" target="_blank" rel="noreferrer"><Send :size="16" />Twitter</a>
                <a v-if="profile?.rssUrl" :href="profile.rssUrl" target="_blank" rel="noreferrer"><Rss :size="16" />RSS</a>
              </nav>
              <CardDesk v-if="deskOpen" @close="closeDesk" />
            </div>
            <footer>
              <span><UsersRound :size="16" aria-hidden="true" />{{ presence ? presence.viewerCount + ' 人正在看' : '—' }}</span>
              <button type="button" class="card-wave-button" :disabled="!['idle', 'failed'].includes(waveState)"
                :class="{ sent: waveState === 'sent' }" @click="wave">
                <Hand :size="16" aria-hidden="true" />
                <span aria-live="polite">{{ waveLabels[waveState] }}</span>
                <span v-if="waveState === 'sent'" class="wave-float" aria-hidden="true">👋</span>
              </button>
              <button ref="frontButton" class="card-corner" type="button" aria-label="翻到背面" @click="flip"></button>
            </footer>
          </div>
        </section>
        <section class="card-face card-back" :inert="!back" aria-label="名片背面">
          <div class="card-letter">
            <div class="card-address">
              <button type="button" class="card-stamp" aria-haspopup="dialog" aria-label="打开明信片与贴纸墙"
                title="我的纪念册" @click="keepsakes?.open()">
                <img v-if="avatar" :src="avatar" alt="" />
                <Send v-else :size="30" />
                <svg viewBox="0 0 126 62" fill="none" stroke="currentColor" aria-hidden="true">
                  <circle cx="94" cy="31" r="29"/><circle cx="94" cy="31" r="24"/>
                  <path v-for="n in 4" :key="n" :transform="'translate(0 ' + n*7 + ')'" d="M1 14q10-6 20 0t20 0t20 0"/>
                  <path d="m94 17 3 11 11 3-11 3-3 11-3-11-11-3 11-3Z"/>
                </svg>
              </button>
              <strong>{{ displayName }}</strong>
              <p v-if="days">写博客的第 <span class="card-days">{{ days }} 天</span></p>
              <p>编程思想</p>
            </div>
            <div class="card-writing">
              <h2>最近在写</h2>
              <p v-if="postError">文章暂时无法加载</p>
              <p v-else-if="!posts.length">{{ loaded ? '还没有公开文章' : '正在加载文章…' }}</p>
              <RouterLink v-for="post in posts.slice(0, 3)" :key="post.id" :to="{ name: 'post-detail', params: { slug: post.slug } }">
                <time>{{ journalDate(post.publishedAt) }}</time>
                <span>{{ post.title }}</span><ArrowUpRight :size="17" aria-hidden="true" />
              </RouterLink>
            </div>
          </div>
          <CardJournal :active="back" />
          <footer>
            <RouterLink to="/archive"><BookOpen :size="16" aria-hidden="true" />全部文章</RouterLink>
            <button type="button" class="album-link" aria-haspopup="dialog" @click="keepsakes?.open()">我的纪念册</button>
            <button ref="backButton" class="card-corner" type="button" aria-label="翻回正面" @click="flip"></button>
          </footer>
        </section>
      </div>
    </div>
  </div>
  <KeepsakeAlbum ref="keepsakes" />
</template>

<style scoped>
.card-body { position: relative; }
.card-body.desk-open > :not(.card-desk) { visibility: hidden; }
</style>
