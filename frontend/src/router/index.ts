import { createRouter, createWebHistory } from 'vue-router'

import { DEFAULT_SITE_PROFILE } from '@/config/site'
import { useAuthStore } from '@/stores/auth'

const PublicLayout = () => import('@/layouts/PublicLayout.vue')
const AdminLayout = () => import('@/layouts/AdminLayout.vue')
const HomeView = () => import('@/views/HomeView.vue')
const PostDetailView = () => import('@/views/PostDetailView.vue')
const SeriesView = () => import('@/views/SeriesView.vue')
const SeriesDetailView = () => import('@/views/SeriesDetailView.vue')
const ExploreView = () => import('@/views/ExploreView.vue')
const ProjectsView = () => import('@/views/ProjectsView.vue')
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
      component: PublicLayout,
      children: [
        {
          path: '',
          name: 'home',
          component: HomeView,
        },
        {
          path: 'archive',
          name: 'archive',
          redirect: (to) => ({
            name: 'home',
            query: { ...to.query, view: 'timeline' },
          }),
        },
        {
          path: 'posts/:slug',
          name: 'post-detail',
          component: PostDetailView,
        },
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
          path: 'projects',
          name: 'projects',
          component: ProjectsView,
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
          path: 'tags',
          name: 'tags',
          redirect: (to) => ({
            name: 'explore',
            query: { ...to.query, type: 'tag' },
          }),
        },
        {
          path: 'about',
          name: 'about',
          component: AboutView,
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
          props: { type: 'categories' },
          meta: { title: '分类管理' },
        },
        {
          path: 'tags',
          name: 'admin-tags',
          component: AdminTaxonomyView,
          props: { type: 'tags' },
          meta: { title: '标签管理' },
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
