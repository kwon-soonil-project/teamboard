import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { PresenceSnapshot } from '@/realtime/types'

/**
 * 지금 프로젝트에 접속한 사람과 각자 열어 둔 문서. 상단바의 ProjectPresence 가 채우고,
 * 문서 목록은 "OOO 님이 편집 중" 표시에 씁니다. (같은 화면에서 구독을 또 열지 않기 위해 공유)
 */
export const usePresenceStore = defineStore('presence', () => {
  const projectId = ref<number | null>(null)
  const viewers = ref<PresenceSnapshot['viewers']>([])
  const names = ref<Record<number, string>>({})

  function nameOf(userId: number) {
    return names.value[userId] ?? `사용자 ${userId}`
  }

  /** 문서 id → 그 문서를 열어 둔 사람 id 목록 */
  const editorsByDocument = computed(() => {
    const map = new Map<number, number[]>()
    for (const v of viewers.value) {
      for (const docId of v.documentIds) map.set(docId, [...(map.get(docId) ?? []), v.userId])
    }
    return map
  })

  return { projectId, viewers, names, nameOf, editorsByDocument }
})
