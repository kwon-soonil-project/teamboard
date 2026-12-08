import type { Milestone, Task } from '@/api/tasks'

/** Frappe Gantt에 넘기는 항목. id는 작업이면 't-{id}', 마일스톤이면 'm-{id}'. */
export interface GanttItem {
  id: string
  name: string
  start: string
  end: string
  progress: number
  custom_class?: string
}

/** Date → 'YYYY-MM-DD' (브라우저 현지 날짜 기준) */
export function toIsoDate(d: Date): string {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

/**
 * 작업·마일스톤을 간트 항목으로 바꿉니다.
 * 날짜가 하나도 없는 작업은 빼고, 한쪽만 있으면 하루짜리로 그립니다. 마일스톤은 마감일 하루짜리 막대입니다.
 */
export function toGanttItems(tasks: Task[], milestones: Milestone[]): GanttItem[] {
  const items: GanttItem[] = []
  for (const t of tasks) {
    const start = t.startDate ?? t.dueDate
    const end = t.dueDate ?? t.startDate
    if (!start || !end) continue
    items.push({
      id: `t-${t.id}`,
      name: t.title,
      start,
      end,
      progress: t.progress,
      custom_class: t.status === 'DONE' ? 'gantt-done' : undefined,
    })
  }
  for (const m of milestones) {
    if (!m.dueDate) continue
    items.push({
      id: `m-${m.id}`,
      name: `◆ ${m.name}`,
      start: m.dueDate,
      end: m.dueDate,
      progress: m.progress,
      custom_class: 'gantt-milestone',
    })
  }
  return items
}

/** 간트 막대 id('t-1', 'm-2')를 종류와 숫자 id로 나눕니다. */
export function parseGanttId(id: string): { kind: 'task' | 'milestone'; id: number } {
  return { kind: id.startsWith('m-') ? 'milestone' : 'task', id: Number(id.slice(2)) }
}
