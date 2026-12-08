import { useNotificationStore } from '@/stores/notifications'
import { connectRealtime, disconnectRealtime } from './client'

/**
 * 로그인 직후 startRealtime(), 로그아웃 때 stopRealtime() 을 부릅니다.
 * (토큰은 setRealtimeTokenProvider 로 넘겨 주세요.)
 */
export function startRealtime() {
  connectRealtime()
  useNotificationStore().start()
}

export async function stopRealtime() {
  useNotificationStore().stop()
  await disconnectRealtime()
}
