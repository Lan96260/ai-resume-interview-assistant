import { createRouter, createWebHashHistory } from 'vue-router'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    {
      path: '/',
      redirect: '/login'
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
      meta: { title: '登录' }
    },
    {
      path: '/forum',
      name: 'forum',
      component: () => import('@/views/ForumView.vue'),
      meta: { title: '应用主控台' }
    },
    {
      path: '/rooms/:token',
      name: 'room',
      component: () => import('@/views/RoomView.vue'),
      meta: { title: '模拟面试' }
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/forum'
    }
  ]
})

router.beforeEach((to, _from, next) => {
  const title = to.meta.title as string | undefined
  if (title) document.title = `${title} · 兼程 AI`
  next()
})

export default router