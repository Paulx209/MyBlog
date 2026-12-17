<script setup lang="ts">
import { FolderOpen, LoaderCircle, Plus } from '@lucide/vue'
import { onMounted, reactive, ref } from 'vue'

import { api, ApiError, type CategoryResponse } from '@/services/api'

const categories = ref<CategoryResponse[]>([])
const loading = ref(true)
const saving = ref(false)
const message = ref('')
const loadError = ref('')
const submitError = ref('')

const form = reactive({ name: '', slug: '', icon: '', description: '' })

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    categories.value = await api.categories()
  } catch (error: unknown) {
    loadError.value = error instanceof ApiError ? error.message : '分类管理加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

function syncSlug() {
  if (!form.name || form.slug) {
    return
  }
  form.slug = form.name
    .trim()
    .toLowerCase()
    .replace(/[^\w\u4e00-\u9fa5]+/g, '-')
    .replace(/^-+|-+$/g, '')
}

async function submit() {
  saving.value = true
  message.value = ''
  submitError.value = ''
  try {
    const created = await api.createCategory(form)
    categories.value = [...categories.value, created]
    Object.assign(form, { name: '', slug: '', icon: '', description: '' })
    message.value = '分类已创建'
  } catch (error: unknown) {
    submitError.value = error instanceof ApiError ? error.message : '创建分类失败，请重试。'
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  void load()
})
</script>

<template>
  <div class="admin-page-grid narrow">
    <section class="admin-card editor-card">
      <div class="panel-heading">
        <div>
          <h2>分类管理</h2>
          <p>组织文章主题和展示卡片</p>
        </div>
        <FolderOpen :size="22" aria-hidden="true" />
      </div>

      <form class="editor-form" @submit.prevent="submit">
        <label>
          <span>分类名称</span>
          <input v-model="form.name" name="categoryName" autocomplete="off" required placeholder="技术栈…" @blur="syncSlug" />
        </label>
        <label>
          <span>Slug</span>
          <input v-model="form.slug" name="categorySlug" autocomplete="off" spellcheck="false" required placeholder="tech-stack…" />
        </label>
        <label>
          <span>图标</span>
          <input v-model="form.icon" name="categoryIcon" autocomplete="off" spellcheck="false" placeholder="code…" />
        </label>
        <label>
          <span>描述</span>
          <textarea v-model="form.description" name="categoryDescription" rows="4" placeholder="这个分类关注什么内容…" />
        </label>

        <p v-if="submitError" class="form-error" role="alert">{{ submitError }}</p>
        <p v-else-if="message" class="form-success" role="status">{{ message }}</p>
        <button class="primary-button" type="submit" :disabled="saving">
          <LoaderCircle v-if="saving" :size="17" class="spin" aria-hidden="true" />
          <Plus v-else :size="17" aria-hidden="true" />
          {{ saving ? '正在创建…' : '创建分类' }}
        </button>
      </form>
    </section>

    <section class="admin-card list-card">
      <div class="panel-heading">
        <h2>已有分类</h2>
      </div>
      <div class="taxonomy-list">
        <article v-if="loading" class="taxonomy-item" role="status">正在加载…</article>
        <article v-else-if="loadError" class="taxonomy-item taxonomy-state-error" role="alert">
          <span>{{ loadError }}</span>
          <button class="inline-action" type="button" @click="load">重新加载</button>
        </article>
        <article v-else-if="categories.length === 0" class="taxonomy-item">暂无数据。</article>
        <article v-for="category in categories" v-else :key="category.id" class="taxonomy-item">
          <span class="taxonomy-icon"><FolderOpen :size="18" aria-hidden="true" /></span>
          <div class="taxonomy-copy">
            <strong>{{ category.name }}</strong>
            <p>{{ category.description || '暂无描述' }}</p>
            <small>/{{ category.slug }} · 图标 {{ category.icon || 'folder' }}</small>
          </div>
          <small>{{ category.postCount }} 篇文章</small>
        </article>
      </div>
    </section>
  </div>
</template>
