import { diffLines } from 'diff'

export interface DiffLine {
  type: 'added' | 'removed' | 'same'
  text: string
}

/** 두 Markdown 을 줄 단위로 비교합니다. (버전 비교 화면) */
export function lineDiff(before: string, after: string): DiffLine[] {
  const lines: DiffLine[] = []
  // 마지막 줄바꿈 유무로 같은 줄이 바뀐 것처럼 보이지 않게 맞춥니다.
  const norm = (t: string) => (t.endsWith('\n') ? t : `${t}\n`)
  for (const part of diffLines(norm(before), norm(after))) {
    const type = part.added ? 'added' : part.removed ? 'removed' : 'same'
    const texts = part.value.replace(/\n$/, '').split('\n')
    for (const text of texts) lines.push({ type, text })
  }
  return lines
}

export function diffStats(lines: DiffLine[]) {
  return {
    added: lines.filter((l) => l.type === 'added').length,
    removed: lines.filter((l) => l.type === 'removed').length,
  }
}
