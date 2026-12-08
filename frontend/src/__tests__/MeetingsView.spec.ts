import { describe, it, expect, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import type { MeetingOccurrence } from '@/api/meetings'

const { listMeetings } = vi.hoisted(() => ({
  listMeetings: vi.fn<() => Promise<MeetingOccurrence[]>>().mockResolvedValue([
    {
      meetingId: 1,
      projectId: 7,
      originalStartAt: '2026-12-08T10:00:00',
      startAt: '2026-12-08T10:00:00',
      endAt: '2026-12-08T11:00:00',
      title: '주간 회의',
      location: '회의실 A',
      meetingUrl: null,
      recurring: true,
      modified: false,
      cancelled: false,
      minutesDocumentId: null,
      myResponse: 'PENDING',
      version: 0,
    },
  ]),
}))

vi.mock('@/api/meetings', () => ({ listMeetings }))
vi.mock('@/api/http', () => ({ errorMessage: (_e: unknown, fallback: string) => fallback }))
vi.mock('vue-router', () => ({ useRoute: () => ({ params: { projectId: '7' } }) }))

import MeetingsView from '@/views/meetings/MeetingsView.vue'

describe('MeetingsView', () => {
  it('선택한 달의 회차를 불러와 보여 준다', async () => {
    const wrapper = mount(MeetingsView)
    await flushPromises()

    expect(listMeetings).toHaveBeenCalledWith(
      7,
      expect.stringMatching(/-01T00:00:00$/),
      expect.any(String),
    )
    expect(wrapper.text()).toContain('주간 회의')
    expect(wrapper.text()).toContain('회의실 A')
  })
})
