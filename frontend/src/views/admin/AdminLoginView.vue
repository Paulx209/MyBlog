<script setup lang="ts">
import { Leaf, LoaderCircle, LockKeyhole, UserRound } from '@lucide/vue'
import { ref } from 'vue'
import { useRouter } from 'vue-router'

import { DEFAULT_SITE_PROFILE } from '@/config/site'
import { ApiError } from '@/services/api'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const username = ref('')
const password = ref('')
const errorMessage = ref('')

async function submit() {
  errorMessage.value = ''
  try {
    await auth.login(username.value.trim(), password.value)
    await router.push('/admin')
  } catch (error) {
    errorMessage.value = error instanceof ApiError ? error.message : '登录失败'
  }
}
</script>

<template>
  <main class="login-screen">
    <section class="login-panel">
      <div class="login-brand">
        <span class="brand-mark"><Leaf :size="24" aria-hidden="true" /></span>
        <span>{{ DEFAULT_SITE_PROFILE.siteName }}</span>
      </div>
      <div class="login-copy">
        <p>后台管理</p>
        <h1>记录、整理，然后发布。</h1>
      </div>

      <form class="login-form" :aria-busy="auth.loading" @submit.prevent="submit">
        <label>
          <span>用户名</span>
          <div class="field-shell">
            <UserRound :size="18" aria-hidden="true" />
            <input
              id="login-username"
              v-model="username"
              name="username"
              type="text"
              autocomplete="username"
              autocapitalize="none"
              spellcheck="false"
              required
              :disabled="auth.loading"
              :aria-describedby="errorMessage ? 'login-error' : undefined"
            />
          </div>
        </label>
        <label>
          <span>密码</span>
          <div class="field-shell">
            <LockKeyhole :size="18" aria-hidden="true" />
            <input
              id="login-password"
              v-model="password"
              name="password"
              type="password"
              autocomplete="current-password"
              enterkeyhint="go"
              required
              :disabled="auth.loading"
              :aria-describedby="errorMessage ? 'login-error' : undefined"
            />
          </div>
        </label>
        <p class="visually-hidden" role="status" aria-live="polite" aria-atomic="true">
          {{ auth.loading ? '正在登录…' : '' }}
        </p>
        <p v-if="errorMessage" id="login-error" class="form-error" role="alert">{{ errorMessage }}</p>
        <button class="primary-button" type="submit" :disabled="auth.loading" :aria-busy="auth.loading">
          <LoaderCircle v-if="auth.loading" :size="18" class="spin" aria-hidden="true" />
          <span>{{ auth.loading ? '正在登录…' : '进入管理中心' }}</span>
        </button>
      </form>
    </section>
  </main>
</template>
