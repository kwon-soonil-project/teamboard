import { onScopeDispose, ref, toValue, watch, type MaybeRefOrGetter } from 'vue'
import { onRealtimeReconnect, publish, realtimeConnected, subscribe } from './client'
import type { PresenceSnapshot, ProjectEvent } from './types'

type EventHandler = (event: ProjectEvent<any>) => void // eslint-disable-line @typescript-eslint/no-explicit-any

/**
 * 프로젝트 화면에서 실시간 변경과 접속자를 받습니다. 컴포넌트가 사라지면 자동으로 구독을 풉니다.
 *
 * ```ts
 * const socket = useProjectSocket(() => route.params.projectId, { documentId: () => docId.value })
 * socket.on('TASK_UPDATED', (e) => board.applyTask(e.payload, e.version))
 * socket.onReconnect(() => board.reload())
 * // socket.viewers: 지금 이 프로젝트를 보는 사람 [{ userId, documentIds }]
 * ```
 */
export function useProjectSocket(
  projectId: MaybeRefOrGetter<number | string | null | undefined>,
  options: { documentId?: MaybeRefOrGetter<number | null | undefined> } = {},
) {
  const viewers = ref<PresenceSnapshot['viewers']>([])
  const handlers = new Map<string, Set<EventHandler>>()
  const reconnectHandlers = new Set<() => void>()
  let cleanups: (() => void)[] = []
  let currentId: number | null = null

  function dispatch(event: ProjectEvent) {
    handlers.get(event.type)?.forEach((h) => h(event))
    handlers.get('*')?.forEach((h) => h(event))
  }

  function enter() {
    if (currentId == null) return
    publish(`/app/projects/${currentId}/presence`, {
      action: 'ENTER',
      documentId: toValue(options.documentId) ?? null,
    })
  }

  function leave() {
    if (currentId != null) publish(`/app/projects/${currentId}/presence`, { action: 'LEAVE' })
    cleanups.forEach((fn) => fn())
    cleanups = []
    viewers.value = []
    currentId = null
  }

  function join(id: number) {
    currentId = id
    cleanups.push(subscribe<ProjectEvent>(`/topic/projects/${id}`, dispatch))
    cleanups.push(
      subscribe<PresenceSnapshot>(`/topic/projects/${id}/presence`, (s) => {
        viewers.value = s.viewers
      }),
    )
    cleanups.push(
      onRealtimeReconnect(() => {
        enter()
        reconnectHandlers.forEach((fn) => fn())
      }),
    )
    enter()
  }

  watch(
    () => toValue(projectId),
    (raw) => {
      leave()
      const id = raw == null || raw === '' ? NaN : Number(raw)
      if (Number.isFinite(id)) join(id)
    },
    { immediate: true },
  )

  // 처음 연결되기 전에 화면에 들어온 경우, 연결되면 ENTER 를 보냅니다.
  watch(realtimeConnected, (connected, was) => {
    if (connected && !was) enter()
  })

  if (options.documentId !== undefined) {
    watch(() => toValue(options.documentId), enter)
  }

  onScopeDispose(leave)

  return {
    viewers,
    connected: realtimeConnected,
    /** 이벤트 type 별 처리. '*' 는 모든 이벤트. 해제 함수를 돌려줍니다. */
    on<P = unknown>(type: string, handler: (event: ProjectEvent<P>) => void) {
      const set = handlers.get(type) ?? new Set()
      set.add(handler as EventHandler)
      handlers.set(type, set)
      return () => set.delete(handler as EventHandler)
    },
    /** 끊겼다 다시 붙었을 때. 놓친 변경이 있을 수 있으니 화면 데이터를 다시 불러오세요. */
    onReconnect(handler: () => void) {
      reconnectHandlers.add(handler)
      return () => reconnectHandlers.delete(handler)
    },
  }
}
