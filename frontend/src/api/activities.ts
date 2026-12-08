import { http } from './http'

/**
 * 활동 기록 API. 서버가 각 기능의 변경을 기록하므로 읽기만 있습니다.
 * 새 활동은 프로젝트 토픽의 ACTIVITY_CREATED 이벤트(payload: Activity)로도 옵니다.
 */

export type ActivityTargetType = 'PROJECT' | 'TASK' | 'MILESTONE' | 'DOCUMENT' | 'MEETING' | 'MEMBER'

export interface ActivityActor {
  id: number
  /** 지워진 사용자면 null */
  name: string | null
  accountType: 'HUMAN' | 'AGENT' | null
}

export interface Activity {
  id: number
  projectId: number
  /** /api/v1/activities(내 모든 프로젝트)에서만 채워집니다 */
  projectName: string | null
  action: string
  targetType: ActivityTargetType
  targetId: number | null
  targetTitle: string | null
  detail: string | null
  /** 행위자 이름을 뺀 문장. 예: "작업 상태를 '완료'로 바꿨습니다" */
  summary: string
  /** 시스템이 한 일이면 null */
  actor: ActivityActor | null
  occurredAt: string
  /** 실시간 이벤트에서만: 합쳐지며 사라진 이전 줄 id */
  replacedId: number | null
}

export interface ActivityPage {
  items: Activity[]
  /** 다음 페이지가 있으면 before 로 넘길 값 */
  nextCursor: number | null
}

export interface ActivityQuery {
  before?: number | null
  size?: number
  targetType?: ActivityTargetType
  targetId?: number
  actorId?: number
}

export async function fetchProjectActivities(projectId: number, query: ActivityQuery = {}) {
  const { data } = await http.get<ActivityPage>(`/api/v1/projects/${projectId}/activities`, {
    params: { ...query, before: query.before ?? undefined },
  })
  return data
}

/** 내가 멤버인 모든 프로젝트의 최근 활동 (대시보드용) */
export async function fetchMyActivities(query: { before?: number | null; size?: number } = {}) {
  const { data } = await http.get<ActivityPage>('/api/v1/activities', {
    params: { ...query, before: query.before ?? undefined },
  })
  return data
}

/** 실시간으로 받은 활동을 최신순 목록에 넣습니다. 합쳐진 이전 줄과 같은 id 는 뺍니다. */
export function mergeActivity(list: Activity[], incoming: Activity): Activity[] {
  const rest = list.filter((a) => a.id !== incoming.id && a.id !== incoming.replacedId)
  return [incoming, ...rest]
}

/** 활동 대상 화면 경로. 지워진 대상이면 null */
export function activityLink(a: Activity): string | null {
  if (a.targetId == null || a.action.endsWith('_DELETED')) return null
  const base = `/projects/${a.projectId}`
  switch (a.targetType) {
    case 'TASK':
      return `${base}/tasks?taskId=${a.targetId}`
    case 'MILESTONE':
      return `${base}/schedule`
    case 'DOCUMENT':
      return `${base}/docs/${a.targetId}`
    case 'MEETING':
      return `${base}/meetings?meetingId=${a.targetId}`
    case 'PROJECT':
      return base
    default:
      return null
  }
}
