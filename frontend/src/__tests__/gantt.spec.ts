import { describe, expect, it } from 'vitest'
import type { Milestone, Task } from '@/api/tasks'
import { parseGanttId, toGanttItems, toIsoDate } from '@/utils/gantt'

const task = (over: Partial<Task>): Task => ({
  id: 1,
  projectId: 1,
  milestoneId: null,
  parentId: null,
  title: '작업',
  description: null,
  status: 'TODO',
  priority: 'MEDIUM',
  startDate: null,
  dueDate: null,
  progress: 0,
  sortOrder: 1,
  assigneeIds: [],
  assignees: [],
  createdBy: 1,
  version: 0,
  createdAt: '',
  updatedAt: '',
  ...over,
})

const milestone = (over: Partial<Milestone>): Milestone => ({
  id: 7,
  projectId: 1,
  name: '1차 발표',
  description: null,
  dueDate: '2026-12-20',
  status: 'OPEN',
  taskCount: 2,
  doneTaskCount: 1,
  progress: 50,
  createdBy: 1,
  version: 0,
  ...over,
})

describe('toGanttItems', () => {
  it('날짜 없는 작업은 빼고, 한쪽 날짜만 있으면 하루짜리로 그린다', () => {
    const items = toGanttItems(
      [
        task({ id: 1, startDate: '2026-12-01', dueDate: '2026-12-05', progress: 30 }),
        task({ id: 2, dueDate: '2026-12-10' }),
        task({ id: 3 }),
      ],
      [],
    )
    expect(items.map((i) => [i.id, i.start, i.end])).toEqual([
      ['t-1', '2026-12-01', '2026-12-05'],
      ['t-2', '2026-12-10', '2026-12-10'],
    ])
    expect(items[0]!.progress).toBe(30)
  })

  it('마일스톤은 마감일 하루짜리 막대로 그린다', () => {
    const [m] = toGanttItems([], [milestone({}), milestone({ id: 8, dueDate: null })])
    expect(m).toMatchObject({
      id: 'm-7',
      start: '2026-12-20',
      end: '2026-12-20',
      custom_class: 'gantt-milestone',
    })
  })
})

describe('helpers', () => {
  it('간트 id를 나눈다', () => {
    expect(parseGanttId('t-12')).toEqual({ kind: 'task', id: 12 })
    expect(parseGanttId('m-3')).toEqual({ kind: 'milestone', id: 3 })
  })

  it('현지 날짜를 YYYY-MM-DD로 바꾼다', () => {
    expect(toIsoDate(new Date(2026, 0, 5))).toBe('2026-01-05')
  })
})
