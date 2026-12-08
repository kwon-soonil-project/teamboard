import type { RouteRecordRaw } from 'vue-router'
import ProjectLayout from '@/layouts/ProjectLayout.vue'

/**
 * 프로젝트 작업공간. ProjectLayout 이 왼쪽 사이드 메뉴를 그리고,
 * 아래 children 이 오른쪽 본문에 들어갑니다.
 * 사이드 메뉴 항목은 components/layout/ProjectSidebar.vue 에 있습니다.
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/projects/:projectId',
    component: ProjectLayout,
    children: [
      // 개요·설정 (팀·프로젝트·권한 기능 담당)
      {
        path: '',
        name: 'project-overview',
        component: () => import('@/views/projects/ProjectOverviewView.vue'),
        meta: { title: '개요' },
      },
      {
        path: 'settings',
        name: 'project-settings',
        component: () => import('@/views/projects/ProjectSettingsView.vue'),
        meta: { title: '프로젝트 설정' },
      },
      // 문서 (문서 기능 담당)
      {
        path: 'docs',
        name: 'doc-list',
        component: () => import('@/views/docs/DocListView.vue'),
        meta: { title: '문서' },
      },
      {
        path: 'docs/:docId',
        name: 'doc-edit',
        component: () => import('@/views/docs/DocEditView.vue'),
        meta: { title: '문서' },
      },
      {
        path: 'docs/:docId/history',
        name: 'doc-history',
        component: () => import('@/views/docs/DocHistoryView.vue'),
        meta: { title: '문서 버전' },
      },
      // 작업·간트 (작업 기능 담당)
      {
        path: 'tasks',
        name: 'task-board',
        component: () => import('@/views/tasks/TaskBoardView.vue'),
        meta: { title: '작업' },
      },
      // 일정: 캘린더·간트·마일스톤·회의 (작업·간트, 회의 기능 담당)
      {
        path: 'schedule',
        name: 'schedule',
        component: () => import('@/views/schedule/ScheduleView.vue'),
        meta: { title: '일정' },
      },
      // 회의 (회의 기능 담당)
      {
        path: 'meetings',
        name: 'meetings',
        component: () => import('@/views/meetings/MeetingsView.vue'),
        meta: { title: '회의' },
      },
      // 활동 피드 (실시간·알림 기능 담당)
      {
        path: 'activity',
        name: 'project-activity',
        component: () => import('@/views/activity/ActivityView.vue'),
        meta: { title: '활동' },
      },
    ],
  },
]

export default routes
