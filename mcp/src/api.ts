import type { Config } from './config.ts'

/** 백엔드 오류 응답 {code, message, details} 를 담은 예외 */
export class ApiError extends Error {
  readonly status: number
  readonly code: string | undefined
  readonly details: unknown

  constructor(status: number, code: string | undefined, message: string, details?: unknown) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.details = details
  }
}

type Query = Record<string, string | number | boolean | undefined | null>

/** TeamBoard REST API(/api/v1) 를 에이전트 API 키로 부르는 얇은 클라이언트 */
export class TeamBoardClient {
  private readonly config: Config
  private readonly fetchImpl: typeof fetch

  constructor(config: Config, fetchImpl: typeof fetch = fetch) {
    this.config = config
    this.fetchImpl = fetchImpl
  }

  get<T>(path: string, query?: Query): Promise<T> {
    return this.request<T>('GET', path, undefined, query)
  }

  post<T>(path: string, body?: unknown, query?: Query): Promise<T> {
    return this.request<T>('POST', path, body, query)
  }

  put<T>(path: string, body?: unknown, query?: Query): Promise<T> {
    return this.request<T>('PUT', path, body, query)
  }

  patch<T>(path: string, body?: unknown, query?: Query): Promise<T> {
    return this.request<T>('PATCH', path, body, query)
  }

  async request<T>(method: string, path: string, body?: unknown, query?: Query): Promise<T> {
    const url = new URL(`${this.config.baseUrl}/api/v1${path}`)
    for (const [k, v] of Object.entries(query ?? {})) {
      if (v !== undefined && v !== null && v !== '') url.searchParams.set(k, String(v))
    }
    const headers: Record<string, string> = {
      Authorization: `Bearer ${this.config.apiKey}`,
      Accept: 'application/json',
      'User-Agent': 'teamboard-mcp/0.1',
    }
    if (body !== undefined) headers['Content-Type'] = 'application/json'

    let res: Response
    try {
      res = await this.fetchImpl(url, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
        signal: AbortSignal.timeout(30_000),
      })
    } catch (e) {
      throw new ApiError(0, 'NETWORK_ERROR', `TeamBoard 서버에 연결하지 못했습니다: ${(e as Error).message}`)
    }

    const text = await res.text()
    const json = text ? safeJson(text) : undefined
    if (!res.ok) {
      const err = (json ?? {}) as { code?: string; message?: string; details?: unknown }
      throw new ApiError(res.status, err.code, err.message ?? `${res.status} ${res.statusText}`, err.details)
    }
    return json as T
  }
}

function safeJson(text: string): unknown {
  try {
    return JSON.parse(text)
  } catch {
    return text
  }
}
