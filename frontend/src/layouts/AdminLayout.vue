<script setup lang="ts">
import {
  BookOpen,
  Feather,
  FilePlus2,
  FilePenLine,
  FolderOpen,
  Gauge,
  Leaf,
  LibraryBig,
  LogOut,
  MessageCircle,
  MessagesSquare,
  Users,
} from '@lucide/vue'
import { computed } from 'vue'
import { RouterLink, RouterView, useRouter } from 'vue-router'

import { DEFAULT_SITE_PROFILE } from '@/config/site'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()

const navGroups = [
  {
    title: '',
    items: [
      { label: '仪表盘', to: '/admin', icon: Gauge },
      { label: '访客分析', to: '/admin/visitors', icon: Users },
    ],
  },
  {
    title: '内容管理',
    items: [
      { label: '写文章', to: '/admin/posts/new', icon: FilePlus2 },
      { label: '写小记', to: '/notes/write', icon: Feather },
      { label: '文章管理', to: '/admin/posts', icon: FilePenLine },
      { label: '专栏管理', to: '/admin/series', icon: LibraryBig },
      { label: '分类管理', to: '/admin/categories', icon: FolderOpen },
      { label: '评论管理', to: '/admin/comments', icon: MessageCircle },
      { label: '消息中心', to: '/admin/messages', icon: MessagesSquare },
    ],
  },
  {
    title: '站点管理',
    items: [{ label: '站点资料', to: '/admin/profile', icon: BookOpen }],
  },
]

const siteName = DEFAULT_SITE_PROFILE.siteName
const currentYear = new Date().getFullYear()
const displayName = computed(() => auth.user?.displayName || auth.user?.username || DEFAULT_SITE_PROFILE.displayName)

async function logout() {
  await auth.logout()
  router.push('/admin/login')
}
</script>

<template>
  <div class="admin-shell">
    <aside class="admin-sidebar">
      <RouterLink class="admin-brand" to="/admin" :aria-label="`${siteName} 后台`">
        <span class="brand-mark"><Leaf :size="23" /></span>
        <span>{{ siteName }}</span>
      </RouterLink>

      <nav class="admin-nav" aria-label="后台导航">
        <section v-for="group in navGroups" :key="group.title || 'primary'" class="nav-group">
          <p v-if="group.title" class="nav-group-title">{{ group.title }}</p>
          <RouterLink
            v-for="item in group.items"
            :key="item.label"
            class="nav-link"
            :to="item.to"
            :aria-label="item.label"
            :title="item.label"
          >
            <component :is="item.icon" :size="18" aria-hidden="true" />
            <span>{{ item.label }}</span>
          </RouterLink>
        </section>
      </nav>

      <div class="sidebar-account">
        <div class="avatar-chip">
          <img :src="DEFAULT_SITE_PROFILE.avatarUrl" :alt="displayName" width="44" height="44" decoding="async" />
        </div>
        <div>
          <strong>{{ displayName }}</strong>
          <span>管理员</span>
        </div>
        <button class="icon-button" type="button" aria-label="退出登录" title="退出登录" @click="logout">
          <LogOut :size="18" />
        </button>
      </div>
    </aside>

    <div class="admin-main">
      <header v-if="$route.name !== 'admin-visitors'" class="admin-topbar">
        <div class="topbar-left">
          <div>
            <h1>欢迎回来，{{ displayName }} <span>👋</span></h1>
            <p>这是您站点的管理中心，今日又是充实的一天呢。</p>
          </div>
        </div>
      </header>

      <main class="admin-content">
        <RouterView />
      </main>

      <footer class="admin-footer">
        <span>© {{ currentYear }} {{ siteName }}</span>
      </footer>
    </div>
  </div>
</template>
