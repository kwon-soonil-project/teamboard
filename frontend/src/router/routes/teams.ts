import type { RouteRecordRaw } from 'vue-router'

/** 팀 화면. (팀·프로젝트·권한 기능 담당) */
const routes: RouteRecordRaw[] = [
  {
    path: '/teams/:teamId',
    name: 'team-home',
    component: () => import('@/views/teams/TeamHomeView.vue'),
    meta: { title: '팀 홈' },
  },
  {
    path: '/teams/:teamId/settings',
    name: 'team-settings',
    component: () => import('@/views/teams/TeamSettingsView.vue'),
    meta: { title: '팀 설정' },
  },
]

export default routes
