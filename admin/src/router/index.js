import { createRouter, createWebHistory } from 'vue-router'
import { setOnUnauthorized, tokenStore } from '@/api/http'
import AdminLayout from '@/layout/AdminLayout.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue'), meta: { public: true } },
    {
      path: '/',
      component: AdminLayout,
      children: [
        { path: '', name: 'overview', component: () => import('@/views/OverviewView.vue') },
        { path: 'models', name: 'models', component: () => import('@/views/ModelConfigView.vue') },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.beforeEach((to) => {
  if (!to.meta.public && !tokenStore.get()) return { name: 'login' }
})
setOnUnauthorized(() => router.replace({ name: 'login' }))

export default router
