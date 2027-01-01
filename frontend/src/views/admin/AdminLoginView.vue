<script setup lang="ts">
import { ArrowLeft, LoaderCircle } from '@lucide/vue'
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { usePublicTheme } from '@/composables/usePublicTheme'
import { ApiError } from '@/services/api'
import { useAuthStore } from '@/stores/auth'
import '@/styles/journal.css'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const { themeMode } = usePublicTheme()
const fromNotes = computed(() => route.query.redirect === '/notes/write')
const username = ref('')
const password = ref('')
const errorMessage = ref('')

async function submit() {
  errorMessage.value = ''
  try {
    await auth.login(username.value.trim(), password.value)
    const redirect = route.query.redirect
    const target = typeof redirect === 'string' && redirect.startsWith('/') && !redirect.startsWith('//')
      ? router.resolve(redirect) : null
    await router.replace(target?.meta.requiresAuth ? target.fullPath : '/admin')
  } catch (error) {
    errorMessage.value = error instanceof ApiError ? error.message : '登录失败'
  }
}
</script>

<template>
  <main class="journal-root login-screen" :data-mode="themeMode">
    <form class="login-form" :aria-busy="auth.loading" @submit.prevent="submit">
      <header>
        <RouterLink
          :to="fromNotes ? '/notes' : '/'"
          :aria-label="fromNotes ? '返回小记' : '返回首页'"
          :title="fromNotes ? '返回小记' : '返回首页'"
        >
          <ArrowLeft :size="19" :stroke-width="1.6" aria-hidden="true" />
        </RouterLink>
        <h1>作者登录</h1>
      </header>
      <label>
        <span>用户名</span>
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
      </label>
      <label>
        <span>密码</span>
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
      </label>
      <p class="visually-hidden" role="status" aria-live="polite" aria-atomic="true">
        {{ auth.loading ? '正在登录…' : '' }}
      </p>
      <p v-if="errorMessage" id="login-error" role="alert">{{ errorMessage }}</p>
      <button type="submit" :disabled="auth.loading" :aria-busy="auth.loading">
        <LoaderCircle v-if="auth.loading" :size="18" class="spin" aria-hidden="true" />
        {{ auth.loading ? '正在登录…' : '登录' }}
      </button>
    </form>
  </main>
</template>

<style scoped>
.login-screen {
  display: grid;
  place-items: center;
  padding: 32px 26px max(32px, 12svh);
}
.login-form {
  width: min(100%, 340px);
  min-width: 0;
}
header {
  display: flex;
  align-items: center;
  margin-bottom: 28px;
}
header a {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  margin-left: -56px;
  margin-right: 12px;
  color: var(--soft);
}
h1 {
  color: var(--fg);
  font: 650 30px/1.35 'Noto Serif SC', 'Songti SC', serif;
}
label {
  display: grid;
  grid-template-columns: 5em minmax(0, 1fr);
  align-items: center;
  color: var(--text);
  font-size: 15px;
  border-bottom: 1px solid var(--line);
  cursor: text;
}
label + label { margin-top: 16px; }
label:focus-within {
  color: var(--accent);
  border-color: currentColor;
  box-shadow: 0 1px currentColor;
}
.login-form input {
  min-width: 0;
  height: 48px;
  padding: 0;
  border: 0;
  outline: none;
  background: transparent;
  color: var(--fg);
  font-size: 16px;
}
[role=alert] {
  margin-top: 16px;
  color: #a23926;
  font-size: 14px;
  overflow-wrap: anywhere;
}
[data-mode=dark] [role=alert] { color: #ffad99; }
.login-form button {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  width: 100%;
  min-height: 46px;
  margin-top: 36px;
  border-radius: 5px;
  background: var(--fg);
  color: var(--bg);
  font-weight: 600;
}
.login-form button:enabled:hover { background: var(--plate); color: var(--bg); }
.login-form button:disabled { cursor: wait; }
@media (max-width: 480px) {
  header a { margin-left: -12px; margin-right: 4px; }
  h1 { font-size: 26px; }
}
</style>
