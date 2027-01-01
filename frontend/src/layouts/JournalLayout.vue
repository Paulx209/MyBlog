<script setup lang="ts">
import { computed, ref, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PublicBootCover from '@/components/PublicBootCover.vue'
import PublicCommandPalette from '@/components/PublicCommandPalette.vue'
import JournalSnow from '@/components/JournalSnow.vue'
import ActivityIcon from '@/components/ActivityIcon.vue'
import ActivityTrail from '@/components/ActivityTrail.vue'
import JournalIcons from '@/components/JournalIcons.vue'
import { usePublicTheme } from '@/composables/usePublicTheme'
import { api, type PresenceStatusResponse, type SiteProfileResponse } from '@/services/api'
import { activityName } from '@/services/authorCard'
import { setPageMeta } from '@/services/seo'
import { HOME_MOTTO } from '@/config/site'
import avatar from '@/assets/journal/avatar.jpg'
import '@/styles/journal.css'

const route=useRoute()
const router=useRouter()
const {themeMode,publicThemeStyle,toggleThemeMode,setThemeMode}=usePublicTheme()
const profile=ref<SiteProfileResponse>()
const presence=ref<PresenceStatusResponse | null>(null)
const unavailable=ref(false)
const palette=ref(false)
const article=computed(() => route.name === 'post-detail')
const singleColumn = computed(() => article.value || route.name === 'notes' || route.name === 'write-note')
const dark=computed(() => themeMode.value === 'dark')
const title=computed(() => dark.value ? '切换到浅色' : '切换到深色')
const currentApp=computed(() => presence.value?.online ? presence.value.activities.find(a => !a.music) : undefined)
const appName=computed(() => currentApp.value ? activityName(currentApp.value) : '')
const presenceLabel=computed(() => {
  if (unavailable.value) return '状态暂不可用'
  if (!presence.value) return '正在连接…'
  if (!presence.value.online) return '暂时离线'
  return appName.value ? '作者在线，正在使用 ' + appName.value : '在线'
})
const back=computed(() => {
  const path=article.value && router.options.history.state.back
  if (typeof path === 'string' && /^\/(?:archive|notes|about|books|series(?:\/[^?#]+)?|explore)?(?:[?#]|$)/.test(path)) {
    const names:Record<string,string> = {archive:'归档',notes:'小记',about:'关于',books:'书架',series:'专栏',explore:'探索'}
    return {path, name:names[path.slice(1).split(/[/?#]/)[0]] || '首页'}
  }
  return {path:'/',name:'首页'}
})
const formatter=new Intl.DateTimeFormat('zh-CN',{timeZone:'Asia/Shanghai',hour:'2-digit',minute:'2-digit',hourCycle:'h23'})
const clock=ref(formatter.format(new Date()))
const siteYear=new Date().getFullYear()
const introKey='taoge-blog-home-boot-seen'
function remember() { try { sessionStorage.setItem(introKey,'1') } catch {} }
function showIntro() {
  if (route.name!=='home') return false
  if (route.query.intro==='1') return true
  if (route.hash || Object.keys(route.query).length || document.referrer.startsWith(location.origin+'/')) {
    remember()
    return false
  }
  try {return sessionStorage.getItem(introKey)!=='1'} catch {return true}
}
const intro=ref(showIntro())
const main=ref<HTMLElement>()
const layout=ref<HTMLElement>()
function enter() {
  remember()
  layout.value?.scrollIntoView({behavior:'instant'})
  main.value?.focus({preventScroll:true})
}
function scroll() {
  if (intro.value && scrollY>20) {
    remember()
    window.removeEventListener('scroll',scroll)
  }
}
function search() {
  if (document.querySelector('dialog[open], .markdown-lightbox')) return
  palette.value=true
}
function onKey(event:KeyboardEvent) {
  if (event.defaultPrevented || event.isComposing) return
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase()==='k') {
    event.preventDefault()
    search()
  } else if (intro.value && !palette.value && (event.key==='Enter' || event.key==='PageDown')
    && event.target instanceof Element && !event.target.closest('input,a,button,textarea,select,[contenteditable]')
    && (layout.value?.getBoundingClientRect().top || 0)>0) {
    event.preventDefault()
    enter()
  }
}
let pending=false
async function readPresence() {
  if (pending || document.hidden || singleColumn.value) return
  pending=true
  try { presence.value=await api.publicPresence(); unavailable.value=false }
  catch {presence.value=null; unavailable.value=true}
  finally {pending=false}
}
function tick() { if (!document.hidden) clock.value=formatter.format(new Date()) }
function resume() { tick(); void readPresence() }
const stop=new AbortController()
onMounted(() => {
  if (route.name==='home' && route.query.intro) {
    void router.replace({query:{...route.query,intro:undefined}})
  }
  const options={signal:stop.signal}
  window.addEventListener('keydown',onKey,options)
  if (intro.value) window.addEventListener('scroll',scroll,{...options,passive:true})
  document.addEventListener('visibilitychange',resume,options)
  const timer=window.setInterval(tick,10000)
  const refresh=window.setInterval(readPresence,60000)
  stop.signal.onabort=() => {clearInterval(timer);clearInterval(refresh)}
  void api.publicSiteProfile().then(data=>profile.value=data).catch(()=>{})
  void readPresence()
})
onBeforeUnmount(()=>stop.abort())
watch(() => route.path, (path,before) => {
  if (before) {
    intro.value=false
    palette.value=false
    remember()
    if (!singleColumn.value) resume()
  }
  if (!article.value) {
    const label:Record<string,string> = {'/archive':'归档','/notes':'小记','/notes/write':'写小记','/about':'关于','/books':'书架'}
    setPageMeta({title:label[path] ? label[path]+' · etge' : 'etge',description:'etge 的个人博客，记录编程、阅读和思考。'})
  }
},{immediate:true})
</script>

<template>
  <a class="public-skip-link" href="#main">跳到正文</a>
  <PublicBootCover v-if="intro" :site-name="HOME_MOTTO+'.'" :theme="themeMode"
    :presence="presence" :presence-unavailable="unavailable" :texture="profile?.bootCoverImageUrl"
    :accent="String(publicThemeStyle['--public-accent'])" :data-theme="themeMode"
    :style="publicThemeStyle" @enter="enter" @refresh="readPresence" />
  <div class="journal-root" :data-mode="themeMode">
    <JournalIcons/>
    <div :class="{read:singleColumn, 'notes-reader': route.name === 'notes'}">
      <div ref="layout" class="layout">
        <aside v-if="!singleColumn" class="rail">
          <div class="identity">
            <RouterLink to="/" class="byline" :class="{online:presence?.online, offline:presence?.online === false}"
              aria-label="etge 首页" :title="presenceLabel">
              <img :src="avatar" alt="" width="56" height="56">
            </RouterLink>
            <div class="context">
              <span>北京时间 <time id="clock">{{ clock }}</time></span>
              <span id="presence" role="status" :aria-label="presenceLabel" :title="presenceLabel">
                <ActivityIcon v-if="currentApp && appName" :activity="currentApp"/>
                <span class="presence-app">{{ appName || presenceLabel }}</span>
              </span>
            </div>
          </div>
          <ActivityTrail :theme="themeMode"/>
          <div class="nav-block">
            <nav class="journal-nav" aria-label="主导航">
              <RouterLink to="/" id="home-link" :aria-current="route.name==='archive'?'location':undefined">文章</RouterLink>
              <RouterLink to="/notes">小记</RouterLink>
              <RouterLink to="/books">书架</RouterLink>
              <RouterLink to="/about">关于</RouterLink>
            </nav>
            <div class="tools">
              <button class="search-btn" title="搜索文章 (Ctrl K)" aria-label="搜索文章" aria-keyshortcuts="Control+k Meta+k" @click="search">
                <svg aria-hidden="true"><use href="#find"/></svg><span>搜索</span><kbd>Ctrl K</kbd>
              </button>
              <JournalSnow v-if="route.name === 'home' && route.query.view !== 'timeline'" />
              <button class="mode" :title="title" :aria-label="title" @click="toggleThemeMode">
                <svg><use :href="dark?'#sun':'#moon'"/></svg>
              </button>
            </div>
          </div>
        </aside>
        <main ref="main" id="main" tabindex="-1">
          <div v-if="article" class="readnav">
            <RouterLink :to="back.path"><svg><use href="#back"/></svg>返回{{back.name}}</RouterLink>
            <button class="mode" :title="title" :aria-label="title" @click="toggleThemeMode"><svg><use :href="dark?'#sun':'#moon'"/></svg></button>
            <button class="search-btn" aria-label="搜索文章" @click="search"><svg><use href="#find"/></svg></button>
          </div>
          <div class="journal-page" :class="{'public-shell':route.name==='books'||route.name==='about','journal-article':article}" :data-theme="themeMode">
            <RouterView/>
          </div>
        </main>
        <footer v-if="!singleColumn">
          <div><a href="/rss.xml">RSS</a><b>/</b><a :href="profile?.githubUrl || 'https://github.com/Paulx209'">GitHub</a><template v-if="profile?.email"><b>/</b><a :href="'mailto:'+profile.email">Email</a></template></div>
          <small>© {{siteYear}} etge</small>
        </footer>
      </div>
    </div>
    <PublicCommandPalette :open="palette" :theme-mode="themeMode" :github-url="profile?.githubUrl" rss-url="/rss.xml"
      @close="palette=false" @set-theme="setThemeMode" />
  </div>
</template>
