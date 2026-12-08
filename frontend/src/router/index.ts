import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import authRoutes from './routes/auth'
import homeRoutes from './routes/home'
import teamRoutes from './routes/teams'
import projectRoutes from './routes/projects'
import notificationRoutes from './routes/notifications'

/**
 * 라우트는 기능별 파일(router/routes/*.ts)에 나눠 둡니다.
 * 새 화면은 자기 기능 파일에만 추가해 주세요.
 * 프로젝트 안 화면(문서·작업·일정·활동)은 routes/projects.ts 의 children 입니다.
 */
const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    ...authRoutes,
    ...homeRoutes,
    ...teamRoutes,
    ...projectRoutes,
    ...notificationRoutes,
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('@/views/NotFoundView.vue'),
      meta: { title: '페이지를 찾을 수 없음', public: true },
    },
  ],
})

/**
 * 백엔드 없이 화면만 다듬을 때 로그인 확인을 건너뜁니다. (개발 서버에서만)
 * frontend/.env.development.local 에 VITE_DEV_SKIP_AUTH=true 를 넣으면 켜집니다.
 */
const skipAuth = import.meta.env.DEV && import.meta.env.VITE_DEV_SKIP_AUTH === 'true'

// 로그인 확인: 첫 진입 때 쿠키로 로그인 상태를 되살리고, 필요한 화면이면 로그인으로 보냅니다.
router.beforeEach(async (to) => {
  if (skipAuth) return
  const auth = useAuthStore()
  await auth.restore()
  if (!to.meta.public && !auth.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.meta.guestOnly && auth.isLoggedIn) {
    return { name: 'home' }
  }
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · TeamBoard` : 'TeamBoard'
})

export default router
