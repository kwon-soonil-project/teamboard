import { http } from './http'

/**
 * 문서·작업 댓글 API (/api/v1/projects/{projectId}/comments).
 * 권한: 읽기·쓰기 VIEWER 이상, 고치기는 작성자만, 삭제는 작성자나 MANAGER.
 */

export type CommentTargetType = 'TASK' | 'DOCUMENT'

export interface CommentUser {
  userId: number
  name: string | null
  profileImageUrl: string | null
  accountType: 'HUMAN' | 'AGENT' | null
}

export interface Comment {
  id: number
  projectId: number
  targetType: CommentTargetType
  targetId: number
  parentId: number | null
  author: CommentUser
  /** 삭제된 댓글(답글이 남아 자리만 있는 경우)은 null */
  content: string | null
  mentions: CommentUser[]
  edited: boolean
  deleted: boolean
  createdAt: string
  editedAt: string | null
  /** 최상위 댓글의 답글(오래된 순). 답글에서는 빈 목록 */
  replies: Comment[]
}

export const MAX_COMMENT_LENGTH = 5000

const base = (projectId: number) => `/api/v1/projects/${projectId}/comments`

export const commentApi = {
  list: (projectId: number, targetType: CommentTargetType, targetId: number) =>
    http.get<Comment[]>(base(projectId), { params: { targetType, targetId } }).then((r) => r.data),
  counts: (projectId: number, targetType: CommentTargetType) =>
    http
      .get<Record<string, number>>(`${base(projectId)}/counts`, { params: { targetType } })
      .then((r) => r.data),
  create: (
    projectId: number,
    body: {
      targetType: CommentTargetType
      targetId: number
      content: string
      parentId?: number | null
      mentionIds?: number[]
    },
  ) => http.post<Comment>(base(projectId), body).then((r) => r.data),
  update: (
    projectId: number,
    commentId: number,
    body: { content: string; mentionIds?: number[] },
  ) => http.patch<Comment>(`${base(projectId)}/${commentId}`, body).then((r) => r.data),
  remove: (projectId: number, commentId: number) =>
    http.delete(`${base(projectId)}/${commentId}`).then(() => undefined),
}

export interface Mentionable {
  userId: number
  name: string | null
}

/**
 * 본문에 `@이름` 으로 적힌 멤버 id 를 찾습니다. 긴 이름부터 맞춰서 "김철수"가 "김철"로도 잡히지 않게 합니다.
 */
export function findMentionIds(text: string, members: Mentionable[]): number[] {
  let rest = text
  const ids: number[] = []
  const named = members
    .filter((m): m is Mentionable & { name: string } => !!m.name)
    .sort((a, b) => b.name.length - a.name.length)
  for (const m of named) {
    const token = `@${m.name}`
    if (rest.includes(token)) {
      ids.push(m.userId)
      rest = rest.split(token).join(' ')
    }
  }
  return ids
}

/** 화면에 그릴 조각. 멘션된 사람의 `@이름` 만 강조합니다(HTML 로 넣지 않음). */
export function splitMentions(
  text: string,
  mentions: CommentUser[],
): { text: string; mention: boolean }[] {
  const tokens = mentions
    .map((m) => m.name)
    .filter((n): n is string => !!n)
    .sort((a, b) => b.length - a.length)
    .map((n) => `@${n}`)
  if (!tokens.length) return [{ text, mention: false }]
  const escaped = tokens.map((t) => t.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'))
  return text
    .split(new RegExp(`(${escaped.join('|')})`, 'g'))
    .filter((s) => s !== '')
    .map((s) => ({ text: s, mention: tokens.includes(s) }))
}
