import { onScopeDispose, toValue, watch, type MaybeRefOrGetter } from 'vue'
import { onRealtimeReconnect, publish, realtimeConnected, subscribe } from './client'
import type { ProjectEvent } from './types'

/**
 * 프로젝트 이벤트만 받습니다. useProjectSocket 과 달리 접속자 ENTER/LEAVE 를 보내지 않아,
 * 상단바(ProjectPresence)의 접속자 표시를 건드리지 않습니다. 끊겼다 다시 붙으면 onEvent 를 한 번 부릅니다.
 */
export function useProjectEvents(
  projectId: MaybeRefOrGetter<number>,
  types: string[],
  onEvent: (event?: ProjectEvent) => void,
) {
  let cleanups: (() => void)[] = []
  const stop = () => {
    cleanups.forEach((fn) => fn())
    cleanups = []
  }
  watch(
    () => toValue(projectId),
    (id) => {
      stop()
      if (!Number.isFinite(id)) return
      cleanups.push(
        subscribe<ProjectEvent>(`/topic/projects/${id}`, (e) => {
          if (types.includes(e.type)) onEvent(e)
        }),
      )
      cleanups.push(onRealtimeReconnect(() => onEvent()))
    },
    { immediate: true },
  )
  onScopeDispose(stop)
}

/**
 * 이 탭이 지금 어떤 문서를 열고 있는지 접속자 정보에 알립니다(문서 목록의 "OOO 님이 편집 중").
 * 화면을 떠날 때는 프로젝트에 그대로 머문 것으로 문서만 비웁니다. 다시 연결되면 또 알립니다.
 */
export function useViewingDocument(projectId: MaybeRefOrGetter<number>, documentId: MaybeRefOrGetter<number>) {
  const send = (docId: number | null) => {
    const id = toValue(projectId)
    if (Number.isFinite(id)) publish(`/app/projects/${id}/presence`, { action: 'ENTER', documentId: docId })
  }
  const announce = () => send(toValue(documentId))
  watch(() => [toValue(projectId), toValue(documentId)], announce, { immediate: true })
  watch(realtimeConnected, (connected) => {
    // 상단바가 다시 붙으며 보내는 ENTER(문서 없음) 뒤에 보내도록 한 박자 늦춥니다.
    if (connected) setTimeout(announce, 100)
  })
  const offReconnect = onRealtimeReconnect(() => setTimeout(announce, 100))
  onScopeDispose(() => {
    offReconnect()
    send(null)
  })
}
