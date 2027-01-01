<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ArrowLeft, ArrowRight, ChevronRight, RefreshCw, Search, X, Users, Eye, Clock3, Footprints, Radio } from '@lucide/vue'
import { api, type Visits, type VisitorOverview } from '@/services/api'
import { area, dateInChina, duration, pageLabel, percent, shiftDate, stamp } from '@/services/visitorAnalytics'
import VisitorJourney from '@/components/VisitorJourney.vue'
import VisitorPatterns from '@/components/VisitorPatterns.vue'
import VisitorRanks from '@/components/VisitorRanks.vue'
import VisitorRegions from '@/components/VisitorRegions.vue'
import VisitorTrend from '@/components/VisitorTrend.vue'

const tabs = ['数据概览','来访记录','实时访客','文章阅读','来源与地域'] as const
type Tab = typeof tabs[number]
const tab = ref<Tab>('数据概览')
const overview = ref<VisitorOverview>()
const rows = ref<Visits>()
const live = computed(() => tab.value === '实时访客')
const listing = computed(() => tab.value === '来访记录' || live.value)
const range = ref(7)
const today = ref(dateInChina())
const from = ref(shiftDate(today.value,-6))
const to = ref(today.value)
const search = ref('')
const query = ref('')
const path = ref('')
const page = ref(1)
const selected = ref<number>()
const loading = ref(false)
const error = ref('')
const refreshed = ref('')
let controller: AbortController | undefined
let timer: number | undefined

const cards = computed(() => {
  const t = overview.value?.totals
  if (!t) return []
  return [
    { name:'独立访客', icon:Users, value:t.visitors.toLocaleString(), hint:'新访客 '+t.newcomers.toLocaleString() },
    { name:'来访次数', icon:Footprints, value:t.visits.toLocaleString(), hint:'回访访客 '+(t.visitors-t.newcomers).toLocaleString() },
    { name:'浏览量', icon:Eye, value:t.views.toLocaleString(), hint:'每次来访 '+(t.visits ? (t.views/t.visits).toFixed(1) : '0')+' 页' },
    { name:'平均停留', icon:Clock3, value:t.visits ? duration(t.seconds/t.visits) : '—', hint:'按每次来访计算' },
  ]
})
const selectedArticle = computed(() => overview.value?.articles.find(a => a.path === path.value))
const valid = computed(() => !!from.value && !!to.value && from.value <= to.value &&
  to.value <= today.value && from.value >= shiftDate(to.value,-89))

function dates(days: number) {
  range.value = days
  if (days) {
    to.value = today.value = dateInChina()
    from.value = shiftDate(to.value,1-days)
    page.value = 1
    void load()
  }
}

async function load(background = false) {
  controller?.abort()
  const request = new AbortController()
  controller = request
  if (!valid.value) {
    loading.value = false
    error.value = '请选择截至今天、跨度不超过 90 天的日期范围。'
    return
  }
  loading.value = !background
  error.value = ''
  try {
    if (listing.value) {
      const result = await api.visits(from.value, to.value, page.value, query.value, path.value, live.value, request.signal)
      if (!request.signal.aborted) rows.value = result
    } else {
      const result = await api.visitorOverview(from.value, to.value, request.signal)
      if (!request.signal.aborted) overview.value = result
    }
    if (!request.signal.aborted) refreshed.value = new Date().toLocaleTimeString('zh-CN',{hour12:false,timeZone:'Asia/Shanghai'})
  } catch {
    if (!request.signal.aborted) error.value = '暂时无法加载统计数据，请稍后重试。'
  } finally {
    if (!request.signal.aborted) loading.value = false
  }
}

function change(next: Tab, article = '') {
  tab.value = next
  search.value = query.value = ''
  path.value = article
  rows.value = undefined
  page.value = 1
  if (live.value && !valid.value) {
    range.value = 7
    to.value = today.value = dateInChina()
    from.value = shiftDate(to.value,-6)
  }
  void load()
}

function listPage(p: number) {
  page.value = p
  void load()
}

function filter() {
  query.value = search.value.trim()
  listPage(1)
}

function tick() {
  if (document.hidden || selected.value || loading.value) return
  if (today.value !== dateInChina()) {
    today.value = dateInChina()
    if (range.value) { dates(range.value); return }
  }
  if (live.value || tab.value === '数据概览') void load(true)
}
onMounted(() => {
  void load()
  timer = window.setInterval(tick, 20000)
  document.addEventListener('visibilitychange',tick)
})
onBeforeUnmount(() => {
  window.clearInterval(timer)
  document.removeEventListener('visibilitychange',tick)
  controller?.abort()
})
</script>

<template>
  <div class="visitor-page">
    <header class="v-top">
      <div><h1>访客分析</h1><p>北京时间<span v-if="refreshed"> · {{ refreshed }} 更新</span></p></div>
      <div class="v-controls">
        <div v-if="!live" class="v-ranges">
          <button v-for="n in [1,7,30,0]" :key="n" :aria-pressed="range===n" @click="dates(n)">
            {{ n===1 ? '今天' : n ? '近 '+n+' 天' : '自定义' }}
          </button>
        </div>
        <button class="v-btn refresh" title="刷新数据" aria-label="刷新数据" :disabled="loading" @click="load()"><RefreshCw :size="16"/></button>
      </div>
    </header>
    <form v-if="!live && !range" class="v-dates" @submit.prevent="listPage(1)">
      <input v-model="from" type="date" required aria-label="开始日期" :max="today"/>
      至 <input v-model="to" type="date" required aria-label="结束日期" :max="today"/>
      <button class="v-btn" type="submit">查询</button>
    </form>
    <nav class="v-tabs" aria-label="访客分析视图">
      <button v-for="name in tabs" :key="name" :aria-current="tab===name?'page':undefined" @click="change(name)">{{ name }}</button>
    </nav>
    <div v-if="error" class="v-panel v-empty" role="alert">{{ error }} <button class="v-btn" @click="load()">重试</button></div>
    <div v-else-if="loading" class="v-panel v-empty" role="status">正在读取访客数据…</div>
    <template v-else-if="tab==='数据概览' && overview">
      <section class="v-metrics" aria-label="访问概况">
        <div v-for="card in cards" :key="card.name" class="v-stat">
          <span><component :is="card.icon" :size="16"/>{{ card.name }}</span>
          <strong>{{ card.value }}</strong><small>{{ card.hint }}</small>
        </div>
        <button class="v-stat v-now" @click="change('实时访客')">
          <span><Radio :size="17"/>当前在线</span>
          <strong>{{ overview.online }}</strong><small>查看实时访客 <ChevronRight :size="14"/></small>
        </button>
      </section>
      <div class="v-grid">
        <VisitorTrend :data="overview"/>
        <VisitorRanks title="主要来源" :items="overview.sources" :limit="5"/>
        <VisitorPatterns :hours="overview.hours"/>
        <VisitorRanks title="访问设备" :items="overview.devices"/>
      </div>
      <p class="v-foot">按浏览器识别访客，连续 30 分钟没有活动后计为一次新来访。停留时间按页面可见时长估算。明细保留 {{ overview.retentionDays }} 天。</p>
    </template>

    <section v-else-if="listing && rows" class="v-panel">
      <div class="v-list-title">
        <div><h2>{{ live?'当前在线':'来访记录' }} · {{ rows.total.toLocaleString() }}</h2>
          <small>{{ live ? '最近 65 秒内有可见页面，每 20 秒刷新' : '按最近活动排序，点击一条记录查看完整轨迹' }}</small>
        </div>
        <form class="v-search" @submit.prevent="filter">
          <Search :size="16"/><input v-model="search" type="search" aria-label="搜索访客" maxlength="100" placeholder="编号、IP、地域、浏览器或文章"/>
          <button type="submit">搜索</button>
        </form>
      </div>
      <button v-if="path" class="v-chip" @click="change('来访记录')">{{ selectedArticle?.title || path }} <X :size="14"/></button>
      <div v-if="rows.items.length" class="v-list">
        <div class="v-row v-labels"><span>访客 / 最近活动</span><span>地区 / IP</span><span>设备 / 浏览器</span>
          <span>{{ live?'当前页面':path || query?'匹配页面':'最近页面' }} / 来源</span><span>浏览 / 停留</span><span>累计</span></div>
        <button v-for="row in rows.items" :key="row.visitorId+'-'+row.start" class="v-row" @click="selected=row.visitorId">
          <span><b><i v-if="row.online" class="v-dot" aria-label="在线"/>#{{ row.visitorId }}</b><small>{{ stamp(row.lastSeen).slice(5) }}</small></span>
          <span>{{ area(row.client) }}<small>{{ row.client.ip }}</small></span>
          <span>{{ row.client.device }} · {{ row.client.os }}<small>{{ row.client.browser }}</small></span>
          <span :title="row.path">{{ pageLabel(row.path,row.title) }}<small>{{ row.source || '直接或未知' }}</small></span>
          <span>{{ row.views }} 页<small>{{ duration(row.seconds) }}</small></span>
          <span>{{ row.visits }} 次</span><ChevronRight :size="16"/>
        </button>
      </div>
      <p v-else class="v-empty">{{ query ? '没有匹配的来访记录' : live ? '当前没有在线访客' : '这段时间没有来访记录' }}</p>
      <div v-if="rows.total>rows.size" class="v-paging">
        <button class="v-btn" :disabled="page<=1" aria-label="上一页" @click="listPage(page-1)"><ArrowLeft :size="16"/></button>
        {{ page }} / {{ Math.ceil(rows.total/rows.size) }}
        <button class="v-btn" :disabled="page*rows.size>=rows.total" aria-label="下一页" @click="listPage(page+1)"><ArrowRight :size="16"/></button>
      </div>
    </section>

    <section v-else-if="tab==='文章阅读' && overview" class="v-panel">
      <div class="v-heading"><h2>文章阅读</h2><small>滚动 ≥ 95% 计为到底</small></div>
      <div v-if="overview.articles.length" class="v-list">
        <div class="v-row v-labels v-article"><span>文章</span><span>浏览</span><span>访客</span><span>平均停留</span><span>到底率</span></div>
        <button v-for="article in overview.articles" :key="article.path" class="v-row v-article" @click="change('来访记录', article.path)">
          <b>{{ article.title }}</b><span>{{ article.views }} 次</span><span>{{ article.visitors }} 人</span>
          <span>{{ duration(article.seconds/article.views) }}</span><span>{{ percent(article.completed,article.views) }}</span><ChevronRight :size="16"/>
        </button>
      </div>
      <p v-else class="v-empty">所选日期还没有文章浏览记录</p>
      <p v-if="overview.articles.length" class="v-foot">点击文章查看来访记录。浏览次数包含重新打开页面，与仪表盘中按 IP 去重的阅读数分别统计。</p>
    </section>

    <template v-else-if="overview">
      <p v-if="!overview.geoAvailable" class="v-foot">尚未配置离线归属地库，新公网来访的地区将显示为未知。</p>
      <div class="v-grid even">
        <VisitorRegions :regions="overview.regions"/>
        <VisitorRanks title="地域分布" :items="overview.regions"/>
        <VisitorRanks title="访问来源" :items="overview.sources"/>
        <VisitorRanks title="浏览器" :items="overview.browsers"/>
        <VisitorRanks title="进入页面" :items="overview.entries"/>
        <VisitorRanks title="最后访问页面" :items="overview.exits"/>
        <VisitorRanks title="外链去向" :items="overview.outbound"/>
        <VisitorRanks title="设备类型" :items="overview.devices"/>
      </div>
      <p class="v-foot">地域为 IP 估算。只记录本站页面与来源域名，每页保留最后一次外链的域名。</p>
    </template>
    <VisitorJourney v-if="selected" :id="selected" @close="selected=undefined"/>
  </div>
</template>

<style src="../../styles/visitors.css"></style>
