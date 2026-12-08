import { describe, it, expect, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import type { Dashboard } from '@/api/dashboard'

const dashboard: Dashboard = {
  today: '2026-12-09',
  weekStart: '2026-12-07',
  weekEnd: '2026-12-13',
  progress: {
    total: 6,
    done: 1,
    percent: 17,
    byStatus: { TODO: 4, IN_PROGRESS: 1, REVIEW: 0, DONE: 1 },
  },
  dueThisWeek: {
    total: 2,
    items: [
      {
        id: 1,
        title: '로그인 API',
        status: 'TODO',
        priority: 'HIGH',
        dueDate: '2026-12-10',
        assignees: [{ userId: 1, name: '김민수', profileImageUrl: null }],
      },
    ],
  },
  overdue: {
    total: 1,
    items: [
      {
        id: 2,
        title: '요구사항 정리',
        status: 'TODO',
        priority: 'MEDIUM',
        dueDate: '2026-12-06',
        assignees: [],
      },
    ],
  },
  members: [
    {
      userId: 1,
      name: '김민수',
      accountType: 'HUMAN',
      role: 'MANAGER',
      todo: 1,
      inProgress: 1,
      review: 0,
      done: 1,
      open: 2,
      overdue: 0,
    },
    {
      userId: 5,
      name: '문서 도우미',
      accountType: 'AGENT',
      role: 'EDITOR',
      todo: 0,
      inProgress: 0,
      review: 0,
      done: 0,
      open: 0,
      overdue: 0,
    },
  ],
  unassignedOpenTasks: 2,
  nextMilestone: null,
  recentDocuments: [
    {
      id: 9,
      title: '기획서',
      category: 'PLAN',
      lastEditorId: 1,
      lastEditorName: '김민수',
      updatedAt: '2026-12-09T09:30:00',
    },
  ],
  upcomingMeetings: [],
}

const { getDashboard } = vi.hoisted(() => ({
  getDashboard: vi.fn<(projectId: number) => Promise<Dashboard>>(),
}))

vi.mock('@/api/activities', () => ({
  fetchProjectActivities: vi.fn<() => Promise<unknown>>().mockResolvedValue({
    items: [
      {
        id: 1,
        projectId: 7,
        projectName: null,
        action: 'TASK_CREATED',
        targetType: 'TASK',
        targetId: 1,
        targetTitle: '로그인 API',
        detail: null,
        summary: '작업을 만들었습니다',
        actor: { id: 1, name: '김민수', accountType: 'HUMAN' },
        occurredAt: '2026-12-09T09:00:00',
        replacedId: null,
      },
    ],
    nextCursor: null,
  }),
  activityLink: () => null,
}))
vi.mock('@/api/dashboard', () => ({ dashboardApi: { get: getDashboard } }))
vi.mock('@/realtime/useProjectSocket', () => ({
  useProjectSocket: () => ({ on: vi.fn<() => void>(), onReconnect: vi.fn<() => void>() }),
}))
vi.mock('@/stores/workspace', () => ({
  useWorkspaceStore: () => ({
    currentProject: {
      id: 7,
      name: '팀보드',
      description: null,
      status: 'IN_PROGRESS',
      myRole: 'EDITOR',
      startDate: null,
      endDate: null,
    },
  }),
}))
vi.mock('@/api/http', () => ({ http: {} }))
vi.mock('vue-router', () => ({ useRoute: () => ({ params: { projectId: '7' } }) }))

import ProjectOverviewView from '@/views/projects/ProjectOverviewView.vue'

describe('ProjectOverviewView', () => {
  it('대시보드 API 값으로 진척률·마감·지연·멤버·최근 문서를 보여 준다', async () => {
    getDashboard.mockResolvedValue(dashboard)
    const wrapper = mount(ProjectOverviewView, {
      global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })
    await flushPromises()

    expect(getDashboard).toHaveBeenCalledWith(7)
    expect(wrapper.find('[data-test="progress"]').text()).toContain('작업 6개 중 1개 완료')
    expect(wrapper.find('[data-test="due-count"]').text()).toBe('2')
    expect(wrapper.find('[data-test="overdue-count"]').text()).toBe('1')
    expect(wrapper.find('[data-test="due-list"]').text()).toContain('로그인 API')
    expect(wrapper.find('[data-test="overdue-list"]').text()).toContain('3일')
    expect(wrapper.find('[data-test="members"]').text()).toContain('AI')
    expect(wrapper.find('[data-test="recent-docs"]').text()).toContain('기획서')
    expect(wrapper.text()).toContain('2주 안에 잡힌 회의가 없어요')
    expect(wrapper.find('[data-test="recent-activity"]').text()).toContain('작업을 만들었습니다')
  })
})
