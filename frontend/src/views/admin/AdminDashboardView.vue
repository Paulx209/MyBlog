<script setup lang="ts">
import {
  Activity,
  Eye,
  FilePenLine,
  MessageCircle,
  PenLine,
  ShieldCheck,
  TrendingUp,
} from '@lucide/vue'
import { computed, onMounted, ref } from 'vue'

import { api, ApiError, type ActivityLogResponse, type DashboardMetricsResponse } from '@/services/api'

const dashboard = ref<DashboardMetricsResponse | null>(null)
const loading = ref(true)
const error = ref('')

const chartLeft = 38
const chartRight = 720
const chartTop = 18
const chartBottom = 230
const chartWidth = chartRight - chartLeft

const trend = computed(() => dashboard.value?.readTrend ?? [])
const hotPosts = computed(() => dashboard.value?.hotPosts ?? [])
const activities = computed(() => dashboard.value?.activities ?? [])
const trendTotal = computed(() => trend.value.reduce((total, point) => total + Math.max(0, point.reads), 0))
const peakReads = computed(() => Math.max(0, ...trend.value.map((point) => point.reads)))
const hasTrendReads = computed(() => trendTotal.value > 0)
const chartStep = computed(() => Math.max(1, Math.ceil(peakReads.value / 4)))
const chartMaxReads = computed(() => chartStep.value * 4)
const chartTicks = computed(() => Array.from({ length: 5 }, (_, index) => ({
  value: chartMaxReads.value - chartStep.value * index,
  y: chartTop + ((chartBottom - chartTop) / 4) * index,
})))
const publishedPercent = computed(() => {
  const data = dashboard.value
  if (!data || data.totalPosts <= 0) {
    return 0
  }
  return Math.min(100, Math.max(0, (data.publishedPosts / data.totalPosts) * 100))
})
const trendAriaLabel = computed(() => {
  if (trend.value.length === 0) {
    return '近 7 天暂无阅读趋势数据'
  }
  const dailyValues = trend.value
    .map((point) => `${formatTrendDate(point.date)} ${formatNumber(point.reads)} 次`)
    .join('，')
  return `近 7 天阅读趋势，总计 ${formatNumber(trendTotal.value)} 次，单日峰值 ${formatNumber(peakReads.value)} 次。${dailyValues}`
})

const statCards = computed(() => {
  const data = dashboard.value
  return [
    { label: '文章总数', value: data?.totalPosts ?? 0, note: `${data?.publishedPosts ?? 0} 篇已发布`, icon: PenLine, tone: 'green' },
    { label: '草稿箱', value: data?.draftPosts ?? 0, note: '待继续编辑', icon: FilePenLine, tone: 'gold' },
    { label: '累计阅读', value: data?.totalReads ?? 0, note: `今日 ${data?.todayReads ?? 0}`, icon: Eye, tone: 'blue' },
    { label: '评论总数', value: data?.totalComments ?? 0, note: '含待审与隐藏', icon: MessageCircle, tone: 'mint' },
  ]
})

const trendPath = computed(() => {
  if (trend.value.length === 0) {
    return ''
  }
  return trend.value
    .map((point, index) => `${index === 0 ? 'M' : 'L'} ${dayX(index)} ${chartY(point.reads)}`)
    .join(' ')
})

const fillPath = computed(() => {
  if (!trendPath.value || trend.value.length === 0) {
    return ''
  }
  return `${trendPath.value} L ${dayX(trend.value.length - 1)} ${chartBottom} L ${chartLeft} ${chartBottom} Z`
})

function dayX(index: number) {
  if (trend.value.length <= 1) {
    return chartLeft
  }
  return chartLeft + (chartWidth / (trend.value.length - 1)) * index
}

function chartY(reads: number) {
  const ratio = Math.max(0, reads) / chartMaxReads.value
  return chartBottom - ratio * (chartBottom - chartTop)
}

function formatNumber(value: number | string) {
  return typeof value === 'number' ? new Intl.NumberFormat('zh-CN').format(value) : value
}

function formatDate(value?: string | null) {
  if (!value) {
    return '-'
  }
  return value.replace('T', ' ').slice(0, 16)
}

function formatTrendDate(value: string) {
  const normalized = value.includes('T') ? value : `${value}T00:00:00`
  const date = new Date(normalized)
  if (Number.isNaN(date.getTime())) {
    return value
  }
  return new Intl.DateTimeFormat('zh-CN', { month: '2-digit', day: '2-digit' }).format(date)
}

function actionLabel(actionType: string) {
  const labels: Record<string, string> = {
    CREATE_POST: '新建文章',
    UPDATE_POST: '更新文章',
    PUBLISH_POST: '发布文章',
    UNPUBLISH_POST: '转为草稿',
    DELETE_POST: '删除文章',
    COMMENT_APPROVED: '通过评论',
    COMMENT_HIDDEN: '隐藏评论',
    COMMENT_REJECTED: '拒绝评论',
    COMMENT_PENDING: '转为待审核',
    DELETE_COMMENT: '删除评论',
    CREATE_SERIES: '新建专栏',
    UPDATE_SERIES: '更新专栏',
    PUBLISH_SERIES: '发布专栏',
    UNPUBLISH_SERIES: '转为草稿',
    DELETE_SERIES: '删除专栏',
    ADD_SERIES_CHAPTER: '添加章节',
    REMOVE_SERIES_CHAPTER: '移除章节',
    REORDER_SERIES: '调整章节',
    REPLY_CHAT: '回复会话',
    CLOSE_CHAT: '关闭会话',
  }
  return labels[actionType] ?? actionType
}

function activitySummary(activity: ActivityLogResponse) {
  const legacyDescriptions: Record<string, string> = {
    'Created a post': '创建了文章',
    'Updated a post': '更新了文章',
    'Published a post': '发布了文章',
    'Moved a post back to draft': '将文章转为草稿',
    'Deleted a post': '删除了文章',
    'Replied to a visitor conversation': '回复了访客会话',
    'Closed a visitor conversation': '关闭了访客会话',
  }
  return legacyDescriptions[activity.summary ?? ''] ?? activity.summary ?? '后台操作'
}

function activityIcon(activity: ActivityLogResponse) {
  if (activity.targetType === 'COMMENT' || activity.targetType === 'CHAT') {
    return MessageCircle
  }
  if (activity.actionType.includes('PUBLISH')) {
    return TrendingUp
  }
  return FilePenLine
}

function activityTone(activity: ActivityLogResponse) {
  if (activity.targetType === 'COMMENT' || activity.targetType === 'CHAT') {
    return 'mint'
  }
  if (activity.actionType.includes('DELETE') || activity.actionType.includes('REJECTED')) {
    return 'gray'
  }
  if (activity.actionType.includes('PUBLISH')) {
    return 'green'
  }
  return 'blue'
}

async function loadDashboard() {
  loading.value = true
  error.value = ''
  try {
    dashboard.value = await api.dashboard()
  } catch (err) {
    error.value = err instanceof ApiError ? err.message : '数据看板加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(loadDashboard)
</script>

<template>
  <div class="dashboard-page">
    <section v-if="loading" class="admin-card dashboard-state" role="status">
      <Activity :size="22" aria-hidden="true" />
      <span>正在加载数据看板…</span>
    </section>

    <section v-else-if="error" class="admin-card dashboard-state" role="alert">
      <ShieldCheck :size="22" aria-hidden="true" />
      <span>{{ error }}</span>
      <button type="button" @click="loadDashboard">重试</button>
    </section>

    <template v-else>
      <div class="dashboard-grid">
        <section class="stat-card" v-for="card in statCards" :key="card.label">
          <span class="stat-icon" :class="`tone-${card.tone}`">
            <component :is="card.icon" :size="30" aria-hidden="true" />
          </span>
          <div>
            <p>{{ card.label }}</p>
            <strong>{{ formatNumber(card.value) }}</strong>
            <span>{{ card.note }}</span>
          </div>
        </section>
      </div>

      <div class="dashboard-panels">
        <section class="admin-card chart-card">
          <div class="panel-heading">
            <div>
              <h2>阅读趋势</h2>
              <p v-if="trend.length">
                近 7 天共 {{ formatNumber(trendTotal) }} 次，单日峰值 {{ formatNumber(peakReads) }} 次
              </p>
              <p v-else>等待第一批阅读趋势数据</p>
            </div>
            <RouterLink class="chart-range-label" to="/admin/visitors">访客分析</RouterLink>
          </div>
          <div v-if="!hasTrendReads" class="dashboard-chart-empty">
            <Activity :size="24" aria-hidden="true" />
            <strong>{{ trend.length ? '近 7 天还没有计入阅读' : '暂无趋势数据' }}</strong>
            <p>
              {{ (dashboard?.publishedPosts ?? 0) > 0
                ? '有新的文章阅读后，这里会展示每日变化。'
                : '发布文章后，这里会展示每日阅读变化。' }}
            </p>
          </div>
          <svg v-else class="traffic-chart" viewBox="0 0 760 280" role="img" :aria-label="trendAriaLabel">
            <defs>
              <linearGradient id="dashboardReadFill" x1="0" x2="0" y1="0" y2="1">
                <stop offset="0%" stop-color="#6f9b72" stop-opacity="0.24" />
                <stop offset="100%" stop-color="#6f9b72" stop-opacity="0" />
              </linearGradient>
            </defs>
            <g class="chart-grid">
              <line
                v-for="tick in chartTicks"
                :key="tick.value"
                :x1="chartLeft"
                :x2="chartRight"
                :y1="tick.y"
                :y2="tick.y"
              />
            </g>
            <g class="chart-axis">
              <text
                v-for="tick in chartTicks"
                :key="`axis-${tick.value}`"
                class="chart-axis-label"
                :x="chartLeft - 10"
                :y="tick.y + 4"
              >
                {{ formatNumber(tick.value) }}
              </text>
            </g>
            <path :d="fillPath" fill="url(#dashboardReadFill)" />
            <path :d="trendPath" class="chart-line visits" />
            <g class="chart-points">
              <g v-for="(point, index) in trend" :key="point.date">
                <circle class="chart-point" :cx="dayX(index)" :cy="chartY(point.reads)" r="4">
                  <title>{{ formatTrendDate(point.date) }}：{{ formatNumber(point.reads) }} 次</title>
                </circle>
                <text
                  class="chart-value"
                  :x="dayX(index)"
                  :y="Math.max(chartTop + 12, chartY(point.reads) - 10)"
                >
                  {{ formatNumber(point.reads) }}
                </text>
              </g>
            </g>
            <g class="chart-days">
              <text v-for="(point, index) in trend" :key="`day-${point.date}`" :x="dayX(index)" y="270">
                {{ formatTrendDate(point.date) }}
              </text>
            </g>
          </svg>
        </section>

        <section class="admin-card activity-card">
          <div class="panel-heading">
            <h2>最近活动</h2>
            <RouterLink to="/admin/posts">文章管理</RouterLink>
          </div>
          <ul class="activity-list">
            <li v-if="activities.length === 0">
              <span class="activity-icon tone-gray">
                <Activity :size="18" />
              </span>
              <div>
                <strong>暂无后台活动</strong>
                <p>创建文章或审核评论后会出现在这里</p>
              </div>
            </li>
            <li v-for="activity in activities" :key="activity.id">
              <span class="activity-icon" :class="`tone-${activityTone(activity)}`">
                <component :is="activityIcon(activity)" :size="18" />
              </span>
              <div>
                <strong>{{ actionLabel(activity.actionType) }}：{{ activity.title }}</strong>
                <p>{{ activitySummary(activity) }} · {{ formatDate(activity.createdAt) }}</p>
              </div>
            </li>
          </ul>
        </section>
      </div>

      <div class="dashboard-panels lower-panels">
        <section class="admin-card table-card">
          <div class="panel-heading">
            <h2>热门文章</h2>
            <RouterLink to="/admin/posts">查看全部</RouterLink>
          </div>
          <table class="admin-table">
            <thead>
              <tr>
                <th>标题</th>
                <th>状态</th>
                <th>计入阅读</th>
                <th>发布时间</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="hotPosts.length === 0">
                <td colspan="4">还没有已发布文章。</td>
              </tr>
              <tr v-for="post in hotPosts" :key="post.id">
                <td>
                  <strong>{{ post.title }}</strong>
                  <small>/posts/{{ post.slug }}</small>
                </td>
                <td>
                  <span class="status-pill" :class="post.status.toLowerCase()">
                    {{ post.status === 'PUBLISHED' ? '已发布' : '草稿' }}
                  </span>
                </td>
                <td>{{ formatNumber(post.readCount) }}</td>
                <td>{{ formatDate(post.publishedAt) }}</td>
              </tr>
            </tbody>
          </table>
        </section>

        <section class="admin-card content-status-card">
          <div class="panel-heading">
            <div>
              <h2>文章状态</h2>
              <p>只比较文章发布与草稿数量</p>
            </div>
            <RouterLink to="/admin/posts">文章管理</RouterLink>
          </div>
          <div v-if="(dashboard?.totalPosts ?? 0) > 0" class="content-status-summary">
            <div class="content-status-lead">
              <strong>{{ dashboard?.publishedPosts ?? 0 }}</strong>
              <span>/ {{ dashboard?.totalPosts ?? 0 }} 篇已发布</span>
              <small>{{ Math.round(publishedPercent) }}%</small>
            </div>
            <div
              class="content-status-track"
              role="progressbar"
              aria-label="文章发布比例"
              aria-valuemin="0"
              aria-valuemax="100"
              :aria-valuenow="Math.round(publishedPercent)"
              :aria-valuetext="`${dashboard?.publishedPosts ?? 0} / ${dashboard?.totalPosts ?? 0} 篇已发布`"
            >
              <span :style="{ width: `${publishedPercent}%` }"></span>
            </div>
            <dl class="content-status-breakdown">
              <div>
                <dt>已发布</dt>
                <dd>{{ dashboard?.publishedPosts ?? 0 }} 篇</dd>
              </div>
              <div>
                <dt>草稿</dt>
                <dd>{{ dashboard?.draftPosts ?? 0 }} 篇</dd>
              </div>
            </dl>
          </div>
          <div v-else class="dashboard-panel-empty">
            <strong>还没有文章</strong>
            <p>创建第一篇文章后，这里会展示真实的发布结构。</p>
            <RouterLink class="secondary-button compact" to="/admin/posts/new">写第一篇文章</RouterLink>
          </div>
        </section>
      </div>
    </template>
  </div>
</template>
