import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'
import { connectRealtime, disconnectRealtime, setRealtimeTokenProvider } from './client'

/**
 * 로그인 상태에 맞춰 실시간 연결을 켜고 끕니다. (stores/auth.ts 의 apply()·clear() 에서 부름)
 * 재연결할 때마다 그 시점의 액세스 토큰을 씁니다.
 */
export function startRealtime() {
  setRealtimeTokenProvider(() => useAuthStore().accessToken)
  connectRealtime()
  useNotificationStore().start()
}

export async function stopRealtime() {
  useNotificationStore().stop()
  await disconnectRealtime()
}
