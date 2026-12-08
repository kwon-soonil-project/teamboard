import { http } from './http'

/**
 * 작업·마일스톤·일정(캘린더/간트) API. 백엔드: /api/v1/projects/{projectId}/...
 * 수정(PATCH)에는 version이 필수이고, 다른 사람이 먼저 고쳤으면 409(TASK_CONFLICT)와 details.current(최신 값)가 옵니다.
 */

export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'REVIEW' | 'DONE'
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'
export type MilestoneStatus = 'OPEN' | 'CLOSED'

/** 작업 카드에 바로 보여 줄 담당자. name은 로그인 기능이 합쳐지기 전에는 null일 수 있습니다. */
export interface Assignee {
  userId: number
  name: string | null
  profileImageUrl: string | null
}

export interface Task {
  id: number
  projectId: number
  milestoneId: number | null
  parentId: number | null
  title: string
  description: string | null
  status: TaskStatus
  priority: TaskPriority
  startDate: string | null // YYYY-MM-DD
  dueDate: string | null
  progress: number
  sortOrder: number
  assigneeIds: number[]
  assignees: Assignee[]
  createdBy: number
  version: number
  createdAt: string
  updatedAt: string
}

export interface Milestone {
  id: number
  projectId: number
  name: string
  description: string | null
  dueDate: string | null
  status: MilestoneStatus
  taskCount: number
  doneTaskCount: number
  progress: number
  createdBy: number
  version: number
}

export interface TaskCreateInput {
  title: string
  description?: string | null
  milestoneId?: number | null
  parentId?: number | null
  status?: TaskStatus
  priority?: TaskPriority
  startDate?: string | null
  dueDate?: string | null
  progress?: number
  sortOrder?: number
  assigneeIds?: number[]
}

/** 보내지 않은 필드는 그대로, null을 보낸 필드(description·milestoneId·startDate·dueDate)는 비웁니다. */
export type TaskUpdateInput = Partial<Omit<TaskCreateInput, 'parentId'>> & { version: number }

export interface TaskFilter {
  status?: TaskStatus
  assigneeId?: number
  milestoneId?: number
  from?: string
  to?: string
}

export interface CalendarData {
  from: string
  to: string
  tasks: Task[]
  milestones: Milestone[]
}

export const STATUS_LABEL: Record<TaskStatus, string> = {
  TODO: '할 일',
  IN_PROGRESS: '진행 중',
  REVIEW: '검토',
  DONE: '완료',
}

export const PRIORITY_LABEL: Record<TaskPriority, string> = {
  LOW: '낮음',
  MEDIUM: '보통',
  HIGH: '높음',
  URGENT: '긴급',
}

const base = (projectId: number) => `/api/v1/projects/${projectId}`

export const taskApi = {
  list: (projectId: number, filter: TaskFilter = {}) =>
    http.get<Task[]>(`${base(projectId)}/tasks`, { params: filter }).then((r) => r.data),
  get: (projectId: number, taskId: number) =>
    http.get<Task>(`${base(projectId)}/tasks/${taskId}`).then((r) => r.data),
  create: (projectId: number, input: TaskCreateInput) =>
    http.post<Task>(`${base(projectId)}/tasks`, input).then((r) => r.data),
  update: (projectId: number, taskId: number, input: TaskUpdateInput) =>
    http.patch<Task>(`${base(projectId)}/tasks/${taskId}`, input).then((r) => r.data),
  move: (
    projectId: number,
    taskId: number,
    input: { version: number; status: TaskStatus; sortOrder?: number },
  ) => http.patch<Task>(`${base(projectId)}/tasks/${taskId}/status`, input).then((r) => r.data),
  remove: (projectId: number, taskId: number) => http.delete(`${base(projectId)}/tasks/${taskId}`),
  myTasks: () => http.get<Task[]>('/api/v1/users/me/tasks').then((r) => r.data),
}

export const milestoneApi = {
  list: (projectId: number) =>
    http.get<Milestone[]>(`${base(projectId)}/milestones`).then((r) => r.data),
  create: (
    projectId: number,
    input: { name: string; description?: string; dueDate?: string | null },
  ) => http.post<Milestone>(`${base(projectId)}/milestones`, input).then((r) => r.data),
  update: (
    projectId: number,
    milestoneId: number,
    input: {
      version: number
      name?: string
      description?: string | null
      dueDate?: string | null
      status?: MilestoneStatus
    },
  ) =>
    http
      .patch<Milestone>(`${base(projectId)}/milestones/${milestoneId}`, input)
      .then((r) => r.data),
  remove: (projectId: number, milestoneId: number) =>
    http.delete(`${base(projectId)}/milestones/${milestoneId}`),
}

export const calendarApi = {
  get: (projectId: number, from: string, to: string) =>
    http
      .get<CalendarData>(`${base(projectId)}/calendar`, { params: { from, to } })
      .then((r) => r.data),
}

/** 409 충돌 응답이면 true. (최신 값은 error.response.data.details.current) */
export function isConflict(error: unknown): boolean {
  const status = (error as { response?: { status?: number } })?.response?.status
  return status === 409
}
