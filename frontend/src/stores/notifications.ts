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
import { registerPush, unregisterPush } from '@/realtime/push'

/** 알림을 눌렀을 때 열 화면 경로. 서버(NotificationLinks)가 정해 내려줍니다. */
export function notificationLink(n: AppNotification): string {
  return n.link || '/notifications'
}

const PROMPT_DISMISSED_KEY = 'teamboard.notificationPromptDismissed'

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
  const promptDismissed = ref(localStorage.getItem(PROMPT_DISMISSED_KEY) === '1')
  let stopFns: (() => void)[] = []

  /** 로그인 뒤 아직 브라우저 알림을 허용·거절하지 않았으면 상단 안내를 띄웁니다. */
  const showPermissionPrompt = computed(
    () => browserPermission.value === 'default' && !promptDismissed.value,
  )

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
        window.location.assign(link)
        native.close()
      }
      return
    }
    ElNotification({ title: '새 알림', message: n.message, type: 'info', duration: 5_000 })
  }

  /** 브라우저 알림 권한을 묻고, 허용하면 탭이 닫혀 있어도 받도록 이 기기를 등록합니다. (버튼 클릭에서 불러야 함) */
  async function requestBrowserPermission() {
    if (browserPermission.value === 'unsupported') return
    browserPermission.value = await Notification.requestPermission()
    if (browserPermission.value === 'granted') {
      await registerPush().catch((e) => console.warn('[push] 등록 실패', e))
    }
  }

  function dismissPermissionPrompt() {
    promptDismissed.value = true
    localStorage.setItem(PROMPT_DISMISSED_KEY, '1')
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
    // 이미 허용한 기기면 조용히 다시 등록합니다. (다른 계정으로 로그인했거나 서버 키가 바뀌었을 수 있음)
    if (browserPermission.value === 'granted') void registerPush().catch(() => {})
  }

  /** 로그아웃할 때: 이 기기로 더 이상 푸시가 오지 않게 합니다. */
  function stop() {
    if (stopFns.length) void unregisterPush().catch(() => {})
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
    showPermissionPrompt,
    dismissPermissionPrompt,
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
