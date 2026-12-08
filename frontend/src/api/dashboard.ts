import { http } from './http'
import type { DocumentCategory } from './documents'
import type { MeetingOccurrence } from './meetings'
import type { AccountType } from './auth'
import type { ProjectRole } from './projects'
import type { Assignee, Milestone, TaskPriority, TaskStatus } from './tasks'

/** 프로젝트 개요(대시보드). 백엔드: GET /api/v1/projects/{projectId}/dashboard?date=YYYY-MM-DD */

export interface DashboardTask {
  id: number
  title: string
  status: TaskStatus
  priority: TaskPriority
  dueDate: string | null
  assignees: Assignee[]
}

/** 앞에서 몇 개(items)만 담은 목록과 전체 개수(total) */
export interface DashboardTaskList {
  total: number
  items: DashboardTask[]
}

export interface MemberWorkload {
  userId: number
  name: string | null
  accountType: AccountType | null
  role: ProjectRole
  todo: number
  inProgress: number
  review: number
  done: number
  overdue: number
  open: number
}

export interface RecentDocument {
  id: number
  title: string
  category: DocumentCategory
  lastEditorId: number | null
  lastEditorName: string | null
  updatedAt: string
}

export interface Dashboard {
  today: string
  weekStart: string
  weekEnd: string
  progress: {
    total: number
    done: number
    percent: number
    byStatus: Record<TaskStatus, number>
  }
  dueThisWeek: DashboardTaskList
  overdue: DashboardTaskList
  members: MemberWorkload[]
  unassignedOpenTasks: number
  nextMilestone: Milestone | null
  recentDocuments: RecentDocument[]
  upcomingMeetings: MeetingOccurrence[]
}

/** 브라우저 기준 오늘 날짜(YYYY-MM-DD) */
export function localToday(): string {
  return new Date().toLocaleDateString('sv-SE')
}

export const dashboardApi = {
  get: (projectId: number, date: string = localToday()) =>
    http
      .get<Dashboard>(`/api/v1/projects/${projectId}/dashboard`, { params: { date } })
      .then((r) => r.data),
}
