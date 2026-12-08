import type { Assignee, Task, TaskPriority } from '@/api/tasks'

/** 이름이 아직 없으면(가입 직후 등) '#id' 로 보여 줍니다. */
export const assigneeName = (a: Assignee) => a.name ?? `#${a.userId}`

/** 카드처럼 좁은 곳: "김민지" / "김민지 외 1명" */
export function assigneeShort(list: Assignee[]): string {
  if (!list.length) return '미배정'
  const first = assigneeName(list[0]!)
  return list.length === 1 ? first : `${first} 외 ${list.length - 1}명`
}

/** 목록·툴팁처럼 넓은 곳: "김민지, 홍길동" */
export function assigneeFull(list: Assignee[]): string {
  return list.length ? list.map(assigneeName).join(', ') : '미배정'
}

export const priorityTag: Record<TaskPriority, 'danger' | 'warning' | 'info'> = {
  URGENT: 'danger',
  HIGH: 'danger',
  MEDIUM: 'warning',
  LOW: 'info',
}

/** 오늘(브라우저 현지) 'YYYY-MM-DD' */
export function todayIso(now = new Date()): string {
  const m = String(now.getMonth() + 1).padStart(2, '0')
  const d = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${m}-${d}`
}

/** 마감이 지났거나 오늘인데 끝나지 않은 작업 */
export const isLate = (t: Pick<Task, 'status' | 'dueDate'>, today = todayIso()) =>
  t.status !== 'DONE' && !!t.dueDate && t.dueDate <= today

/** 놓을 자리의 위(above)·아래(below) 카드로 새 sortOrder 를 정합니다. */
export function sortOrderBetween(above?: { sortOrder: number }, below?: { sortOrder: number }) {
  if (above && below) return (above.sortOrder + below.sortOrder) / 2
  if (below) return below.sortOrder - 1
  if (above) return above.sortOrder + 1
  return 1
}

/** 'YYYY-MM-DD' 에 n일을 더합니다. (현지 날짜 기준) */
export function addDays(iso: string, n: number): string {
  const [y, m, d] = iso.split('-').map(Number)
  return todayIso(new Date(y!, m! - 1, d! + n))
}

export type DragMode = 'move' | 'start' | 'end'

/**
 * 간트 막대를 끈 결과. move 는 있는 날짜를 함께 옮기고, start/end 는 한쪽 끝만 늘이거나 줄입니다.
 * 시작이 마감을 넘지 않도록 막습니다. 날짜가 하나뿐인 작업을 늘이면 두 날짜가 모두 생깁니다.
 */
export function dragDates(
  task: { startDate: string | null; dueDate: string | null },
  mode: DragMode,
  delta: number,
): { startDate: string | null; dueDate: string | null } {
  const start = task.startDate ?? task.dueDate
  const end = task.dueDate ?? task.startDate
  if (!start || !end || delta === 0) return { startDate: task.startDate, dueDate: task.dueDate }
  if (mode === 'move') {
    return {
      startDate: task.startDate && addDays(task.startDate, delta),
      dueDate: task.dueDate && addDays(task.dueDate, delta),
    }
  }
  if (mode === 'start') {
    const next = addDays(start, delta)
    return { startDate: next > end ? end : next, dueDate: end }
  }
  const next = addDays(end, delta)
  return { startDate: start, dueDate: next < start ? start : next }
}
