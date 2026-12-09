import { describe, it, expect, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import type { MeetingDetail, MeetingOccurrence } from '@/api/meetings'

const { push, getMeeting, createMinutes } = vi.hoisted(() => {
  const detail = (minutesDocumentId: number | null) => ({
    id: 1,
    projectId: 7,
    title: '주간 회의',
    agenda: null,
    location: null,
    meetingUrl: null,
    startAt: '2026-12-08T10:00:00',
    endAt: '2026-12-08T11:00:00',
    recurrence: { frequency: 'WEEKLY', until: '2026-12-31', rrule: 'FREQ=WEEKLY' },
    minutesDocumentId: null,
    createdBy: 1,
    version: 0,
    attendees: [],
    exceptions: [],
    occurrence: {
      originalStartAt: '2026-12-15T10:00:00',
      startAt: '2026-12-15T10:00:00',
      endAt: '2026-12-15T11:00:00',
      title: '주간 회의',
      agenda: null,
      location: null,
      meetingUrl: null,
      cancelled: false,
      modified: false,
      minutesDocumentId,
    },
  })
  return {
    push: vi.fn<(path: string) => void>(),
    getMeeting: vi
      .fn<() => Promise<MeetingDetail>>()
      .mockResolvedValue(detail(null) as MeetingDetail),
    createMinutes: vi
      .fn<() => Promise<MeetingDetail>>()
      .mockResolvedValue(detail(42) as MeetingDetail),
  }
})

vi.mock('@/api/meetings', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/api/meetings')>()),
  getMeeting,
  createMinutes,
}))
vi.mock('@/api/projects', () => ({
  projectsApi: { members: vi.fn<() => Promise<unknown[]>>().mockResolvedValue([]) },
}))
vi.mock('@/api/documents', () => ({
  documentApi: { list: vi.fn<() => Promise<unknown[]>>().mockResolvedValue([]) },
}))
vi.mock('@/api/http', () => ({ errorMessage: (_e: unknown, fallback: string) => fallback }))
vi.mock('vue-router', () => ({ useRouter: () => ({ push }) }))

import MeetingDetailDrawer from '@/views/meetings/MeetingDetailDrawer.vue'

describe('MeetingDetailDrawer', () => {
  it('회의록 작성은 이 회차의 회의록을 만들고 문서 화면으로 이동한다', async () => {
    const target = {
      meetingId: 1,
      originalStartAt: '2026-12-15T10:00:00',
    } as MeetingOccurrence
    const wrapper = mount(MeetingDetailDrawer, {
      props: { projectId: 7, target, modelValue: false },
      global: {
        stubs: {
          teleport: true,
          ElSelect: true,
          ElOption: true,
          RouterLink: { template: '<a><slot /></a>' },
        },
      },
    })
    await wrapper.setProps({ modelValue: true })
    await flushPromises()

    await wrapper.find('[data-test="write-minutes"]').trigger('click')
    await flushPromises()

    expect(createMinutes).toHaveBeenCalledWith(7, 1, '2026-12-15T10:00:00')
    expect(push).toHaveBeenCalledWith('/projects/7/docs/42')
  })
})

describe('recurrenceLabel', () => {
  it('반복 규칙을 문장으로 보여 준다', async () => {
    const { recurrenceLabel } = await import('@/api/meetings')
    expect(
      recurrenceLabel({
        frequency: 'WEEKLY',
        daysOfWeek: ['WEDNESDAY', 'MONDAY'],
        until: '2027-01-31',
      }),
    ).toBe('매주 월·수요일 (~2027-01-31)')
    expect(
      recurrenceLabel({ frequency: 'WEEKLY', interval: 2, daysOfWeek: ['FRIDAY'], until: '' }),
    ).toBe('2주마다 금요일')
    expect(recurrenceLabel({ frequency: 'DAILY', until: '2027-01-01' })).toBe('매일 (~2027-01-01)')
    expect(recurrenceLabel(null)).toBe('없음')
  })
})
