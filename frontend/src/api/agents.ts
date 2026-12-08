import { http } from './http'

export type AgentStatus = 'ACTIVE' | 'DISABLED' | 'REMOVED'

/** 팀의 AI 에이전트 팀원. 계정(userId)은 팀원·프로젝트 멤버 목록에 accountType 'AGENT' 로 나옵니다. */
export interface Agent {
  id: number
  userId: number
  name: string
  description: string | null
  status: AgentStatus
  createdBy: number
  createdAt: string
  activeKeyCount: number
  lastUsedAt: string | null
}

export interface AgentApiKey {
  id: number
  name: string
  /** tb_agent_{prefix}_... 의 앞부분. 키를 알아보는 용도 */
  prefix: string
  expiresAt: string | null
  lastUsedAt: string | null
  revokedAt: string | null
  createdBy: number
  createdAt: string
  active: boolean
}

/** apiKey 원문은 발급 응답에서 한 번만 옵니다. */
export interface IssuedApiKey {
  key: AgentApiKey
  apiKey: string
}

const base = (teamId: number) => `/api/v1/teams/${teamId}/agents`

export const agentsApi = {
  list: (teamId: number) => http.get<Agent[]>(base(teamId)).then((r) => r.data),
  create: (teamId: number, body: { name: string; description?: string }) =>
    http.post<Agent>(base(teamId), body).then((r) => r.data),
  update: (
    teamId: number,
    agentId: number,
    body: { name?: string; description?: string; status?: 'ACTIVE' | 'DISABLED' },
  ) => http.patch<Agent>(`${base(teamId)}/${agentId}`, body).then((r) => r.data),
  remove: (teamId: number, agentId: number) => http.delete(`${base(teamId)}/${agentId}`),

  keys: (teamId: number, agentId: number) =>
    http.get<AgentApiKey[]>(`${base(teamId)}/${agentId}/keys`).then((r) => r.data),
  issueKey: (teamId: number, agentId: number, body: { name: string; expiresInDays?: number }) =>
    http.post<IssuedApiKey>(`${base(teamId)}/${agentId}/keys`, body).then((r) => r.data),
  revokeKey: (teamId: number, agentId: number, keyId: number) =>
    http.delete(`${base(teamId)}/${agentId}/keys/${keyId}`),
}
