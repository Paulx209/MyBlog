<script setup lang="ts">
import { ImagePlus, LoaderCircle, RotateCcw, Save } from '@lucide/vue'
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'

import { DEFAULT_SITE_PROFILE } from '@/config/site'
import { api, ApiError, type SiteProfileRequest, type SiteProfileResponse } from '@/services/api'

const loading = ref(true)
const saving = ref(false)
const uploadingBootCover = ref(false)
const message = ref('')
const loadError = ref('')
const saveError = ref('')
const avatarFailed = ref(false)
const bootCoverFailed = ref(false)
const bootCoverUploadInput = ref<HTMLInputElement | null>(null)
const hydrated = ref(false)
const cleanSignature = ref('')

const form = reactive<SiteProfileRequest>({
  siteName: '',
  displayName: '',
  avatarUrl: '',
  bootCoverImageUrl: '',
  slogan: '',
  bio: '',
  email: '',
  location: '',
  blogSince: '',
  githubUrl: '',
  twitterUrl: '',
  rssUrl: '',
})

const previewAvatarUrl = computed(() => {
  const value = (form.avatarUrl || '').trim()
  return value && !avatarFailed.value ? value : ''
})
const previewInitial = computed(() => form.displayName.trim().slice(0, 1).toUpperCase() || '博')
const previewBootCoverUrl = computed(() => {
  const value = (form.bootCoverImageUrl || '').trim()
  return value && !bootCoverFailed.value ? value : ''
})
const isDirty = computed(() => hydrated.value && profileSignature() !== cleanSignature.value)

function applyProfile(profile: SiteProfileResponse) {
  Object.assign(form, {
    siteName: profile.siteName,
    displayName: profile.displayName,
    avatarUrl: profile.avatarUrl || '',
    bootCoverImageUrl: profile.bootCoverImageUrl || '',
    slogan: profile.slogan || '',
    bio: profile.bio || '',
    email: profile.email || '',
    location: profile.location || '',
    blogSince: profile.blogSince || '',
    githubUrl: profile.githubUrl || '',
    twitterUrl: profile.twitterUrl || '',
    rssUrl: profile.rssUrl || '',
  })
}

function profileSignature() {
  return JSON.stringify({ ...form })
}

function markClean() {
  cleanSignature.value = profileSignature()
  hydrated.value = true
}

async function load() {
  loading.value = true
  loadError.value = ''
  hydrated.value = false
  try {
    const profile = await api.siteProfile()
    applyProfile(profile)
    markClean()
  } catch (error: unknown) {
    loadError.value = error instanceof ApiError ? error.message : '站点资料加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  message.value = ''
  saveError.value = ''
  try {
    const saved = await api.updateSiteProfile({ ...form })
    applyProfile(saved)
    markClean()
    message.value = '站点资料已更新'
  } catch (error: unknown) {
    saveError.value = error instanceof ApiError ? error.message : '站点资料保存失败，请重试。'
  } finally {
    saving.value = false
  }
}

function chooseBootCoverImage() {
  bootCoverUploadInput.value?.click()
}

async function uploadBootCoverFile(file?: File) {
  if (!file) {
    return
  }
  if (!file.type.startsWith('image/')) {
    saveError.value = '请选择图片文件'
    return
  }

  uploadingBootCover.value = true
  message.value = ''
  saveError.value = ''
  try {
    const uploaded = await api.uploadImage(file)
    form.bootCoverImageUrl = uploaded.url
    bootCoverFailed.value = false
    message.value = '启动页背景已上传，保存资料后生效'
  } catch (error: unknown) {
    saveError.value = error instanceof ApiError ? error.message : '启动页背景上传失败，请重试。'
  } finally {
    uploadingBootCover.value = false
    if (bootCoverUploadInput.value) {
      bootCoverUploadInput.value.value = ''
    }
  }
}

function handleBootCoverInput(event: Event) {
  const input = event.target as HTMLInputElement
  void uploadBootCoverFile(input.files?.[0])
}

function restoreDefaultBootCover() {
  form.bootCoverImageUrl = ''
  bootCoverFailed.value = false
  saveError.value = ''
  message.value = '已切换为默认背景，保存资料后生效'
}

function handleBeforeUnload(event: BeforeUnloadEvent) {
  if (!isDirty.value) {
    return
  }
  event.preventDefault()
  event.returnValue = ''
}

watch(() => form.avatarUrl, () => {
  avatarFailed.value = false
})

watch(() => form.bootCoverImageUrl, () => {
  bootCoverFailed.value = false
})

onBeforeRouteLeave(() => {
  if (!isDirty.value) {
    return true
  }
  return window.confirm('站点资料还有未保存修改，确定离开吗？')
})

onMounted(() => {
  window.addEventListener('beforeunload', handleBeforeUnload)
  void load()
})

onBeforeUnmount(() => {
  window.removeEventListener('beforeunload', handleBeforeUnload)
})
</script>

<template>
  <div v-if="loading" class="admin-card profile-load-state" role="status">正在加载站点资料…</div>
  <div v-else-if="loadError" class="admin-card profile-load-state is-error" role="alert">
    <span>{{ loadError }}</span>
    <button class="secondary-button" type="button" @click="load">重新加载</button>
  </div>
  <div v-else class="admin-page-grid narrow">
    <section class="admin-card editor-card profile-editor">
      <div class="panel-heading">
        <div>
          <h2>站点资料</h2>
          <p>维护前台侧边栏和关于页展示内容。</p>
        </div>
      </div>

      <form class="editor-form" @submit.prevent="save">
        <div class="form-row two">
          <label>
            <span>站点名称</span>
            <input v-model="form.siteName" name="siteName" autocomplete="off" spellcheck="false" placeholder="/home/etge…" />
          </label>
          <label>
            <span>作者名称</span>
            <input v-model="form.displayName" name="displayName" autocomplete="name" placeholder="Sonicge…" />
          </label>
        </div>
        <div class="form-row two">
          <label>
            <span>建站时间</span>
            <input v-model="form.blogSince" name="blogSince" autocomplete="off" spellcheck="false" placeholder="2026-06-01…" />
          </label>
          <label>
            <span>口号（可选）</span>
            <input v-model="form.slogan" name="slogan" autocomplete="off" placeholder="留空则不展示…" />
          </label>
        </div>
        <label>
          <span>头像 URL</span>
            <input v-model="form.avatarUrl" name="avatarUrl" autocomplete="off" spellcheck="false" inputmode="url" placeholder="https://…" />
        </label>

        <section class="profile-boot-setting" aria-labelledby="profile-boot-setting-title">
          <div class="profile-boot-setting-heading">
            <div>
              <span class="profile-boot-setting-kicker">HOME / BOOT COVER</span>
              <h3 id="profile-boot-setting-title">启动页背景</h3>
              <p>保存后，图片将作为 etge 点阵下的淡色底纹。留空使用纯点阵。</p>
            </div>
            <span class="profile-boot-setting-state">{{ previewBootCoverUrl ? 'CUSTOM' : 'DEFAULT' }}</span>
          </div>

          <input
            ref="bootCoverUploadInput"
            hidden
            name="bootCoverFile"
            type="file"
            accept="image/png,image/jpeg,image/webp"
            @change="handleBootCoverInput"
          />

          <label class="profile-boot-url">
            <span>背景图片 URL</span>
            <input
              v-model="form.bootCoverImageUrl"
              name="bootCoverImageUrl"
              autocomplete="off"
              spellcheck="false"
              inputmode="url"
              placeholder="上传图片后自动填入，也可以粘贴 URL…"
            />
          </label>

          <div class="profile-boot-actions">
            <button class="secondary-button" type="button" :disabled="uploadingBootCover" @click="chooseBootCoverImage">
              <LoaderCircle v-if="uploadingBootCover" :size="17" class="spin" aria-hidden="true" />
              <ImagePlus v-else :size="17" aria-hidden="true" />
              {{ uploadingBootCover ? '正在上传…' : '上传背景' }}
            </button>
            <button
              class="secondary-button"
              type="button"
              :disabled="!form.bootCoverImageUrl || uploadingBootCover"
              @click="restoreDefaultBootCover"
            >
              <RotateCcw :size="16" aria-hidden="true" />
              恢复默认
            </button>
            <small>支持 JPG、PNG、WebP、GIF，建议横向大图。</small>
          </div>

          <div class="profile-boot-preview" :class="{ 'is-default': !previewBootCoverUrl }" aria-label="启动页背景预览">
            <img
              v-if="previewBootCoverUrl"
              :src="previewBootCoverUrl"
              alt=""
              aria-hidden="true"
              width="960"
              height="480"
              loading="lazy"
              decoding="async"
              @error="bootCoverFailed = true"
            />
            <div class="profile-boot-preview-shade" aria-hidden="true"></div>
            <div class="profile-boot-preview-copy">
              <span>PERSONAL KNOWLEDGE BASE / READY</span>
              <code>&gt; hello, world_</code>
              <strong>{{ form.siteName || DEFAULT_SITE_PROFILE.siteName }}</strong>
            </div>
          </div>
          <p v-if="form.bootCoverImageUrl && bootCoverFailed" class="profile-boot-preview-error" role="alert">
            图片无法预览，请检查 URL 或重新上传。
          </p>
        </section>

        <label>
          <span>简介</span>
          <textarea v-model="form.bio" name="bio" rows="5" placeholder="关于你的介绍…" />
        </label>
        <div class="form-row two">
          <label>
            <span>Email</span>
            <input v-model="form.email" name="email" type="email" autocomplete="email" spellcheck="false" placeholder="hello@example.com…" />
          </label>
          <label>
            <span>Location</span>
            <input v-model="form.location" name="location" autocomplete="address-level2" placeholder="地球某处…" />
          </label>
        </div>
        <div class="form-row two">
          <label>
            <span>GitHub</span>
            <input v-model="form.githubUrl" name="githubUrl" type="url" autocomplete="off" spellcheck="false" inputmode="url" placeholder="https://github.com/…" />
          </label>
          <label>
            <span>Twitter</span>
            <input v-model="form.twitterUrl" name="twitterUrl" type="url" autocomplete="off" spellcheck="false" inputmode="url" placeholder="https://twitter.com/…" />
          </label>
        </div>
        <label>
          <span>RSS</span>
            <input v-model="form.rssUrl" name="rssUrl" autocomplete="off" spellcheck="false" inputmode="url" placeholder="/rss.xml…" />
        </label>
        <p v-if="saveError" class="form-error" role="alert">{{ saveError }}</p>
        <p v-else-if="message" class="form-success" role="status">{{ message }}</p>
        <button class="primary-button" type="submit" :disabled="saving">
          <LoaderCircle v-if="saving" :size="17" class="spin" aria-hidden="true" />
          <Save v-else :size="17" aria-hidden="true" />
          {{ saving ? '正在保存…' : '保存资料' }}
        </button>
      </form>
    </section>

    <section class="admin-card profile-preview" aria-labelledby="profile-preview-title">
      <span class="profile-preview-kicker">SITE · {{ form.siteName || DEFAULT_SITE_PROFILE.siteName }}</span>
      <img
        v-if="previewAvatarUrl"
        :src="previewAvatarUrl"
        alt="头像预览"
        width="110"
        height="110"
        @error="avatarFailed = true"
      />
      <span v-else class="profile-preview-avatar-fallback" role="img" aria-label="头像预览占位符">
        {{ previewInitial }}
      </span>
      <h2 id="profile-preview-title">{{ form.displayName || DEFAULT_SITE_PROFILE.displayName }}</h2>
      <p v-if="(form.slogan || '').trim()" class="profile-preview-slogan">{{ form.slogan }}</p>
      <p class="profile-preview-bio">{{ form.bio || '暂未填写个人简介。' }}</p>
      <div class="preview-lines">
        <span>Email · {{ form.email || '未填写' }}</span>
        <span>位置 · {{ form.location || '未填写' }}</span>
        <span>写作始于 · {{ form.blogSince || '未填写' }}</span>
      </div>
      <nav v-if="form.githubUrl || form.twitterUrl || form.rssUrl" class="profile-preview-links" aria-label="社交链接预览">
        <a v-if="form.githubUrl" :href="form.githubUrl" target="_blank" rel="noreferrer">GitHub</a>
        <a v-if="form.twitterUrl" :href="form.twitterUrl" target="_blank" rel="noreferrer">Twitter</a>
        <a v-if="form.rssUrl" :href="form.rssUrl" target="_blank" rel="noreferrer">RSS</a>
      </nav>
    </section>
  </div>
</template>
