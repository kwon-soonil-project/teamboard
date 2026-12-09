import { describe, it, expect } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import ElementPlus from 'element-plus'
import { changedFields, conflictRows, mergeDraft, patchOf, type TaskDraft } from '@/utils/taskConflict'
import TaskConflictDialog from '@/components/tasks/TaskConflictDialog.vue'

const base: TaskDraft = {
  title: '로그인 API',
  description: null,
  status: 'TODO',
  priority: 'MEDIUM',
  assigneeIds: [1],
  startDate: null,
  dueDate: null,
  milestoneId: null,
}

describe('작업 충돌 비교', () => {
  const mine: TaskDraft = { ...base, title: '로그인 API (JWT)', priority: 'HIGH', assigneeIds: [1, 2] }
  const latest: TaskDraft = { ...base, priority: 'URGENT', status: 'IN_PROGRESS', assigneeIds: [1, 2] }

  it('내가 바꾼 필드만 PATCH 에 담는다', () => {
    expect(changedFields(base, mine)).toEqual(['title', 'priority', 'assigneeIds'])
    expect(patchOf(base, { ...mine, description: '  ' }, 7)).toEqual({
      version: 7,
      title: '로그인 API (JWT)',
      priority: 'HIGH',
      assigneeIds: [1, 2],
    })
  })

  it('둘 다 다르게 고친 필드만 충돌로 표시한다', () => {
    const rows = conflictRows(base, mine, latest)
    const by = Object.fromEntries(rows.map((r) => [r.field, r]))
    expect(Object.keys(by)).toEqual(['title', 'status', 'priority', 'assigneeIds'])
    expect(by.priority!.conflict).toBe(true)
    expect(by.title!.conflict).toBe(false)
    expect(by.status!.changedByOther).toBe(true)
    // 같은 값으로 고쳤으면 충돌 아님
    expect(by.assigneeIds!.conflict).toBe(false)
  })

  it('다시 편집하면 최신 값 위에 내 수정만 얹는다', () => {
    expect(mergeDraft(base, mine, latest)).toEqual({
      ...latest,
      title: '로그인 API (JWT)',
      priority: 'HIGH',
      assigneeIds: [1, 2],
    })
  })

  it('비교 창에 내 값과 최신 값을 나란히 보여 준다', async () => {
    const wrapper = mount(TaskConflictDialog, {
      props: {
        modelValue: true,
        base,
        mine,
        latest,
        memberName: (id: number) => `사용자${id}`,
        milestones: [],
      },
      global: { plugins: [ElementPlus] },
      attachTo: document.body,
    })
    await flushPromises()
    const text = document.body.textContent ?? ''
    expect(text).toContain('높음')
    expect(text).toContain('긴급')
    expect(text).toContain('충돌')
    expect(text).toContain('1개 항목')
    wrapper.unmount()
  })
})
