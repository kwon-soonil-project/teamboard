import { describe, it, expect, vi, beforeEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import type { BackendHealth, CollabHealth } from '@/api/health'

vi.mock('@/api/health', () => ({
  fetchBackendHealth: vi
    .fn<() => Promise<BackendHealth>>()
    .mockResolvedValue({ status: 'UP', service: 'teamboard-backend', time: '' }),
  fetchCollabHealth: vi.fn<() => Promise<CollabHealth>>().mockRejectedValue(new Error('offline')),
}))

vi.mock('@/api/tasks', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/api/tasks')>()),
  taskApi: {
    myTasks: vi.fn<() => Promise<unknown[]>>().mockResolvedValue([
      { id: 1, projectId: 3, title: '로그인 화면 만들기', status: 'IN_PROGRESS', dueDate: null },
      { id: 2, projectId: 3, title: '끝난 작업', status: 'DONE', dueDate: null },
    ]),
  },
}))

vi.mock('@/api/meetings', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/api/meetings')>()),
  listMyMeetings: vi.fn<() => Promise<unknown[]>>().mockResolvedValue([
    {
      projectName: '캡스톤',
      meeting: {
        meetingId: 5,
        projectId: 3,
        originalStartAt: '2026-12-10T10:00:00',
        startAt: '2026-12-10T10:00:00',
        title: '주간 회의',
        myResponse: 'ACCEPTED',
      },
    },
  ]),
}))

import HomeView from '@/views/HomeView.vue'

describe('HomeView', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('서버 연결 상태를 보여 준다', async () => {
    const wrapper = mount(HomeView, { global: { stubs: ['RouterLink'] } })
    await flushPromises()

    expect(wrapper.text()).toContain('내 팀')
    expect(wrapper.find('[data-test="backend-status"]').text()).toBe('정상')
    expect(wrapper.find('[data-test="collab-status"]').text()).toBe('연결 안 됨')
  })

  it('내게 배정된 작업을 서버에서 받아 끝나지 않은 것만 보여 준다', async () => {
    const wrapper = mount(HomeView, {
      global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })
    await flushPromises()

    expect(wrapper.text()).toContain('로그인 화면 만들기')
    expect(wrapper.text()).toContain('진행 중')
    expect(wrapper.text()).not.toContain('끝난 작업')
  })
  it('다가오는 내 회의를 프로젝트 이름과 함께 보여 준다', async () => {
    const wrapper = mount(HomeView, {
      global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })
    await flushPromises()

    const list = wrapper.find('[data-test="my-meetings"]').text()
    expect(list).toContain('주간 회의')
    expect(list).toContain('캡스톤')
    expect(list).toContain('12-10 10:00')
    expect(list).toContain('참석')
  })
})
