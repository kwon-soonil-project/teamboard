/**
 * 간트 선후 관계 화살표 계산. 화면과 떼어 두어 테스트할 수 있게 합니다.
 * 좌표는 px: 막대 왼쪽 x(left)·오른쪽 x(right)와 행 번호(row)로 받습니다.
 */

export interface GanttBarBox {
  id: number
  row: number
  left: number
  right: number
  /** 시작일·마감일 (YYYY-MM-DD). 선행 작업 마감일 이전에 시작하면 어긋난 관계로 표시합니다. */
  start: string
  end: string
  predecessorIds: number[]
}

export interface GanttLink {
  key: string
  from: number
  to: number
  d: string
  /** 후속 작업이 선행 작업 마감일 이전(같은 날 포함)에 시작함 */
  violated: boolean
}

/** 바깥으로 꺾어 나가는 길이 */
const STUB = 8

export function ganttLinks(bars: GanttBarBox[], rowHeight: number): GanttLink[] {
  const byId = new Map(bars.map((b) => [b.id, b]))
  const mid = (row: number) => row * rowHeight + rowHeight / 2
  const links: GanttLink[] = []
  for (const to of bars) {
    for (const pid of to.predecessorIds) {
      const from = byId.get(pid)
      if (!from) continue // 날짜가 없거나 걸러져 간트에 없는 작업
      const x1 = from.right
      const y1 = mid(from.row)
      const x2 = to.left
      const y2 = mid(to.row)
      let d: string
      if (x2 - x1 >= STUB * 2) {
        // 뒤에 오는 작업: 오른쪽으로 나가 내려간 뒤 들어갑니다.
        const x = x1 + STUB
        d = `M${x1},${y1} H${x} V${y2} H${x2}`
      } else {
        // 겹치거나 앞에 오는 작업: 행 사이로 돌아 들어갑니다.
        const between = to.row > from.row ? to.row * rowHeight : (to.row + 1) * rowHeight
        d = `M${x1},${y1} H${x1 + STUB} V${between} H${x2 - STUB} V${y2} H${x2}`
      }
      links.push({
        key: `${from.id}-${to.id}`,
        from: from.id,
        to: to.id,
        d,
        violated: to.start <= from.end,
      })
    }
  }
  return links
}

/**
 * taskId 의 선행 작업으로 고를 수 없는 작업 id: 자기 자신과, taskId 뒤에 오는(후속) 작업들.
 * 이들을 고르면 순환이 되어 서버가 400을 돌려줍니다.
 */
export function blockedPredecessorIds(
  taskId: number,
  tasks: { id: number; predecessorIds?: number[] }[],
): Set<number> {
  const successors = new Map<number, number[]>()
  for (const t of tasks) {
    for (const p of t.predecessorIds ?? []) {
      successors.set(p, [...(successors.get(p) ?? []), t.id])
    }
  }
  const blocked = new Set([taskId])
  const stack = [taskId]
  while (stack.length) {
    for (const next of successors.get(stack.pop()!) ?? []) {
      if (!blocked.has(next)) {
        blocked.add(next)
        stack.push(next)
      }
    }
  }
  return blocked
}
