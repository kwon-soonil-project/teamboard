import {
  PRIORITY_LABEL,
  STATUS_LABEL,
  type Milestone,
  type Task,
  type TaskUpdateInput,
} from '@/api/tasks'

/** 작업 편집 폼이 다루는 값. */
export interface TaskDraft {
  title: string
  description: string | null
  status: Task['status']
  priority: Task['priority']
  assigneeIds: number[]
  startDate: string | null
  dueDate: string | null
  milestoneId: number | null
}

export type DraftField = keyof TaskDraft

export const FIELD_LABEL: Record<DraftField, string> = {
  title: '제목',
  description: '설명',
  status: '상태',
  priority: '우선순위',
  assigneeIds: '담당자',
  startDate: '시작일',
  dueDate: '마감일',
  milestoneId: '마일스톤',
}
const FIELDS = Object.keys(FIELD_LABEL) as DraftField[]

export function draftOf(t: Task): TaskDraft {
  return {
    title: t.title,
    description: t.description,
    status: t.status,
    priority: t.priority,
    assigneeIds: [...t.assigneeIds].sort((a, b) => a - b),
    startDate: t.startDate,
    dueDate: t.dueDate,
    milestoneId: t.milestoneId,
  }
}

function norm(field: DraftField, v: TaskDraft[DraftField]): string {
  if (field === 'assigneeIds') return [...(v as number[])].sort((a, b) => a - b).join(',')
  if (field === 'description') return ((v as string | null) ?? '').trim()
  return v == null ? '' : String(v)
}

function same(field: DraftField, a: TaskDraft, b: TaskDraft) {
  return norm(field, a[field]) === norm(field, b[field])
}

/** 편집을 시작할 때의 값(base)과 비교해 내가 바꾼 필드만. */
export function changedFields(base: TaskDraft, mine: TaskDraft): DraftField[] {
  return FIELDS.filter((f) => !same(f, base, mine))
}

/** 내가 바꾼 필드만 담은 PATCH 본문. 빈 설명·날짜·마일스톤은 null 로 지웁니다. */
export function patchOf(base: TaskDraft, mine: TaskDraft, version: number): TaskUpdateInput {
  const patch: TaskUpdateInput = { version }
  for (const f of changedFields(base, mine)) {
    const v = mine[f]
    if (f === 'title') patch.title = (v as string).trim()
    else if (f === 'description') patch.description = ((v as string | null) ?? '').trim() || null
    else (patch as Record<string, unknown>)[f] = v ?? null
  }
  return patch
}

export interface ConflictRow {
  field: DraftField
  label: string
  mine: TaskDraft[DraftField]
  latest: TaskDraft[DraftField]
  /** 내가 바꾼 필드 */
  changedByMe: boolean
  /** 그 사이 다른 사람이 바꾼 필드 */
  changedByOther: boolean
  /** 둘 다 바꿨는데 값이 다름 → 어느 쪽을 쓸지 골라야 함 */
  conflict: boolean
}

/** 충돌 비교표. 나나 다른 사람이 바꾼 필드만 돌려줍니다. */
export function conflictRows(base: TaskDraft, mine: TaskDraft, latest: TaskDraft): ConflictRow[] {
  return FIELDS.map((f) => {
    const changedByMe = !same(f, base, mine)
    const changedByOther = !same(f, base, latest)
    return {
      field: f,
      label: FIELD_LABEL[f],
      mine: mine[f],
      latest: latest[f],
      changedByMe,
      changedByOther,
      conflict: changedByMe && changedByOther && !same(f, mine, latest),
    }
  }).filter((r) => r.changedByMe || r.changedByOther)
}

/** 최신 값 위에 내가 바꾼 필드만 얹습니다. (다시 편집할 때) */
export function mergeDraft(base: TaskDraft, mine: TaskDraft, latest: TaskDraft): TaskDraft {
  const merged: TaskDraft = { ...latest, assigneeIds: [...latest.assigneeIds] }
  for (const f of changedFields(base, mine)) (merged as unknown as Record<string, unknown>)[f] = mine[f]
  return merged
}

/** 비교표에 보일 글자 */
export function displayValue(
  field: DraftField,
  v: TaskDraft[DraftField],
  ctx: { memberName: (id: number) => string; milestones: Milestone[] },
): string {
  if (v == null || v === '' || (Array.isArray(v) && v.length === 0)) return '없음'
  switch (field) {
    case 'status':
      return STATUS_LABEL[v as Task['status']]
    case 'priority':
      return PRIORITY_LABEL[v as Task['priority']]
    case 'assigneeIds':
      return (v as number[]).map(ctx.memberName).join(', ')
    case 'milestoneId':
      return ctx.milestones.find((m) => m.id === v)?.name ?? `#${v}`
    default:
      return String(v)
  }
}
