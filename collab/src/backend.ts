import type { CollabConfig } from './config.ts'

/** Spring 내부 API(/internal/**) 클라이언트. 모든 요청에 X-Internal-Secret 헤더를 붙입니다. */

export interface AuthResult {
  userId: number
  documentId: number
  projectId: number
  readOnly: boolean
}

export interface StoredState {
  documentId: number
  title: string
  /** Yjs 업데이트(base64). 한 번도 편집하지 않은 문서는 null */
  state: string | null
  /** state 가 없을 때 시작 내용으로 쓸 Markdown (템플릿 등) */
  markdown: string | null
}

export class BackendError extends Error {
  readonly status?: number
  constructor(message: string, status?: number) {
    super(message)
    this.status = status
  }
}

export class BackendClient {
  private readonly config: CollabConfig
  constructor(config: CollabConfig) {
    this.config = config
  }

  private async request(method: string, path: string, body?: unknown): Promise<Response> {
    try {
      return await fetch(`${this.config.backendUrl}${path}`, {
        method,
        headers: {
          'X-Internal-Secret': this.config.internalSecret,
          ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
        },
        body: body === undefined ? undefined : JSON.stringify(body),
        signal: AbortSignal.timeout(this.config.requestTimeoutMs),
      })
    } catch (e) {
      throw new BackendError(`백엔드에 연결하지 못했습니다: ${(e as Error).message}`)
    }
  }

  /** 접속권 확인. 거부되면 null */
  async authenticate(token: string, documentName: string): Promise<AuthResult | null> {
    const res = await this.request('POST', '/internal/collab/auth', { token, documentName })
    if (res.status === 403 || res.status === 400) return null
    if (!res.ok) throw new BackendError(`접속권 확인 실패 (${res.status})`, res.status)
    return (await res.json()) as AuthResult
  }

  /** 저장된 상태. 문서가 없거나 삭제됐으면 null */
  async loadState(documentId: number): Promise<StoredState | null> {
    const res = await this.request('GET', `/internal/documents/${documentId}/state`)
    if (res.status === 404) return null
    if (!res.ok) throw new BackendError(`문서 불러오기 실패 (${res.status})`, res.status)
    return (await res.json()) as StoredState
  }

  async storeState(documentId: number, state: Uint8Array, markdown: string, editorIds: number[]): Promise<void> {
    const res = await this.request('PUT', `/internal/documents/${documentId}/state`, {
      state: Buffer.from(state).toString('base64'),
      markdown,
      editorIds,
    })
    if (!res.ok) throw new BackendError(`문서 저장 실패 (${res.status})`, res.status)
  }
}
