import { ref } from 'vue'
import { defineStore } from 'pinia'
import { fetchBackendHealth, fetchCollabHealth } from '@/api/health'

export type ServiceState = 'checking' | 'up' | 'down'

/** 각 서버 연결 상태. 뼈대 단계의 동작 확인용 스토어입니다. */
export const useSystemStore = defineStore('system', () => {
  const backend = ref<ServiceState>('checking')
  const collab = ref<ServiceState>('checking')

  async function check() {
    backend.value = 'checking'
    collab.value = 'checking'
    const [b, c] = await Promise.allSettled([fetchBackendHealth(), fetchCollabHealth()])
    backend.value = b.status === 'fulfilled' && b.value.status === 'UP' ? 'up' : 'down'
    collab.value = c.status === 'fulfilled' && c.value.status === 'UP' ? 'up' : 'down'
  }

  return { backend, collab, check }
})
