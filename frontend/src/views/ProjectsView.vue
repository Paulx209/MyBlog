<script setup lang="ts">
import { ArrowUpRight, Code2, GitFork, RefreshCw, Star } from '@lucide/vue'
import { computed, onMounted, ref } from 'vue'

import GitHubMark from '@/components/GitHubMark.vue'
import { DEFAULT_SITE_PROFILE } from '@/config/site'
import {
  api,
  type GitHubProjectCollectionResponse,
  type GitHubRepositoryResponse,
} from '@/services/api'
import { formatFullDate } from '@/services/format'

const projects = ref<GitHubProjectCollectionResponse | null>(null)
const loading = ref(true)
const errorMessage = ref('')
const githubUsername = computed(() => projects.value?.profile.login || 'Paulx209')

const githubUrl = computed(() => (
  projects.value?.profile.htmlUrl
  || DEFAULT_SITE_PROFILE.githubUrl
))
const featuredRepository = computed(() => projects.value?.repositories[0] || null)
const otherRepositories = computed(() => projects.value?.repositories.slice(1) || [])
const totalStars = computed(() => (
  projects.value?.repositories.reduce((total, repository) => total + repository.stars, 0) || 0
))
const languageSummary = computed(() => {
  const counts = new Map<string, number>()
  projects.value?.repositories.forEach((repository) => {
    if (repository.language) {
      counts.set(repository.language, (counts.get(repository.language) || 0) + 1)
    }
  })
  return [...counts.entries()]
    .sort((left, right) => right[1] - left[1])
    .slice(0, 3)
    .map(([language]) => language)
    .join(' · ')
})

function repositoryDate(repository: GitHubRepositoryResponse) {
  return repository.pushedAt ? formatFullDate(repository.pushedAt) : '暂无更新记录'
}

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    projects.value = await api.publicGitHubProjects()
  } catch (error) {
    projects.value = null
    errorMessage.value = error instanceof Error ? error.message : 'GitHub 项目暂时无法加载'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="github-project-page" aria-labelledby="github-project-title">
    <header class="github-project-head">
      <div class="github-project-identity">
        <span aria-hidden="true"><GitHubMark :size="18" /></span>
        <span>{{ githubUsername ? `@${githubUsername}` : 'GitHub' }}</span>
      </div>
      <div class="github-project-title-row">
        <h2 id="github-project-title">项目</h2>
        <a :href="githubUrl" target="_blank" rel="noreferrer">
          查看 GitHub
          <ArrowUpRight :size="15" aria-hidden="true" />
        </a>
      </div>
    </header>

    <div v-if="loading" class="public-empty is-loading" role="status">正在读取公开仓库…</div>
    <div v-else-if="errorMessage" class="public-empty is-error" role="alert">
      <strong>项目暂时没有同步过来</strong>
      <span>{{ errorMessage }}</span>
      <div class="github-project-error-actions">
        <button class="public-state-action" type="button" @click="load">
          <RefreshCw :size="14" aria-hidden="true" />
          重试
        </button>
        <a class="public-state-action is-secondary" :href="githubUrl" target="_blank" rel="noreferrer">直接访问 GitHub</a>
      </div>
    </div>
    <div v-else-if="!projects || projects.repositories.length === 0" class="public-empty is-empty">
      <strong>还没有公开项目</strong>
      <span>公开仓库出现后会自动展示在这里。</span>
    </div>

    <template v-else>
      <dl class="github-project-facts" aria-label="GitHub 项目概览">
        <div>
          <dt>{{ projects.repositories.length }}</dt>
          <dd>原创仓库</dd>
        </div>
        <div>
          <dt>{{ totalStars }}</dt>
          <dd>Stars</dd>
        </div>
        <div>
          <dt>{{ languageSummary || '—' }}</dt>
          <dd>主要语言</dd>
        </div>
      </dl>

      <article v-if="featuredRepository" class="github-featured-project">
        <span class="github-featured-index" aria-hidden="true">LATEST / 01</span>
        <div class="github-featured-copy">
          <div class="github-repository-name">
            <Code2 :size="17" aria-hidden="true" />
            <span>{{ featuredRepository.fullName }}</span>
          </div>
          <h3>{{ featuredRepository.name }}</h3>
          <p>{{ featuredRepository.description || '代码和想法正在持续整理。' }}</p>
          <div class="github-repository-meta">
            <span v-if="featuredRepository.language">{{ featuredRepository.language }}</span>
            <span><Star :size="13" aria-hidden="true" /> {{ featuredRepository.stars }}</span>
            <span><GitFork :size="13" aria-hidden="true" /> {{ featuredRepository.forks }}</span>
            <time :datetime="featuredRepository.pushedAt || undefined">{{ repositoryDate(featuredRepository) }}</time>
          </div>
        </div>
        <a :href="featuredRepository.htmlUrl" target="_blank" rel="noreferrer" :aria-label="`打开 ${featuredRepository.name} 仓库`">
          打开仓库
          <ArrowUpRight :size="16" aria-hidden="true" />
        </a>
      </article>

      <div class="github-repository-list" aria-label="其他 GitHub 仓库">
        <a
          v-for="(repository, index) in otherRepositories"
          :key="repository.id"
          :href="repository.htmlUrl"
          class="github-repository-row"
          target="_blank"
          rel="noreferrer"
        >
          <span class="github-repository-index">{{ String(index + 2).padStart(2, '0') }}</span>
          <span class="github-repository-copy">
            <strong>{{ repository.name }}</strong>
            <small>{{ repository.description || '持续更新中' }}</small>
          </span>
          <span class="github-repository-language">{{ repository.language || '—' }}</span>
          <span class="github-repository-stats">
            <span><Star :size="12" aria-hidden="true" /> {{ repository.stars }}</span>
            <span><GitFork :size="12" aria-hidden="true" /> {{ repository.forks }}</span>
          </span>
          <ArrowUpRight :size="15" aria-hidden="true" />
        </a>
      </div>
    </template>
  </section>
</template>
