import { describe, expect, it } from 'vitest'
import { diffStats, lineDiff } from '@/utils/textDiff'

describe('lineDiff', () => {
  it('줄 단위로 추가·삭제·같음을 나눈다', () => {
    const lines = lineDiff('# 제목\n\n첫 문단\n끝', '# 제목\n\n고친 문단\n끝\n새 줄')
    expect(lines.filter((l) => l.type === 'removed').map((l) => l.text)).toEqual(['첫 문단'])
    expect(lines.filter((l) => l.type === 'added').map((l) => l.text)).toEqual(['고친 문단', '새 줄'])
    expect(diffStats(lines)).toEqual({ added: 2, removed: 1 })
  })

  it('같으면 바뀐 줄이 없다', () => {
    expect(diffStats(lineDiff('a\nb', 'a\nb'))).toEqual({ added: 0, removed: 0 })
  })
})
