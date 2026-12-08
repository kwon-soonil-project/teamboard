import { describe, it, expect, vi, beforeEach } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import type { AppNotification, Page } from '@/api/notifications'

vi.mock('element-plus', () => ({ ElNotification: vi.fn<() => void>() }))
vi.mock('@/api/notifications', () => ({
  fetchNotifications: vi
    .fn<() => Promise<Page<AppNotification>>>()
    .mockResolvedValue({ content: [], totalElements: 0, totalPages: 0, number: 0, size: 50 }),
  fetchUnreadCount: vi.fn<() => Promise<number>>().mockResolvedValue(2),
  markNotificationRead: vi.fn<() => Promise<void>>().mockResolvedValue(undefined),
  markAllNotificationsRead: vi.fn<() => Promise<void>>().mockResolvedValue(undefined),
}))

const handlers: Record<string, (body: unknown) => void> = {}
vi.mock('@/realtime/push', () => ({
  registerPush: vi.fn<() => Promise<boolean>>().mockResolvedValue(true),
  unregisterPush: vi.fn<() => Promise<void>>().mockResolvedValue(undefined),
}))
vi.mock('@/realtime/client', () => ({
  subscribe: vi.fn<(dest: string, h: (body: unknown) => void) => () => void>((dest, h) => {
    handlers[dest] = h
    return () => delete handlers[dest]
  }),
  onRealtimeReconnect: vi.fn<() => () => void>(() => () => {}),
}))

import { notificationLink, useNotificationStore } from '@/stores/notifications'

function notification(id: number, extra: Partial<AppNotification> = {}): AppNotification {
  return {
    id,
    type: 'TASK_ASSIGNED',
    projectId: 3,
    targetType: 'TASK',
    targetId: 9,
    actorId: 2,
    message: `알림 ${id}`,
    read: false,
    createdAt: '2026-12-08T14:00:00',
    link: '/projects/3/tasks?taskId=9',
    ...extra,
  }
}

describe('notification store', () => {
  beforeEach(() => setActivePinia(createPinia()))

  it('실시간으로 받은 알림을 맨 위에 넣고 안 읽은 수를 늘린다', async () => {
    const store = useNotificationStore()
    store.start()
    await vi.waitFor(() => expect(store.unreadCount).toBe(2))

    handlers['/user/queue/notifications']!(notification(1))
    handlers['/user/queue/notifications']!(notification(1)) // 같은 알림은 한 번만

    expect(store.items.map((n) => n.id)).toEqual([1])
    expect(store.unreadCount).toBe(3)
  })

  it('브라우저 알림 안내는 권한을 묻지 않았을 때만, 나중에를 누르면 다시 안 보인다', () => {
    localStorage.clear()
    const store = useNotificationStore()
    store.browserPermission = 'default'
    expect(store.showPermissionPrompt).toBe(true)
    store.dismissPermissionPrompt()
    expect(store.showPermissionPrompt).toBe(false)
    expect(useNotificationStore().showPermissionPrompt).toBe(false)

    setActivePinia(createPinia())
    const again = useNotificationStore()
    again.browserPermission = 'default'
    expect(again.showPermissionPrompt).toBe(false) // localStorage 에 기억

    localStorage.clear()
    setActivePinia(createPinia())
    const granted = useNotificationStore()
    granted.browserPermission = 'granted'
    expect(granted.showPermissionPrompt).toBe(false)
  })

  it('읽음·모두 읽음', async () => {
    const store = useNotificationStore()
    store.items = [notification(1), notification(2)]
    store.unreadCount = 2

    await store.markRead(store.items[0]!)
    expect(store.unreadCount).toBe(1)

    await store.markAllRead()
    expect(store.unreadCount).toBe(0)
    expect(store.items.every((n) => n.read)).toBe(true)
  })

  it('알림 대상 화면 경로는 서버가 준 link 를 쓴다', () => {
    expect(notificationLink(notification(1))).toBe('/projects/3/tasks?taskId=9')
    expect(notificationLink(notification(1, { link: '/' }))).toBe('/')
  })
})
