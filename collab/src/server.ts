import { timingSafeEqual } from 'node:crypto'
import type { IncomingMessage, ServerResponse } from 'node:http'
import { Server, type Hocuspocus } from '@hocuspocus/server'
import * as Y from 'yjs'
import { BackendClient } from './backend.ts'
import type { CollabConfig } from './config.ts'
import { FRAGMENT_NAME, markdownToFragment, replaceFragment, ydocToMarkdown } from './markdown.ts'

/**
 * 문서 공동 편집 동기화 서버.
 *
 * 역할 분담 (설계 문서 기준)
 * - 이 서버: Yjs 문서 동기화와 접속자 표시(awareness)만 맡습니다.
 * - Spring: 접속 권한 확인과 문서 저장(Yjs 상태 + Markdown 스냅샷), 버전 기록을 맡습니다.
 *
 * 접속 흐름
 * 1. 브라우저가 Spring REST(POST /api/v1/projects/{p}/documents/{d}/collab-ticket)로 접속권을 받습니다.
 * 2. 문서 이름 `doc-{documentId}`, token = 접속권으로 이 서버에 접속합니다.
 * 3. onAuthenticate 가 Spring 에 접속권을 확인받고, VIEWER 면 읽기 전용으로 엽니다.
 *
 * Spring 이 부르는 엔드포인트 (X-Internal-Secret 필요)
 * - POST /internal/documents/{name}/flush   : 메모리의 문서를 지금 바로 저장("버전 저장" 직전)
 * - POST /internal/documents/{name}/replace : 내용을 통째로 바꾸고 저장(버전 복원) body {state?, markdown?, editorId?}
 */

export interface CollabContext {
  userId: number | null
  documentId: number | null
}

export function parseDocumentName(name: string): number | null {
  const m = /^doc-(\d+)$/.exec(name)
  return m ? Number(m[1]) : null
}

export function createCollabServer(config: CollabConfig, backend = new BackendClient(config)) {
  /** 지난 저장 뒤 문서를 고친 사용자들 (문서 이름 → userId, 마지막이 가장 최근) */
  const editors = new Map<string, number[]>()

  const server = new Server<CollabContext>({
    name: 'teamboard-collab',
    port: config.port,
    quiet: true,
    // 마지막 편집 후 2초, 편집이 이어져도 최대 10초마다 저장 훅을 부릅니다.
    debounce: 2_000,
    maxDebounce: 10_000,

    async onRequest({ request, response, instance }) {
      const url = new URL(request.url ?? '/', 'http://localhost')
      if (url.pathname === '/health') {
        sendJson(response, 200, {
          status: 'UP',
          service: 'teamboard-collab',
          documents: instance.getDocumentsCount(),
          connections: instance.getConnectionsCount(),
        })
        // 응답을 직접 보냈으니 기본 처리를 멈춥니다.
        return Promise.reject()
      }

      const m = /^\/internal\/documents\/([^/]+)\/(flush|replace)$/.exec(url.pathname)
      if (m) {
        await handleInternal(request, response, instance, decodeURIComponent(m[1]!), m[2] as 'flush' | 'replace')
        return Promise.reject()
      }
    },

    async onAuthenticate({ token, documentName, connectionConfig }) {
      if (config.devAllowAll) {
        return { userId: null, documentId: parseDocumentName(documentName) }
      }
      const result = await backend.authenticate(token, documentName)
      if (!result) {
        throw new Error('문서에 접속할 권한이 없습니다.')
      }
      connectionConfig.readOnly = result.readOnly
      return { userId: result.userId, documentId: result.documentId }
    },

    async onLoadDocument({ documentName, document }) {
      const documentId = parseDocumentName(documentName)
      if (documentId === null) {
        if (config.devAllowAll) return document
        throw new Error(`알 수 없는 문서 이름: ${documentName}`)
      }
      // 불러오기에 실패하면 예외를 던져 접속을 끊습니다. 빈 문서로 열었다가 저장해 내용을 덮어쓰지 않기 위해서입니다.
      const stored = await backend.loadState(documentId)
      if (!stored) {
        throw new Error(`문서가 없거나 삭제되었습니다: ${documentName}`)
      }
      if (stored.state) {
        Y.applyUpdate(document, Buffer.from(stored.state, 'base64'))
      } else if (stored.markdown) {
        markdownToFragment(stored.markdown, document.getXmlFragment(FRAGMENT_NAME))
      }
      return document
    },

    async onChange({ documentName, context }) {
      if (context?.userId != null) {
        const list = editors.get(documentName) ?? []
        if (list.at(-1) !== context.userId) list.push(context.userId)
        editors.set(documentName, list)
      }
    },

    async onStoreDocument({ documentName, document }) {
      const documentId = parseDocumentName(documentName)
      if (documentId === null) return
      const editorIds = editors.get(documentName) ?? []
      editors.delete(documentName)
      try {
        await backend.storeState(documentId, Y.encodeStateAsUpdate(document), ydocToMarkdown(document), editorIds)
      } catch (e) {
        // 다음 저장 때 다시 시도하도록 편집자 목록을 되돌립니다.
        editors.set(documentName, [...editorIds, ...(editors.get(documentName) ?? [])])
        console.error(`[collab] ${documentName} 저장 실패:`, (e as Error).message)
        throw e
      }
    },
  })

  async function handleInternal(
    request: IncomingMessage,
    response: ServerResponse,
    instance: Hocuspocus<CollabContext>,
    documentName: string,
    action: 'flush' | 'replace',
  ) {
    if (request.method !== 'POST') return sendJson(response, 405, { message: 'POST 만 허용합니다.' })
    if (!secretMatches(request.headers['x-internal-secret'], config.internalSecret)) {
      return sendJson(response, 401, { message: 'unauthorized' })
    }
    const documentId = parseDocumentName(documentName)
    if (documentId === null) return sendJson(response, 400, { message: '문서 이름은 doc-{id} 형식이어야 합니다.' })

    try {
      if (action === 'flush') {
        // 열려 있지 않은 문서는 DB 값이 최신이라 할 일이 없습니다.
        if (instance.documents.has(documentName)) {
          const conn = await instance.openDirectConnection(documentName, { userId: null, documentId })
          await conn.disconnect() // 즉시 저장 훅을 부릅니다.
        }
        return sendJson(response, 200, { flushed: true })
      }

      const body = (await readJson(request)) as { state?: string | null; markdown?: string | null; editorId?: number | null }
      const source = new Y.Doc()
      if (body.state) {
        Y.applyUpdate(source, Buffer.from(body.state, 'base64'))
      } else if (body.markdown) {
        markdownToFragment(body.markdown, source.getXmlFragment(FRAGMENT_NAME))
      }
      const conn = await instance.openDirectConnection(documentName, { userId: body.editorId ?? null, documentId })
      if (body.editorId != null) editors.set(documentName, [...(editors.get(documentName) ?? []), body.editorId])
      await conn.transact((doc) => {
        replaceFragment(doc.getXmlFragment(FRAGMENT_NAME), source.getXmlFragment(FRAGMENT_NAME))
      })
      await conn.disconnect()
      return sendJson(response, 200, { replaced: true })
    } catch (e) {
      console.error(`[collab] ${action} ${documentName} 실패:`, (e as Error).message)
      return sendJson(response, 502, { message: (e as Error).message })
    }
  }

  return server
}

function sendJson(response: ServerResponse, status: number, body: unknown) {
  response.writeHead(status, { 'Content-Type': 'application/json' })
  response.end(JSON.stringify(body))
}

function secretMatches(given: string | string[] | undefined, expected: string): boolean {
  if (typeof given !== 'string') return false
  const a = Buffer.from(given)
  const b = Buffer.from(expected)
  return a.length === b.length && timingSafeEqual(a, b)
}

async function readJson(request: IncomingMessage): Promise<unknown> {
  const chunks: Buffer[] = []
  let size = 0
  for await (const chunk of request) {
    size += (chunk as Buffer).length
    if (size > 50 * 1024 * 1024) throw new Error('요청 본문이 너무 큽니다.')
    chunks.push(chunk as Buffer)
  }
  return chunks.length ? JSON.parse(Buffer.concat(chunks).toString('utf8')) : {}
}
