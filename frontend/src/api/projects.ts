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
  /** 내 유효 역할(보관된 프로젝트면 VIEWER). 버튼 숨김에만 쓰고 최종 판단은 서버가 합니다. */
  myRole: ProjectRole
  /** 실제 멤버 역할. 보관된 프로젝트에서 MANAGER에게 "보관 해제"를 보여 줄 때 씁니다. */
  memberRole: ProjectRole
  /** 보관(읽기 전용) */
  archived: boolean
}

export interface TrashedProject {
  id: number
  name: string
  deletedAt: string
  deletedBy: number | null
  deletedByName: string | null
  /** 이 시각이 지나면 자동으로 영구 삭제 */
  purgeAt: string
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
  /** archived=true면 보관된 프로젝트만, 아니면 보관된 것은 빼고 */
  listInTeam: (teamId: number, archived = false) =>
    http
      .get<Project[]>(`/api/v1/teams/${teamId}/projects`, { params: archived ? { archived } : {} })
      .then((r) => r.data),
  create: (teamId: number, body: ProjectPayload & { name: string }) =>
    http.post<Project>(`/api/v1/teams/${teamId}/projects`, body).then((r) => r.data),
  managerless: (teamId: number) =>
    http
      .get<{ id: number; name: string }[]>(`/api/v1/teams/${teamId}/managerless-projects`)
      .then((r) => r.data),
  get: (projectId: number) =>
    http.get<Project>(`/api/v1/projects/${projectId}`).then((r) => r.data),
  update: (projectId: number, body: ProjectPayload) =>
    http.patch<Project>(`/api/v1/projects/${projectId}`, body).then((r) => r.data),
  /** 휴지통으로 보내기 (30일 안에 복구 가능) */
  remove: (projectId: number) => http.delete(`/api/v1/projects/${projectId}`),
  archive: (projectId: number) =>
    http.post<Project>(`/api/v1/projects/${projectId}/archive`).then((r) => r.data),
  unarchive: (projectId: number) =>
    http.post<Project>(`/api/v1/projects/${projectId}/unarchive`).then((r) => r.data),
  trash: (teamId: number) =>
    http.get<TrashedProject[]>(`/api/v1/teams/${teamId}/trash`).then((r) => r.data),
  restore: (projectId: number) =>
    http.post<Project>(`/api/v1/projects/${projectId}/restore`).then((r) => r.data),
  /** 영구 삭제. confirmName에 프로젝트 이름을 똑같이 */
  purge: (projectId: number, confirmName: string) =>
    http.post(`/api/v1/projects/${projectId}/purge`, { confirmName }),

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
