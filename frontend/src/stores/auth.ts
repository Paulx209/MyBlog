import { defineStore } from 'pinia'

import { api, type UserResponse } from '@/services/api'

const SESSION_CHECK_TTL_MS = 30_000
let sessionCheckPromise: Promise<void> | null = null

export const useAuthStore = defineStore('auth', {
  state: () => ({
    user: null as UserResponse | null,
    checked: false,
    loading: false,
    lastCheckedAt: 0,
  }),
  getters: {
    isAuthenticated: (state) => Boolean(state.user),
  },
  actions: {
    async checkSession(force = false) {
      const isFresh = this.checked && Date.now() - this.lastCheckedAt < SESSION_CHECK_TTL_MS
      if (!force && isFresh) {
        return
      }

      if (!sessionCheckPromise) {
        this.loading = true
        sessionCheckPromise = (async () => {
          try {
            this.user = await api.me()
          } catch {
            this.user = null
          } finally {
            this.checked = true
            this.lastCheckedAt = Date.now()
            this.loading = false
          }
        })().finally(() => {
          sessionCheckPromise = null
        })
      }

      await sessionCheckPromise
    },
    invalidateSession() {
      this.user = null
      this.checked = true
      this.lastCheckedAt = Date.now()
    },
    async login(username: string, password: string) {
      this.loading = true
      try {
        this.user = await api.login(username, password)
        this.checked = true
        this.lastCheckedAt = Date.now()
      } finally {
        this.loading = false
      }
    },
    async logout() {
      try {
        await api.logout()
      } finally {
        this.invalidateSession()
      }
    },
  },
})
