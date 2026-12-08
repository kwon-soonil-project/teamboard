import { describe, it, expect, beforeEach, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { defineComponent, h } from 'vue'
import AppLayout from '@/layouts/AppLayout.vue'
import { useAuthStore } from '@/stores/auth'
import projectRoutes from '@/router/routes/projects'
import teamRoutes from '@/router/routes/teams'
import { RouterView } from 'vue-router'

// 팀·프로젝트 API는 예시 데이터로 바꿔 둡니다.
vi.mock('@/api/teams', () => ({
  teamsApi: {
    list: async () => [
      { id: 1, name: '캡스톤 디자인 3조', myRole: 'OWNER' },
      { id: 2, name: '사이드 프로젝트', myRole: 'MEMBER' },
    ],
    members: async () => [],
  },
  invitationsApi: {},
}))
vi.mock('@/api/projects', async (orig) => ({
  ...(await orig<typeof import('@/api/projects')>()),
  projectsApi: {
    listInTeam: async (teamId: number) =>
      teamId === 1 ? [{ id: 1, teamId: 1, name: '스마트 출석 앱', myRole: 'EDITOR' }] : [],
    get: async (id: number) => ({ id, teamId: 1, name: '스마트 출석 앱', myRole: 'EDITOR' }),
    members: async () => [],
  },
}))

const Root = defineComponent({
  render: () => h(AppLayout, null, { default: () => h(RouterView) }),
})

async function mountAt(path: string) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/', component: { template: '<div />' } }, ...teamRoutes, ...projectRoutes],
  })
  router.push(path)
  await router.isReady()
  const wrapper = mount(Root, { global: { plugins: [router] } })
  await flushPromises()
  return wrapper
}

describe('AppLayout', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    useAuthStore().accessToken = 'test-token'
  })

  it('프로젝트 화면에서는 팀·프로젝트 이름과 사이드 메뉴를 보여 준다', async () => {
    const wrapper = await mountAt('/projects/1/docs')

    expect(wrapper.find('[data-test="team-switcher"]').text()).toContain('캡스톤 디자인 3조')
    expect(wrapper.find('[data-test="project-switcher"]').text()).toContain('스마트 출석 앱')
    const menu = wrapper.find('.project-sidebar').text()
    for (const label of ['개요', '문서', '작업', '일정', '활동', '설정']) {
      expect(menu).toContain(label)
    }
  })

  it('팀 화면에서는 사이드 메뉴 없이 팀만 선택된다', async () => {
    const wrapper = await mountAt('/teams/2')

    expect(wrapper.find('[data-test="team-switcher"]').text()).toContain('사이드 프로젝트')
    expect(wrapper.find('[data-test="project-switcher"]').text()).toContain('프로젝트 선택')
    expect(wrapper.find('.project-sidebar').exists()).toBe(false)
  })
})
