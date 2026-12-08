/** 서버 ProjectEvent 와 같은 모양. /topic/projects/{projectId} 로 옵니다. */
export interface ProjectEvent<P = unknown> {
  /** 예: TASK_UPDATED, MEETING_CREATED, DOCUMENT_DELETED (서버 ProjectEventTypes 참고) */
  type: string
  projectId: number
  targetId: number | null
  version: number | null
  actorId: number | null
  payload: P
  occurredAt: string
}

/** /topic/projects/{projectId}/presence 로 오는 접속자 전체 목록 */
export interface PresenceSnapshot {
  projectId: number
  viewers: { userId: number; documentIds: number[] }[]
}
