import { describe, expect, it } from 'vitest'
import {
  addDays,
  assigneeFull,
  assigneeShort,
  dragDates,
  isLate,
  sortOrderBetween,
  todayIso,
} from '@/utils/taskFormat'

const a = (userId: number, name: string | null) => ({ userId, name, profileImageUrl: null })

describe('taskFormat', () => {
  it('담당자 이름을 줄여 보여 준다 (이름이 없으면 #id)', () => {
    expect(assigneeShort([])).toBe('미배정')
    expect(assigneeShort([a(1, '김민지'), a(2, '홍길동')])).toBe('김민지 외 1명')
    expect(assigneeFull([a(1, '김민지'), a(7, null)])).toBe('김민지, #7')
  })

  it('끌어다 놓을 자리의 sortOrder 를 위·아래 카드 사이로 정한다', () => {
    expect(sortOrderBetween({ sortOrder: 1 }, { sortOrder: 2 })).toBe(1.5)
    expect(sortOrderBetween(undefined, { sortOrder: 2 })).toBe(1)
    expect(sortOrderBetween({ sortOrder: 2 })).toBe(3)
    expect(sortOrderBetween()).toBe(1)
  })

  it('끝나지 않았고 마감이 오늘 이전이면 늦은 작업', () => {
    expect(isLate({ status: 'TODO', dueDate: '2026-12-08' }, '2026-12-08')).toBe(true)
    expect(isLate({ status: 'DONE', dueDate: '2026-12-01' }, '2026-12-08')).toBe(false)
    expect(isLate({ status: 'TODO', dueDate: null }, '2026-12-08')).toBe(false)
    expect(todayIso(new Date(2026, 0, 5))).toBe('2026-01-05')
  })
  it('간트 막대 끌기: 옮기기·늘이기·줄이기', () => {
    expect(addDays('2026-12-30', 3)).toBe('2027-01-02')
    const t = { startDate: '2026-12-01', dueDate: '2026-12-05' }
    expect(dragDates(t, 'move', 2)).toEqual({ startDate: '2026-12-03', dueDate: '2026-12-07' })
    expect(dragDates(t, 'end', -10)).toEqual({ startDate: '2026-12-01', dueDate: '2026-12-01' })
    expect(dragDates(t, 'start', 2)).toEqual({ startDate: '2026-12-03', dueDate: '2026-12-05' })
    expect(dragDates({ startDate: null, dueDate: '2026-12-05' }, 'move', 1)).toEqual({
      startDate: null,
      dueDate: '2026-12-06',
    })
    expect(dragDates({ startDate: null, dueDate: '2026-12-05' }, 'end', 2)).toEqual({
      startDate: '2026-12-05',
      dueDate: '2026-12-07',
    })
  })
})
