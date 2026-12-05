import { createRouter, createWebHistory } from 'vue-router'
import { tokens } from '@/api/tokens'
import { setOnAuthExpired } from '@/api/http'

/** 换页时等旧页面淡出（App.vue 的 after-leave）再滚到顶部，免得看到旧页面先跳一下 */
let pendingScroll = null
export function flushPageScroll() {
  pendingScroll?.()
  pendingScroll = null
}

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior(to, from, saved) {
    if (to.name === from.name) return false // 只改了查询参数（筛选、翻月）：不动
    const target = saved ?? { top: 0 }
    if (!from.matched.length) return target // 首次进入，没有旧页面
    return new Promise((resolve) => {
      pendingScroll = () => resolve(target)
      setTimeout(flushPageScroll, 400) // 兜底：没有触发淡出时也要滚
    })
  },
  routes: [
    { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue'), meta: { public: true } },
    { path: '/', name: 'home', component: () => import('@/views/HomeView.vue') },
    { path: '/bills', name: 'bills', component: () => import('@/views/BillsView.vue') },
    { path: '/stats', name: 'stats', component: () => import('@/views/StatsView.vue') },
    { path: '/categories', name: 'categories', component: () => import('@/views/CategoriesView.vue') },
    { path: '/profile', name: 'profile', component: () => import('@/views/ProfileView.vue') },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

// 路由守卫：没登录只能去登录页
router.beforeEach((to) => {
  const loggedIn = !!tokens.value
  if (!to.meta.public && !loggedIn) return { name: 'login', query: { redirect: to.fullPath } }
  if (to.name === 'login' && loggedIn) return { name: 'home' }
})

setOnAuthExpired(() => {
  const current = router.currentRoute.value
  if (current.name !== 'login') router.replace({ name: 'login', query: { redirect: current.fullPath } })
})

export default router
