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
})
