import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { ElNotification } from 'element-plus'
import {
  fetchNotifications,
  fetchUnreadCount,
  markAllNotificationsRead,
  markNotificationRead,
  type AppNotification,
} from '@/api/notifications'
import { onRealtimeReconnect, subscribe } from '@/realtime/client'

/** 알림 대상으로 이동할 화면 경로. 대상 화면이 생기면 여기서 맞춥니다. */
export function notificationLink(n: AppNotification): string | null {
  if (n.projectId == null) return null
  switch (n.targetType) {
    case 'TASK':
      return `/projects/${n.projectId}/tasks?taskId=${n.targetId}`
    case 'MEETING':
      return `/projects/${n.projectId}/schedule?meetingId=${n.targetId}`
    case 'DOCUMENT':
      return `/projects/${n.projectId}/docs/${n.targetId}`
    default:
      return `/projects/${n.projectId}`
  }
}

/**
 * 알림함 상태 + 실시간 알림 수신.
 * 로그인 직후 start(), 로그아웃 때 stop() 을 부릅니다.
 */
export const useNotificationStore = defineStore('notifications', () => {
  const items = ref<AppNotification[]>([])
  const unreadCount = ref(0)
  const loading = ref(false)
  const browserPermission = ref<NotificationPermission | 'unsupported'>(
    typeof window !== 'undefined' && 'Notification' in window
      ? Notification.permission
      : 'unsupported',
  )
  let stopFns: (() => void)[] = []

  const hasUnread = computed(() => unreadCount.value > 0)

  async function load(unreadOnly = false) {
    loading.value = true
    try {
      const [page, count] = await Promise.all([
        fetchNotifications({ unread: unreadOnly, size: 50 }),
        fetchUnreadCount(),
      ])
      items.value = page.content
      unreadCount.value = count
    } finally {
      loading.value = false
    }
  }

  async function refreshCount() {
    unreadCount.value = await fetchUnreadCount()
  }

  function receive(n: AppNotification) {
    if (items.value.some((i) => i.id === n.id)) return
    items.value.unshift(n)
    if (!n.read) unreadCount.value += 1
    showBrowserNotification(n)
  }

  /** 탭이 가려져 있으면 브라우저(OS) 알림, 보고 있으면 화면 안 토스트. */
  function showBrowserNotification(n: AppNotification) {
    const link = notificationLink(n)
    if (browserPermission.value === 'granted' && document.visibilityState === 'hidden') {
      const native = new Notification('TeamBoard', { body: n.message, tag: `teamboard-${n.id}` })
      native.onclick = () => {
        window.focus()
        if (link) window.location.assign(link)
        native.close()
      }
      return
    }
    ElNotification({ title: '새 알림', message: n.message, type: 'info', duration: 5_000 })
  }

  async function requestBrowserPermission() {
    if (browserPermission.value === 'unsupported') return
    browserPermission.value = await Notification.requestPermission()
  }

  async function markRead(n: AppNotification) {
    if (n.read) return
    await markNotificationRead(n.id)
    n.read = true
    unreadCount.value = Math.max(0, unreadCount.value - 1)
  }

  async function markAllRead() {
    await markAllNotificationsRead()
    items.value.forEach((i) => (i.read = true))
    unreadCount.value = 0
  }

  function start() {
    if (stopFns.length) return
    stopFns.push(subscribe<AppNotification>('/user/queue/notifications', receive))
    stopFns.push(onRealtimeReconnect(() => void refreshCount().catch(() => {})))
    void refreshCount().catch(() => {})
  }

  function stop() {
    stopFns.forEach((fn) => fn())
    stopFns = []
    items.value = []
    unreadCount.value = 0
  }

  return {
    items,
    unreadCount,
    hasUnread,
    loading,
    browserPermission,
    load,
    refreshCount,
    receive,
    markRead,
    markAllRead,
    requestBrowserPermission,
    start,
    stop,
  }
})
