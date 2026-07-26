<script setup lang="ts">
import { FolderOpen, Hash, LoaderCircle, Plus } from '@lucide/vue'
import { computed, onMounted, reactive, ref } from 'vue'

import { api, ApiError, type CategoryResponse, type TagResponse } from '@/services/api'

const props = defineProps<{ type: 'categories' | 'tags' }>()

const categories = ref<CategoryResponse[]>([])
const tags = ref<TagResponse[]>([])
const loading = ref(true)
const saving = ref(false)
const message = ref('')
const loadError = ref('')
const submitError = ref('')

const categoryForm = reactive({ name: '', slug: '', icon: '', description: '' })
const tagForm = reactive({ name: '', slug: '' })

const isCategory = computed(() => props.type === 'categories')
const title = computed(() => (isCategory.value ? '分类管理' : '标签管理'))
const subtitle = computed(() => (isCategory.value ? '组织文章主题和展示卡片' : '维护文章标签和浏览入口'))
const rows = computed(() => (isCategory.value ? categories.value : tags.value))

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    if (isCategory.value) {
      categories.value = await api.categories()
    } else {
      tags.value = await api.tags()
    }
  } catch (error: unknown) {
    loadError.value = error instanceof ApiError ? error.message : `${title.value}加载失败，请稍后重试。`
  } finally {
    loading.value = false
  }
}

function syncSlug(form: { name: string; slug: string }) {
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
    if (isCategory.value) {
      const created = await api.createCategory(categoryForm)
      categories.value = [...categories.value, created]
      Object.assign(categoryForm, { name: '', slug: '', icon: '', description: '' })
      message.value = '分类已创建'
    } else {
      const created = await api.createTag(tagForm)
      tags.value = [...tags.value, created]
      Object.assign(tagForm, { name: '', slug: '' })
      message.value = '标签已创建'
    }
  } catch (error: unknown) {
    submitError.value = error instanceof ApiError ? error.message : `创建${isCategory.value ? '分类' : '标签'}失败，请重试。`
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
          <h2>{{ title }}</h2>
          <p>{{ subtitle }}</p>
        </div>
        <FolderOpen v-if="isCategory" :size="22" aria-hidden="true" />
        <Hash v-else :size="22" aria-hidden="true" />
      </div>

      <form class="editor-form" @submit.prevent="submit">
        <template v-if="isCategory">
          <label>
            <span>分类名称</span>
            <input v-model="categoryForm.name" name="categoryName" autocomplete="off" required placeholder="技术栈…" @blur="syncSlug(categoryForm)" />
          </label>
          <label>
            <span>Slug</span>
            <input v-model="categoryForm.slug" name="categorySlug" autocomplete="off" spellcheck="false" required placeholder="tech-stack…" />
          </label>
          <label>
            <span>图标</span>
            <input v-model="categoryForm.icon" name="categoryIcon" autocomplete="off" spellcheck="false" placeholder="code…" />
          </label>
          <label>
            <span>描述</span>
            <textarea v-model="categoryForm.description" name="categoryDescription" rows="4" placeholder="这个分类关注什么内容…" />
          </label>
        </template>

        <template v-else>
          <label>
            <span>标签名称</span>
            <input v-model="tagForm.name" name="tagName" autocomplete="off" required placeholder="Vue…" @blur="syncSlug(tagForm)" />
          </label>
          <label>
            <span>Slug</span>
            <input v-model="tagForm.slug" name="tagSlug" autocomplete="off" spellcheck="false" required placeholder="vue…" />
          </label>
        </template>

        <p v-if="submitError" class="form-error" role="alert">{{ submitError }}</p>
        <p v-else-if="message" class="form-success" role="status">{{ message }}</p>
        <button class="primary-button" type="submit" :disabled="saving">
          <LoaderCircle v-if="saving" :size="17" class="spin" aria-hidden="true" />
          <Plus v-else :size="17" aria-hidden="true" />
          {{ saving ? '正在创建…' : `创建${isCategory ? '分类' : '标签'}` }}
        </button>
      </form>
    </section>

    <section class="admin-card list-card">
      <div class="panel-heading">
        <h2>已有{{ isCategory ? '分类' : '标签' }}</h2>
      </div>
      <div class="taxonomy-list">
        <article v-if="loading" class="taxonomy-item" role="status">正在加载…</article>
        <article v-else-if="loadError" class="taxonomy-item taxonomy-state-error" role="alert">
          <span>{{ loadError }}</span>
          <button class="inline-action" type="button" @click="load">重新加载</button>
        </article>
        <article v-else-if="rows.length === 0" class="taxonomy-item">暂无数据。</article>
        <template v-else-if="isCategory">
          <article v-for="category in categories" :key="category.id" class="taxonomy-item">
            <span class="taxonomy-icon"><FolderOpen :size="18" aria-hidden="true" /></span>
            <div class="taxonomy-copy">
              <strong>{{ category.name }}</strong>
              <p>{{ category.description || '暂无描述' }}</p>
              <small>/{{ category.slug }} · 图标 {{ category.icon || 'folder' }}</small>
            </div>
            <small>{{ category.postCount }} 篇文章</small>
          </article>
        </template>
        <template v-else>
          <article v-for="tag in tags" :key="tag.id" class="taxonomy-item">
            <span class="taxonomy-icon"><Hash :size="18" aria-hidden="true" /></span>
            <div class="taxonomy-copy">
              <strong>{{ tag.name }}</strong>
              <p>/{{ tag.slug }}</p>
            </div>
            <small>{{ tag.postCount }} 篇文章</small>
          </article>
        </template>
      </div>
    </section>
  </div>
</template>
