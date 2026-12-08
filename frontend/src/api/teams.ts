import type { AccountType } from './auth'
import { http } from './http'

export type TeamRole = 'OWNER' | 'ADMIN' | 'MEMBER'

export interface Team {
  id: number
  name: string
  description: string | null
  ownerId: number
  myRole: TeamRole
  createdAt: string
}

export interface TeamMember {
  userId: number
  name: string | null
  email: string | null
  role: TeamRole
  joinedAt: string
  accountType: AccountType
}

export type InvitationType = 'EMAIL' | 'LINK'

export interface Invitation {
  id: number
  teamId: number
  type: InvitationType
  email: string | null
  role: TeamRole
  token: string
  /** 프론트 초대 수락 경로 (/invite/{token}) */
  invitePath: string
  maxUses: number | null
  usedCount: number
  status: 'PENDING' | 'ACCEPTED' | 'EXPIRED' | 'REVOKED'
  expiresAt: string
  invitedBy: number
  createdAt: string
}

export interface CreateInvitationPayload {
  type: InvitationType
  email?: string
  role?: Exclude<TeamRole, 'OWNER'>
  expiresInDays?: number
  maxUses?: number
}

export interface InvitationPreview {
  teamId: number
  teamName: string
  role: TeamRole
  type: InvitationType
  inviterName: string | null
  usable: boolean
  alreadyMember: boolean
  expiresAt: string
}

export interface MyInvitation {
  token: string
  teamId: number
  teamName: string
  role: TeamRole
  inviterName: string | null
  expiresAt: string
}

const base = '/api/v1/teams'

export const teamsApi = {
  list: () => http.get<Team[]>(base).then((r) => r.data),
  create: (body: { name: string; description?: string }) =>
    http.post<Team>(base, body).then((r) => r.data),
  get: (teamId: number) => http.get<Team>(`${base}/${teamId}`).then((r) => r.data),
  update: (teamId: number, body: { name?: string; description?: string }) =>
    http.patch<Team>(`${base}/${teamId}`, body).then((r) => r.data),
  remove: (teamId: number) => http.delete(`${base}/${teamId}`),

  members: (teamId: number) =>
    http.get<TeamMember[]>(`${base}/${teamId}/members`).then((r) => r.data),
  /** role=OWNER면 소유권 이전 */
  changeRole: (teamId: number, userId: number, role: TeamRole) =>
    http.patch(`${base}/${teamId}/members/${userId}`, { role }),
  /** 본인 id면 탈퇴 */
  removeMember: (teamId: number, userId: number) =>
    http.delete(`${base}/${teamId}/members/${userId}`),

  invitations: (teamId: number) =>
    http.get<Invitation[]>(`${base}/${teamId}/invitations`).then((r) => r.data),
  invite: (teamId: number, body: CreateInvitationPayload) =>
    http.post<Invitation>(`${base}/${teamId}/invitations`, body).then((r) => r.data),
  revokeInvitation: (teamId: number, invitationId: number) =>
    http.delete(`${base}/${teamId}/invitations/${invitationId}`),
}

export const invitationsApi = {
  mine: () => http.get<MyInvitation[]>('/api/v1/invitations/me').then((r) => r.data),
  preview: (token: string) =>
    http.get<InvitationPreview>(`/api/v1/invitations/${token}`).then((r) => r.data),
  accept: (token: string) =>
    http
      .post<{ teamId: number; role: TeamRole }>(`/api/v1/invitations/${token}/accept`)
      .then((r) => r.data),
}
