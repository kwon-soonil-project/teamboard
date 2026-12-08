import { http } from './http'

export type NotificationType =
  | 'TASK_ASSIGNED'
  | 'TASK_STATUS_CHANGED'
  | 'DUE_SOON'
  | 'MEETING_INVITED'
  | 'MEETING_UPDATED'
  | 'MEETING_CANCELLED'
  | 'MEETING_REMINDER'
  | 'COMMENT_ADDED'
  | 'MENTION'
  | 'ROLE_CHANGED'
  | 'PROJECT_REMOVED'
  | 'TEAM_INVITED'

export interface AppNotification {
  id: number
  type: NotificationType
  projectId: number | null
  targetType: string | null
  targetId: number | null
  actorId: number | null
  message: string
  read: boolean
  createdAt: string
  /** 눌렀을 때 열 화면 경로 (서버가 정함) */
  link: string
}

export interface Page<T> {
  content: T[]
  totalElements: number
  totalPages: number
  number: number
  size: number
}

export async function fetchNotifications(
  params: { unread?: boolean; page?: number; size?: number } = {},
) {
  const { data } = await http.get<Page<AppNotification>>('/api/v1/notifications', { params })
  return data
}

export async function fetchUnreadCount() {
  const { data } = await http.get<{ count: number }>('/api/v1/notifications/unread-count')
  return data.count
}

export async function markNotificationRead(id: number) {
  await http.patch(`/api/v1/notifications/${id}/read`)
}

export async function markAllNotificationsRead() {
  await http.post('/api/v1/notifications/read-all')
}

export interface PushPublicKey {
  enabled: boolean
  publicKey: string | null
}

export async function fetchPushPublicKey() {
  const { data } = await http.get<PushPublicKey>('/api/v1/push-subscriptions/public-key')
  return data
}

/** 브라우저 PushSubscription.toJSON() 결과를 그대로 보냅니다. */
export async function savePushSubscription(subscription: PushSubscriptionJSON) {
  await http.post('/api/v1/push-subscriptions', subscription)
}

export async function deletePushSubscription(endpoint: string) {
  await http.delete('/api/v1/push-subscriptions', { data: { endpoint } })
}
