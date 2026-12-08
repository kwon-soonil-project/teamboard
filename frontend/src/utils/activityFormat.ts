import type { Activity } from '@/api/activities'

const pad = (n: number) => String(n).padStart(2, '0')

/** "방금", "5분 전", "3시간 전", 그 이상은 "12/8 14:30" */
export function relativeTime(iso: string, now = new Date()): string {
  const at = new Date(iso)
  const diff = (now.getTime() - at.getTime()) / 1000
  if (diff < 60) return '방금'
  if (diff < 3600) return `${Math.floor(diff / 60)}분 전`
  if (diff < 6 * 3600) return `${Math.floor(diff / 3600)}시간 전`
  return `${at.getMonth() + 1}/${at.getDate()} ${pad(at.getHours())}:${pad(at.getMinutes())}`
}

/** 날짜 묶음 제목: "오늘", "어제", "12월 6일 (토)" */
export function dayLabel(iso: string, now = new Date()): string {
  const at = new Date(iso)
  const day = (d: Date) => new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime()
  const days = Math.round((day(now) - day(at)) / 86_400_000)
  if (days === 0) return '오늘'
  if (days === 1) return '어제'
  const week = '일월화수목금토'[at.getDay()]
  const year = at.getFullYear() === now.getFullYear() ? '' : `${at.getFullYear()}년 `
  return `${year}${at.getMonth() + 1}월 ${at.getDate()}일 (${week})`
}

/** 최신순 활동을 날짜별로 묶습니다. */
export function groupByDay(items: Activity[], now = new Date()) {
  const groups: { label: string; items: Activity[] }[] = []
  for (const a of items) {
    const label = dayLabel(a.occurredAt, now)
    const last = groups[groups.length - 1]
    if (last && last.label === label) last.items.push(a)
    else groups.push({ label, items: [a] })
  }
  return groups
}

export function actorName(a: Activity): string {
  if (!a.actor) return '시스템'
  return a.actor.name ?? '알 수 없는 사용자'
}
