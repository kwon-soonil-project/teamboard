import { http } from './http'

export type NotificationType =
  | 'TASK_ASSIGNED'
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
