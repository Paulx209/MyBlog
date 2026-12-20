<script setup lang="ts">
import {computed, onBeforeUnmount, onMounted, ref, watch, nextTick} from 'vue'
import {useRoute, useRouter} from 'vue-router'
import {api, type PostSummaryResponse} from '@/services/api'
import {journalDate, journalIndex, newestFirst} from '@/services/journal'
import JournalSwitch from '@/components/JournalSwitch.vue'
import ReadingMinutes from '@/components/ReadingMinutes.vue'
import cache from '@/assets/journal/cache.svg'
import cdc from '@/assets/journal/cdc.svg'

const route = useRoute()
const router = useRouter()
const posts = ref<PostSummaryResponse[]>([])
const loading = ref(true)
const failed = ref(false)
const menu = ref(false)
const filters = ref<HTMLElement>()
const categoryButton = ref<HTMLButtonElement>()
const pictureFailed = ref(false)
const archive = computed(() => route.name === 'archive')
const timeline = computed(() => archive.value ? route.query.view !== 'list' : route.query.view === 'timeline')
const journal = computed(() => !archive.value && !timeline.value)
const ascending = computed(() => route.query.sort === 'asc')
const index = computed(() => journalIndex(posts.value,route.query.category,ascending.value,journal.value))
const lead = computed(() => index.value.lead)
const artwork = computed(() => {
  switch (lead.value?.slug) {
    case 'mysql-redis-consistency': return cache
    case 'scheduled-tasks-cdc-push-pull': return cdc
    default: return ''
  }
})
const verticalDate = computed(() => journalDate(lead.value?.publishedAt,true).split(/(\d{1,2}(?=[月日]))/))
const postLink = (post:PostSummaryResponse) => ({name:'post-detail',params:{slug:post.slug}})
const words = typeof Intl.Segmenter === 'function' ? new Intl.Segmenter('zh-CN',{granularity:'word'}) : null
function segments(title:string) {
  return words ? Array.from(words.segment(title), s => s.segment) : [title]
}
function outside(event:Event) {
  if (event.target instanceof Node && !filters.value?.contains(event.target)) menu.value=false
}
function closeMenu() {
  menu.value=false
  nextTick(() => categoryButton.value?.focus({preventScroll:true}))
}
async function select(slug:string) {
  await router.push({query:{...route.query,category:slug || undefined}})
  closeMenu()
}
async function load() {
  failed.value=false
  loading.value=true
  try { posts.value=newestFirst(await api.publicPosts()) }
  catch { failed.value=true }
  finally { loading.value=false }
}
watch(() => route.fullPath, () => {menu.value=false})
onMounted(() => {
  document.addEventListener('click',outside)
  document.addEventListener('focusin',outside)
  void load()
})
onBeforeUnmount(() => {
  document.removeEventListener('click',outside)
  document.removeEventListener('focusin',outside)
})
</script>

<template>
  <p v-if="loading" role="status">读取文章中…</p>
  <p v-else-if="failed" role="alert">文章暂不可用。<button @click="load">重新加载</button></p>
  <template v-else>
    <template v-if="lead">
      <div class="journal-title">
        <strong>最新发布</strong><span>{{ lead.category?.name || '未分类' }}</span>
        <ReadingMinutes :post="lead" :key="lead.id"/><JournalSwitch :timeline="false"/>
      </div>
      <RouterLink class="hero" :to="postLink(lead)">
        <time :datetime="lead.publishedAt || undefined"><template v-for="(part,i) in verticalDate" :key="i"><span v-if="i%2">{{part}}</span><template v-else>{{part}}</template></template></time>
        <h1>{{ lead.title }}</h1>
        <div class="lead-body">
          <p v-if="lead.summary">{{ lead.summary }}</p>
          <img v-if="artwork && !pictureFailed" class="print" :src="artwork" width="120" height="120" alt="" @error="pictureFailed=true"/>
        </div>
      </RouterLink>
    </template>
    <section id="archive">
      <header :class="lead ? 'section-line' : 'archive-heading'">
        <h2 v-if="lead">近期文章</h2>
        <template v-else>
          <h1>{{archive ? '归档' : index.filter.slug ? '筛选结果' : '所有文章'}}</h1>
          <span class="total">共 {{index.rows.length}} 篇</span>
        </template>
        <div class="filters" ref="filters" @keydown.esc="closeMenu">
          <button id="category" ref="categoryButton" :aria-expanded="menu" aria-controls="categories" @click="menu=!menu">
            <span>{{ index.filter.name }}</span><svg aria-hidden="true"><use href="#down"/></svg>
          </button>
          <div id="categories" :hidden="!menu">
            <button v-for="c in index.categories" :key="c.slug" :aria-pressed="c.slug===index.filter.slug" @click="select(c.slug)">
              {{ c.name }}<span class="mono">{{ c.count }}</span>
            </button>
          </div>
          <button id="sort" :class="{asc:ascending}" @click="router.push({query:{...route.query,sort:ascending?undefined:'asc'}})">
            <svg aria-hidden="true"><use href="#order"/></svg>{{ ascending?'最早优先':'最新优先' }}
          </button>
        </div>
        <JournalSwitch v-if="!lead" :timeline="timeline"/>
      </header>
      <div id="entries" :class="journal ? 'journal' : timeline ? 'vine' : 'catalog'">
        <svg v-if="timeline && index.rows.length" class="stem" viewBox="0 0 44 100" preserveAspectRatio="none" aria-hidden="true">
          <path d="M23 0 C7 14 38 27 21 43 C5 58 39 73 22 100" vector-effect="non-scaling-stroke"/>
          <path d="M27 0 C11 14 42 27 25 43 C9 58 43 73 26 100" vector-effect="non-scaling-stroke"/>
        </svg>
        <section v-for="[year,items] in index.years" :key="year" :class="journal?'journal-year':'year'">
          <h2 v-if="journal">{{ year }}</h2>
          <header v-else>
            <svg v-if="timeline" aria-hidden="true"><use href="#vine"/></svg>
            <h3>{{year}}</h3><small>{{items.length}} 篇</small>
          </header>
          <RouterLink v-for="post in items" :key="post.id" :to="postLink(post)" :class="{entry:journal}">
            <template v-if="journal">
              <div class="entry-head">
                <h3><span v-for="(part,i) in segments(post.title)" :key="i" :class="{word:/^[\p{Script=Han}]{2,4}$/u.test(part)}">{{part}}</span></h3>
                <span class="meta"><time :datetime="post.publishedAt || undefined">{{journalDate(post.publishedAt)}}</time><ReadingMinutes :post="post"/></span>
              </div>
              <p v-if="post.summary">{{ post.summary }}</p>
            </template>
            <template v-else>
              <time :datetime="post.publishedAt || undefined">{{journalDate(post.publishedAt)}}</time>
              <span><span v-for="(part,i) in segments(post.title)" :key="i" :class="{word:/^[\p{Script=Han}]{2,4}$/u.test(part)}">{{part}}</span></span>
              <small>{{post.category?.name || '未分类'}}</small>
            </template>
          </RouterLink>
        </section>
        <p v-if="!index.rows.length" class="empty">暂时没有更多文章。</p>
      </div>
      <RouterLink v-if="journal && posts.length" class="more" :to="{query:{...route.query,view:'timeline'}}">按年份浏览 <svg aria-hidden="true"><use href="#go"/></svg></RouterLink>
    </section>
  </template>
</template>
