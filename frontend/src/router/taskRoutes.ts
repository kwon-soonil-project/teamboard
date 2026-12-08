import type { RouteRecordRaw } from 'vue-router'

/** 작업·간트 화면 라우트. 프로젝트 작업공간 레이아웃이 생기면 그 아래 children으로 옮깁니다. */
export const taskRoutes: RouteRecordRaw[] = [
  {
    path: '/projects/:projectId(\\d+)/tasks',
    name: 'project-tasks',
    component: () => import('@/views/project/TaskListView.vue'),
  },
  {
    path: '/projects/:projectId(\\d+)/gantt',
    name: 'project-gantt',
    component: () => import('@/views/project/GanttView.vue'),
  },
]
