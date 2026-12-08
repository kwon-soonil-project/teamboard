import { describe, expect, it } from 'vitest'
import { buildTree, type DocumentSummary } from '@/api/documents'

const doc = (id: number, parentId: number | null, title = `문서 ${id}`): DocumentSummary => ({
  id,
  parentId,
  title,
  category: 'PLAN',
  sortOrder: id,
  authorId: 1,
  lastEditorId: 1,
  createdAt: '',
  updatedAt: '',
  contentUpdatedAt: null,
})

describe('buildTree', () => {
  it('하위 문서를 부모 밑에 한 단계로 모은다', () => {
    const tree = buildTree([doc(1, null), doc(2, 1), doc(3, null), doc(4, 1)])
    expect(tree.map((n) => n.id)).toEqual([1, 3])
    expect(tree[0]!.children.map((c) => c.id)).toEqual([2, 4])
    expect(tree[1]!.children).toEqual([])
  })

  it('검색으로 부모가 빠진 하위 문서는 최상위에 보여 준다', () => {
    const tree = buildTree([doc(2, 1)])
    expect(tree.map((n) => n.id)).toEqual([2])
  })
})
