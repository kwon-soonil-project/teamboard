import { describe, it, expect } from 'vitest'
import { mount, RouterLinkStub } from '@vue/test-utils'
import { activityLink, mergeActivity, type Activity } from '@/api/activities'
import { dayLabel, groupByDay, relativeTime } from '@/utils/activityFormat'
import ActivityList from '@/components/activity/ActivityList.vue'

function activity(over: Partial<Activity> = {}): Activity {
  return {
    id: 1,
    projectId: 7,
    projectName: null,
    action: 'TASK_CREATED',
    targetType: 'TASK',
    targetId: 3,
    targetTitle: '로그인 API',
    detail: null,
    summary: '작업을 만들었습니다',
    actor: { id: 1, name: '홍길동', accountType: 'HUMAN' },
    occurredAt: '2026-12-08T10:00:00',
    replacedId: null,
    ...over,
  }
}

describe('활동 목록 도우미', () => {
  it('실시간으로 온 활동을 맨 위에 넣고 합쳐진 이전 줄은 뺀다', () => {
    const list = [activity({ id: 2 }), activity({ id: 1 })]
    const merged = mergeActivity(list, activity({ id: 3, replacedId: 2 }))
    expect(merged.map((a) => a.id)).toEqual([3, 1])
  })

  it('대상 화면 링크를 만들고, 지워진 대상은 링크가 없다', () => {
    expect(activityLink(activity())).toBe('/projects/7/tasks?taskId=3')
    expect(activityLink(activity({ targetType: 'DOCUMENT', action: 'DOCUMENT_EDITED' }))).toBe('/projects/7/docs/3')
    expect(activityLink(activity({ action: 'TASK_DELETED' }))).toBeNull()
  })

  it('시간을 상대 표기로, 날짜를 오늘·어제로 묶는다', () => {
    const now = new Date('2026-12-08T12:00:00')
    expect(relativeTime('2026-12-08T11:59:30', now)).toBe('방금')
    expect(relativeTime('2026-12-08T11:30:00', now)).toBe('30분 전')
    expect(relativeTime('2026-12-07T09:05:00', now)).toBe('12/7 09:05')
    expect(dayLabel('2026-12-07T09:05:00', now)).toBe('어제')
    const groups = groupByDay(
      [activity({ id: 2, occurredAt: '2026-12-08T09:00:00' }), activity({ id: 1, occurredAt: '2026-12-06T09:00:00' })],
      now,
    )
    expect(groups.map((g) => g.label)).toEqual(['오늘', '12월 6일 (일)'])
  })
})

describe('ActivityList', () => {
  it('에이전트가 한 일에는 AI 배지를 단다', () => {
    const wrapper = mount(ActivityList, {
      props: {
        items: [
          activity({ id: 2, actor: { id: 9, name: '정리봇', accountType: 'AGENT' } }),
          activity({ id: 1 }),
        ],
      },
      global: { stubs: { RouterLink: RouterLinkStub } },
    })
    const rows = wrapper.findAll('[data-test="activity-item"]')
    expect(rows).toHaveLength(2)
    expect(rows[0]!.find('[data-test="ai-badge"]').exists()).toBe(true)
    expect(rows[0]!.text()).toContain('정리봇')
    expect(rows[1]!.find('[data-test="ai-badge"]').exists()).toBe(false)
  })
})
