import { http } from '@/api/http'

/** 문서 기능 REST API (/api/v1/projects/{projectId}/documents ...) */

/** 카테고리 코드. 기본 PLAN/DESIGN/DEV/MEETING/ETC 와 팀이 추가한 C1, C2 ... */
export type DocumentCategory = string

/** 기본 카테고리 이름. 팀이 바꾼 이름은 categoryApi 로 받습니다. */
export const CATEGORY_LABELS: Record<string, string> = {
  PLAN: '기획',
  DESIGN: '설계',
  DEV: '개발',
  MEETING: '회의',
  ETC: '기타',
}

export interface DocumentSummary {
  id: number
  parentId: number | null
  title: string
  category: DocumentCategory
  sortOrder: number
  authorId: number
  lastEditorId: number | null
  createdAt: string
  updatedAt: string
  contentUpdatedAt: string | null
}

export interface DocumentListItem extends DocumentSummary {
  commentCount: number
}

export interface DocumentDetail extends DocumentSummary {
  projectId: number
  content: string | null
  version: number
  canEdit: boolean
  canDelete: boolean
}

export interface CollabTicket {
  token: string
  documentName: string
  readOnly: boolean
  expiresAt: string
}

export interface RevisionSummary {
  revisionNo: number
  title: string
  editorId: number | null
  changeNote: string | null
  autoSaved: boolean
  createdAt: string
}

export interface RevisionDetail extends RevisionSummary {
  content: string | null
}

export interface DocumentTemplate {
  id: number
  name: string
  description: string | null
  category: DocumentCategory
  content: string
  builtIn: boolean
}

export interface Attachment {
  id: number
  documentId: number
  fileName: string
  contentType: string
  size: number
  uploaderId: number
  createdAt: string
  downloadUrl: string
}

/** 첨부 1개당 최대 크기 (서버와 같은 값) */
export const MAX_ATTACHMENT_SIZE = 20 * 1024 * 1024

const base = (projectId: number) => `/api/v1/projects/${projectId}/documents`

export const documentApi = {
  list: (projectId: number, params?: { category?: DocumentCategory; q?: string }) =>
    http.get<DocumentListItem[]>(base(projectId), { params }).then((r) => r.data),
  get: (projectId: number, docId: number) =>
    http.get<DocumentDetail>(`${base(projectId)}/${docId}`).then((r) => r.data),
  create: (
    projectId: number,
    body: { title: string; category: DocumentCategory; parentId?: number | null; templateId?: number | null },
  ) => http.post<DocumentDetail>(base(projectId), body).then((r) => r.data),
  update: (projectId: number, docId: number, body: { title?: string; category?: DocumentCategory; version: number }) =>
    http.patch<DocumentDetail>(`${base(projectId)}/${docId}`, body).then((r) => r.data),
  move: (projectId: number, docId: number, body: { parentId: number | null; sortOrder: number }) =>
    http.patch<DocumentDetail>(`${base(projectId)}/${docId}/move`, body).then((r) => r.data),
  remove: (projectId: number, docId: number) => http.delete(`${base(projectId)}/${docId}`),
  collabTicket: (projectId: number, docId: number) =>
    http.post<CollabTicket>(`${base(projectId)}/${docId}/collab-ticket`).then((r) => r.data),
  exportUrl: (projectId: number, docId: number) => `${base(projectId)}/${docId}/export`,

  revisions: (projectId: number, docId: number) =>
    http.get<RevisionSummary[]>(`${base(projectId)}/${docId}/revisions`).then((r) => r.data),
  revision: (projectId: number, docId: number, revisionNo: number) =>
    http.get<RevisionDetail>(`${base(projectId)}/${docId}/revisions/${revisionNo}`).then((r) => r.data),
  saveRevision: (projectId: number, docId: number, changeNote?: string) =>
    http.post<RevisionSummary>(`${base(projectId)}/${docId}/revisions`, { changeNote }).then((r) => r.data),
  restoreRevision: (projectId: number, docId: number, revisionNo: number) =>
    http
      .post<RevisionSummary>(`${base(projectId)}/${docId}/revisions/${revisionNo}/restore`)
      .then((r) => r.data),

  templates: (projectId: number) =>
    http.get<DocumentTemplate[]>(`/api/v1/projects/${projectId}/document-templates`).then((r) => r.data),
  saveAsTemplate: (
    projectId: number,
    body: { name: string; category: DocumentCategory; description?: string; sourceDocumentId: number },
  ) => http.post<DocumentTemplate>(`/api/v1/projects/${projectId}/document-templates`, body).then((r) => r.data),

  attachments: (projectId: number, docId: number) =>
    http.get<Attachment[]>(`${base(projectId)}/${docId}/attachments`).then((r) => r.data),
  upload: (projectId: number, docId: number, file: File) => {
    const form = new FormData()
    form.append('file', file)
    return http
      .post<Attachment>(`${base(projectId)}/${docId}/attachments`, form, { timeout: 120_000 })
      .then((r) => r.data)
  },
  /** 인증 헤더가 필요해 blob 으로 받아 저장합니다. */
  download: async (projectId: number, attachment: Attachment) => {
    const res = await http.get<Blob>(attachment.downloadUrl, { responseType: 'blob', timeout: 120_000 })
    const url = URL.createObjectURL(res.data)
    const a = document.createElement('a')
    a.href = url
    a.download = attachment.fileName
    a.click()
    URL.revokeObjectURL(url)
  },
  removeAttachment: (projectId: number, attachmentId: number) =>
    http.delete(`/api/v1/projects/${projectId}/attachments/${attachmentId}`),
}

export interface CategoryOption {
  code: DocumentCategory
  name: string
  builtIn: boolean
  sortOrder: number
}

/** 팀별 문서 카테고리 */
export const categoryApi = {
  listForProject: (projectId: number) =>
    http.get<CategoryOption[]>(`/api/v1/projects/${projectId}/document-categories`).then((r) => r.data),
  listForTeam: (teamId: number) =>
    http.get<CategoryOption[]>(`/api/v1/teams/${teamId}/document-categories`).then((r) => r.data),
  create: (teamId: number, name: string) =>
    http.post<CategoryOption>(`/api/v1/teams/${teamId}/document-categories`, { name }).then((r) => r.data),
  rename: (teamId: number, code: string, name: string) =>
    http.patch<CategoryOption>(`/api/v1/teams/${teamId}/document-categories/${code}`, { name }).then((r) => r.data),
}

/** 카테고리 이름 찾기: 팀 목록 → 기본 이름 → 코드 그대로 */
export function categoryLabel(code: string, options: CategoryOption[] = []): string {
  return options.find((o) => o.code === code)?.name ?? CATEGORY_LABELS[code] ?? code
}

/** 평평한 목록 → 한 단계 트리 */
export type DocumentTreeNode<T extends DocumentSummary = DocumentSummary> = T & { children: T[] }

export function buildTree<T extends DocumentSummary>(docs: T[]): DocumentTreeNode<T>[] {
  const roots: DocumentTreeNode<T>[] = docs.filter((d) => d.parentId === null).map((d) => ({ ...d, children: [] as T[] }))
  const byId = new Map(roots.map((r) => [r.id, r]))
  for (const d of docs) {
    if (d.parentId === null) continue
    const parent = byId.get(d.parentId)
    // 검색·필터로 부모가 빠졌으면 최상위에 보여 줍니다.
    if (parent) parent.children.push(d)
    else roots.push({ ...d, children: [] })
  }
  return roots
}

/** collab 서버 WebSocket 주소. 개발 중에는 Vite 프록시(/collab)를 씁니다. */
export function collabUrl(): string {
  const configured = import.meta.env.VITE_COLLAB_WS_URL as string | undefined
  if (configured) return configured
  const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  return `${proto}//${window.location.host}/collab`
}
