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
