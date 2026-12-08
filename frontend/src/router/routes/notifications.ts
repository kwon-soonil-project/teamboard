import type { RouteRecordRaw } from 'vue-router'

/** 알림함. (실시간·알림 기능 담당) 상단바 종 아이콘에서 들어옵니다. */
const routes: RouteRecordRaw[] = [
  {
    path: '/notifications',
    name: 'notifications',
    component: () => import('@/views/notifications/NotificationsView.vue'),
    meta: { title: '알림' },
  },
]

export default routes
