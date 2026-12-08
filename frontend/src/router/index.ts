import { createRouter, createWebHistory } from 'vue-router'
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

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · TeamBoard` : 'TeamBoard'
})

export default router
