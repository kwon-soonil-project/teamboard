import { after, before, test } from 'node:test'
import assert from 'node:assert/strict'
import { createServer, type Server as HttpServer } from 'node:http'
import type { AddressInfo } from 'node:net'
import { HocuspocusProvider } from '@hocuspocus/provider'
import * as Y from 'yjs'
import { loadConfig } from '../src/config.ts'
import { createCollabServer } from '../src/server.ts'
import { FRAGMENT_NAME, markdownToFragment, ydocToMarkdown } from '../src/markdown.ts'

/** Spring 내부 API 를 흉내 내는 가짜 백엔드 */
const stored: { documentId: number; markdown: string; editorIds: number[]; state: string }[] = []
const SECRET = 'test-secret'
let backend: HttpServer

function startFakeBackend(): Promise<string> {
  backend = createServer(async (req, res) => {
    if (req.headers['x-internal-secret'] !== SECRET) {
      res.writeHead(401).end()
      return
    }
    let body = ''
    for await (const c of req) body += c
    const json = body ? JSON.parse(body) : {}
    const send = (status: number, data?: unknown) => {
      res.writeHead(status, { 'Content-Type': 'application/json' })
      res.end(data === undefined ? undefined : JSON.stringify(data))
    }
    if (req.url === '/internal/collab/auth') {
      const tokens: Record<string, { userId: number; readOnly: boolean }> = {
        editor: { userId: 7, readOnly: false },
        viewer: { userId: 8, readOnly: true },
      }
      const t = tokens[json.token]
      if (!t || json.documentName !== 'doc-1') return send(403)
      return send(200, { ...t, documentId: 1, projectId: 10 })
    }
    if (req.url === '/internal/documents/1/state' && req.method === 'GET') {
      const last = stored.at(-1)
      return send(200, { documentId: 1, title: 't', state: last?.state ?? null, markdown: '# 템플릿 제목\n\n본문' })
    }
    if (req.url === '/internal/documents/1/state' && req.method === 'PUT') {
      stored.push({ documentId: 1, ...json })
      return send(204)
    }
    send(404)
  })
  return new Promise((resolve) => backend.listen(0, () => resolve(`http://127.0.0.1:${(backend.address() as AddressInfo).port}`)))
}

let server: ReturnType<typeof createCollabServer>

before(async () => {
  const backendUrl = await startFakeBackend()
  server = createCollabServer({ ...loadConfig({}), port: 0, backendUrl, internalSecret: SECRET })
  await server.listen()
})

after(async () => {
  await server.destroy()
  backend.close()
})

function connect(token: string, name = 'doc-1') {
  const doc = new Y.Doc()
  const events = { authFailed: false }
  const provider = new HocuspocusProvider({
    url: server.webSocketURL,
    name,
    document: doc,
    token,
    onAuthenticationFailed: () => {
      events.authFailed = true
    },
  })
  return { doc, provider, events }
}

function waitFor(check: () => boolean, ms = 3000): Promise<void> {
  const start = Date.now()
  return new Promise((resolve, reject) => {
    const tick = () => {
      if (check()) return resolve()
      if (Date.now() - start > ms) return reject(new Error('시간 초과'))
      setTimeout(tick, 20)
    }
    tick()
  })
}

function internal(path: string, body?: unknown, secret = SECRET) {
  return fetch(`${server.httpURL}${path}`, {
    method: 'POST',
    headers: { 'X-Internal-Secret': secret, 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
}

test('공동 편집: 템플릿으로 시작, 편집 내용 동기화, 즉시 저장, 뷰어는 읽기 전용, 버전 복원', async () => {
  const a = connect('editor')
  await waitFor(() => a.provider.isSynced)
  assert.equal(ydocToMarkdown(a.doc), '# 템플릿 제목\n\n본문')

  const v = connect('viewer')
  await waitFor(() => v.provider.isSynced)

  // 편집자가 고치면 뷰어 화면에도 반영
  markdownToFragment('추가한 문단', a.doc.getXmlFragment(FRAGMENT_NAME))
  await waitFor(() => ydocToMarkdown(v.doc).includes('추가한 문단'))

  // 뷰어가 고친 내용은 서버가 받지 않음
  markdownToFragment('뷰어 낙서', v.doc.getXmlFragment(FRAGMENT_NAME))
  await new Promise((r) => setTimeout(r, 200))
  assert.ok(!ydocToMarkdown(a.doc).includes('뷰어 낙서'))

  // 즉시 저장 ("버전 저장" 직전에 Spring 이 부름)
  const flush = await internal('/internal/documents/doc-1/flush')
  assert.equal(flush.status, 200)
  const last = stored.at(-1)!
  assert.equal(last.markdown, '# 템플릿 제목\n\n본문\n\n추가한 문단')
  assert.deepEqual(last.editorIds, [7])

  // 버전 복원: 접속 중인 화면에 바로 반영되고 저장된다
  const replace = await internal('/internal/documents/doc-1/replace', { markdown: '# 예전 버전', editorId: 7 })
  assert.equal(replace.status, 200)
  await waitFor(() => ydocToMarkdown(a.doc) === '# 예전 버전')
  assert.equal(stored.at(-1)!.markdown, '# 예전 버전')

  // 비밀값이 틀리면 거부
  assert.equal((await internal('/internal/documents/doc-1/flush', undefined, 'wrong')).status, 401)

  a.provider.destroy()
  v.provider.destroy()
})

test('접속권이 없거나 다른 문서면 접속을 거부한다', async () => {
  const bad = connect('nope')
  await waitFor(() => bad.events.authFailed)
  bad.provider.destroy()

  const other = connect('editor', 'doc-2')
  await waitFor(() => other.events.authFailed)
  other.provider.destroy()
})
