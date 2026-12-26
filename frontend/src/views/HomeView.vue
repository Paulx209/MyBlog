<script setup lang="ts">
import {computed, onMounted, ref} from 'vue'
import {useRoute} from 'vue-router'
import {api, type PostSummaryResponse} from '@/services/api'
import {journalDate, journalIndex, newestFirst} from '@/services/journal'
import JournalSwitch from '@/components/JournalSwitch.vue'
import JournalSummary from '@/components/JournalSummary.vue'
import cache from '@/assets/journal/cache.svg'
import cdc from '@/assets/journal/cdc.svg'

const route = useRoute()
const posts = ref<PostSummaryResponse[]>([])
const loading = ref(true)
const failed = ref(false)
const pictureFailed = ref(false)
const archive = computed(() => route.name === 'archive')
const timeline = computed(() => archive.value ? route.query.view !== 'list' : route.query.view === 'timeline')
const journal = computed(() => !archive.value && !timeline.value)
// Keep saved category and sort links working without the old toolbar.
const index = computed(() => journalIndex(posts.value,route.query.category,route.query.sort === 'asc',journal.value))
const lead = computed(() => index.value.lead)
const artwork = computed(() => {
  switch (lead.value?.slug) {
    case 'mysql-redis-consistency': return cache
    case 'scheduled-tasks-cdc-push-pull': return cdc
    default: return ''
  }
})
const counts = new Intl.NumberFormat('zh-CN')
const postLink = (post:PostSummaryResponse) => ({name:'post-detail',params:{slug:post.slug}})
const words = typeof Intl.Segmenter === 'function' ? new Intl.Segmenter('zh-CN',{granularity:'word'}) : null
function segments(title:string) {
  return words ? Array.from(words.segment(title), s => s.segment) : [title]
}
async function load() {
  failed.value=false
  loading.value=true
  try { posts.value=newestFirst(await api.publicPosts()) }
  catch { failed.value=true }
  finally { loading.value=false }
}
onMounted(load)
</script>

<template>
  <p v-if="loading" role="status">读取文章中…</p>
  <p v-else-if="failed" role="alert">文章暂不可用。<button @click="load">重新加载</button></p>
  <template v-else>
    <template v-if="lead">
      <div class="journal-title">
        <strong>最新发布</strong>
        <span class="lead-meta">
          <span class="lead-category">{{ lead.category?.name || '未分类' }}</span>
          <span v-if="lead.wordCount != null" class="word-count">{{ counts.format(lead.wordCount) }} 字</span>
          <time :datetime="lead.publishedAt || undefined">{{ journalDate(lead.publishedAt) }}</time>
        </span>
        <JournalSwitch :timeline="false"/>
      </div>
      <RouterLink class="hero" :to="postLink(lead)">
        <div class="lead-copy">
          <h1>{{ lead.title }}</h1>
          <JournalSummary :post="lead"/>
        </div>
        <img v-if="artwork && !pictureFailed" class="print" :src="artwork" width="120" height="120" alt="" @error="pictureFailed=true"/>
      </RouterLink>
    </template>
    <section id="archive">
      <h2 v-if="lead" class="section-line">近期文章</h2>
      <header v-else class="archive-heading">
        <h1>{{ index.filter.slug ? index.filter.name : archive ? '归档' : '所有文章' }}</h1>
        <span class="total">共 {{index.rows.length}} 篇</span>
        <JournalSwitch :timeline="timeline"/>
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
              <h3><span v-for="(part,i) in segments(post.title)" :key="i" :class="{word:/^[\p{Script=Han}]{2,4}$/u.test(part)}">{{part}}</span></h3>
              <JournalSummary :post="post"/>
              <span class="meta"><time :datetime="post.publishedAt || undefined">{{journalDate(post.publishedAt)}}</time><span v-if="post.wordCount != null" class="word-count">{{ counts.format(post.wordCount) }} 字</span></span>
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
    </section>
  </template>
</template>
