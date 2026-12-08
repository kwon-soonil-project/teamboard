import type { AccountType } from './auth'
import { http } from './http'

export type ProjectRole = 'MANAGER' | 'EDITOR' | 'VIEWER'
export type ProjectStatus = 'PLANNING' | 'IN_PROGRESS' | 'DONE' | 'ARCHIVED'

export interface Project {
  id: number
  teamId: number
  name: string
  description: string | null
  status: ProjectStatus
  startDate: string | null
  endDate: string | null
  createdBy: number
  createdAt: string
  updatedAt: string
  /** 내 유효 역할. 버튼 숨김에만 쓰고 최종 판단은 서버가 합니다. */
  myRole: ProjectRole
}

export interface ProjectMember {
  userId: number
  name: string | null
  email: string | null
  role: ProjectRole
  addedAt: string
  accountType: AccountType
}

export interface ProjectPayload {
  name?: string
  description?: string
  status?: ProjectStatus
  startDate?: string | null
  endDate?: string | null
  clearPeriod?: boolean
}

export const projectsApi = {
  listInTeam: (teamId: number) =>
    http.get<Project[]>(`/api/v1/teams/${teamId}/projects`).then((r) => r.data),
  create: (teamId: number, body: ProjectPayload & { name: string }) =>
    http.post<Project>(`/api/v1/teams/${teamId}/projects`, body).then((r) => r.data),
  managerless: (teamId: number) =>
    http
      .get<{ id: number; name: string }[]>(`/api/v1/teams/${teamId}/managerless-projects`)
      .then((r) => r.data),
  get: (projectId: number) => http.get<Project>(`/api/v1/projects/${projectId}`).then((r) => r.data),
  update: (projectId: number, body: ProjectPayload) =>
    http.patch<Project>(`/api/v1/projects/${projectId}`, body).then((r) => r.data),
  remove: (projectId: number) => http.delete(`/api/v1/projects/${projectId}`),

  members: (projectId: number) =>
    http.get<ProjectMember[]>(`/api/v1/projects/${projectId}/members`).then((r) => r.data),
  /** 팀원을 프로젝트에 넣거나 역할 변경 */
  putMember: (projectId: number, userId: number, role: ProjectRole) =>
    http.put(`/api/v1/projects/${projectId}/members/${userId}`, { role }),
  /** 본인 id면 나가기 */
  removeMember: (projectId: number, userId: number) =>
    http.delete(`/api/v1/projects/${projectId}/members/${userId}`),
}

const rank: Record<ProjectRole, number> = { VIEWER: 0, EDITOR: 1, MANAGER: 2 }

/** 내 역할이 min 이상인지 */
export function hasRole(role: ProjectRole | null | undefined, min: ProjectRole): boolean {
  return role != null && rank[role] >= rank[min]
}

export const projectRoleLabel: Record<ProjectRole, string> = {
  MANAGER: '관리자',
  EDITOR: '편집자',
  VIEWER: '뷰어',
}

export const projectStatusLabel: Record<ProjectStatus, string> = {
  PLANNING: '계획',
  IN_PROGRESS: '진행 중',
  DONE: '완료',
  ARCHIVED: '보관',
}
