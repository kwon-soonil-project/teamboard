import type { RouteRecordRaw } from 'vue-router'

/** 로그인 전 화면. (로그인 기능 담당) */
const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/auth/LoginView.vue'),
    meta: { layout: 'auth', title: '로그인', public: true, guestOnly: true },
  },
  {
    path: '/signup',
    name: 'signup',
    component: () => import('@/views/auth/SignupView.vue'),
    meta: { layout: 'auth', title: '회원가입', public: true, guestOnly: true },
  },
  {
    path: '/invite/:token',
    name: 'invite-accept',
    component: () => import('@/views/auth/InviteAcceptView.vue'),
    meta: { layout: 'auth', title: '초대 수락', public: true },
  },
]

export default routes
