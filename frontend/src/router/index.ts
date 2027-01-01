import { createRouter, createWebHistory } from 'vue-router'

import { DEFAULT_SITE_PROFILE } from '@/config/site'
import { useAuthStore } from '@/stores/auth'

const JournalLayout = () => import('@/layouts/JournalLayout.vue')
const PublicLayout = () => import('@/layouts/PublicLayout.vue')
const AdminLayout = () => import('@/layouts/AdminLayout.vue')
const HomeView = () => import('@/views/HomeView.vue')
const NotesView = () => import('@/views/NotesView.vue')
const PostDetailView = () => import('@/views/PostDetailView.vue')
const SeriesView = () => import('@/views/SeriesView.vue')
const SeriesDetailView = () => import('@/views/SeriesDetailView.vue')
const ExploreView = () => import('@/views/ExploreView.vue')
const AboutView = () => import('@/views/AboutView.vue')
const NotFoundView = () => import('@/views/NotFoundView.vue')
const AdminLoginView = () => import('@/views/admin/AdminLoginView.vue')
const AdminDashboardView = () => import('@/views/admin/AdminDashboardView.vue')
const AdminPostsView = () => import('@/views/admin/AdminPostsView.vue')
const AdminPostEditorView = () => import('@/views/admin/AdminPostEditorView.vue')
const AdminSeriesView = () => import('@/views/admin/AdminSeriesView.vue')
const AdminTaxonomyView = () => import('@/views/admin/AdminTaxonomyView.vue')
const AdminCommentsView = () => import('@/views/admin/AdminCommentsView.vue')
const AdminMessagesView = () => import('@/views/admin/AdminMessagesView.vue')
const AdminProfileView = () => import('@/views/admin/AdminProfileView.vue')
const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: JournalLayout,
      children: [
        {
          path: '',
          name: 'home',
          component: HomeView,
        },
        {
          path: 'archive',
          name: 'archive',
          component: HomeView,
        },
        {
          path: 'notes',
          name: 'notes',
          component: NotesView,
        },
        {
          path: 'notes/write',
          name: 'write-note',
          component: NotesView,
          meta: { requiresAuth: true },
        },
        {
          path: 'posts/:slug',
          name: 'post-detail',
          component: PostDetailView,
        },
        {
          path: 'books',
          name: 'books',
          component: () => import('@/views/BooksView.vue'),
        },
        {
          path: 'about',
          name: 'about',
          component: AboutView,
        },
      ],
    },
    {
      path: '/',
      component: PublicLayout,
      children: [
        {
          path: 'series',
          name: 'series',
          component: SeriesView,
        },
        {
          path: 'series/:slug',
          name: 'series-detail',
          component: SeriesDetailView,
        },
        {
          path: 'explore',
          name: 'explore',
          component: ExploreView,
        },
        {
          path: 'categories',
          name: 'categories',
          redirect: (to) => ({
            name: 'explore',
            query: { ...to.query, type: 'category' },
          }),
        },
        {
          path: ':pathMatch(.*)*',
          name: 'not-found',
          component: NotFoundView,
        },
      ],
    },
    {
      path: '/admin/login',
      name: 'admin-login',
      component: AdminLoginView,
      meta: { guestOnly: true, title: '后台登录' },
    },
    {
      path: '/admin',
      component: AdminLayout,
      meta: { requiresAuth: true },
      children: [
        {
          path: '',
          name: 'admin-dashboard',
          component: AdminDashboardView,
          meta: { title: '仪表盘' },
        },
        {
          path: 'visitors',
          name: 'admin-visitors',
          component: () => import('@/views/admin/AdminVisitorsView.vue'),
          meta: { title: '访客分析' },
        },
        {
          path: 'posts',
          name: 'admin-posts',
          component: AdminPostsView,
          meta: { title: '文章管理' },
        },
        {
          path: 'posts/new',
          name: 'admin-post-new',
          component: AdminPostEditorView,
          meta: { title: '写文章' },
        },
        {
          path: 'posts/:id/edit',
          name: 'admin-post-edit',
          component: AdminPostEditorView,
          meta: { title: '编辑文章' },
        },
        {
          path: 'series',
          name: 'admin-series',
          component: AdminSeriesView,
          meta: { title: '专栏管理' },
        },
        {
          path: 'categories',
          name: 'admin-categories',
          component: AdminTaxonomyView,
          meta: { title: '分类管理' },
        },
        {
          path: 'comments',
          name: 'admin-comments',
          component: AdminCommentsView,
          meta: { title: '评论管理' },
        },
        {
          path: 'messages',
          name: 'admin-messages',
          component: AdminMessagesView,
          meta: { title: '消息中心' },
        },
        {
          path: 'profile',
          name: 'admin-profile',
          component: AdminProfileView,
          meta: { title: '站点资料' },
        },
      ],
    },
  ],
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) {
      return savedPosition
    }
    // Article anchors are resolved once the asynchronous Markdown is ready.
    if (to.hash && to.name === 'post-detail') return false
    if (to.hash) {
      return { el: to.hash, top: 110 }
    }
    if (to.path === from.path) {
      return false
    }
    return { left: 0, top: 0 }
  },
})

router.beforeEach(async (to) => {
  if (!to.meta.requiresAuth && !to.meta.guestOnly) {
    return true
  }

  const auth = useAuthStore()
  await auth.checkSession()

  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'admin-login', query: { redirect: to.fullPath } }
  }

  if (to.meta.guestOnly && auth.isAuthenticated) {
    return { name: 'admin-dashboard' }
  }

  return true
})

router.afterEach((to) => {
  if (!to.path.startsWith('/admin')) {
    return
  }
  const pageTitle = typeof to.meta.title === 'string' ? to.meta.title : '管理后台'
  document.title = `${pageTitle} - ${DEFAULT_SITE_PROFILE.siteName}`
  document.documentElement.dataset.publicTheme = 'light'
  document.documentElement.style.colorScheme = 'light'
  document.querySelector<HTMLMetaElement>('#public-theme-color')?.setAttribute('content', '#f6f7f4')
})

export default router
