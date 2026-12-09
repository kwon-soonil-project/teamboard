import { describe, expect, it } from 'vitest'
import { blockedPredecessorIds, ganttLinks, type GanttBarBox } from '@/utils/ganttLinks'

const bar = (
  id: number,
  row: number,
  left: number,
  right: number,
  start: string,
  end: string,
  predecessorIds: number[] = [],
): GanttBarBox => ({ id, row, left, right, start, end, predecessorIds })

describe('ganttLinks', () => {
  it('선행 작업 끝에서 후속 작업 시작으로 꺾인 화살표를 그린다', () => {
    const links = ganttLinks(
      [
        bar(1, 0, 0, 100, '2026-12-01', '2026-12-05'),
        bar(2, 1, 150, 200, '2026-12-08', '2026-12-09', [1]),
      ],
      32,
    )
    expect(links).toEqual([
      { key: '1-2', from: 1, to: 2, d: 'M100,16 H108 V48 H150', violated: false },
    ])
  })

  it('선행 작업 마감 전에 시작하면 어긋남으로 표시하고 행 사이로 돌아간다', () => {
    const [link] = ganttLinks(
      [
        bar(1, 0, 0, 100, '2026-12-01', '2026-12-05'),
        bar(2, 1, 50, 200, '2026-12-03', '2026-12-09', [1]),
      ],
      32,
    )
    expect(link!.violated).toBe(true)
    expect(link!.d).toBe('M100,16 H108 V32 H42 V48 H50')
  })

  it('간트에 없는 선행 작업은 건너뛴다', () => {
    expect(ganttLinks([bar(2, 0, 0, 10, '2026-12-01', '2026-12-01', [99])], 32)).toEqual([])
  })
})

describe('blockedPredecessorIds', () => {
  it('자기 자신과 뒤에 오는 작업은 선행 작업으로 고를 수 없다', () => {
    const tasks = [
      { id: 1, predecessorIds: [] },
      { id: 2, predecessorIds: [1] },
      { id: 3, predecessorIds: [2] },
      { id: 4, predecessorIds: [] },
    ]
    expect([...blockedPredecessorIds(1, tasks)].sort()).toEqual([1, 2, 3])
    expect([...blockedPredecessorIds(3, tasks)]).toEqual([3])
  })
})
