import type { RouteRecordRaw } from 'vue-router'
import HomeView from '@/views/HomeView.vue'

/** 로그인 후 첫 화면(내 대시보드). */
const routes: RouteRecordRaw[] = [
  { path: '/', name: 'home', component: HomeView, meta: { title: '홈' } },
]

export default routes
