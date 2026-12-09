import assert from 'node:assert/strict'
import { createServer as createHttpServer, type IncomingMessage, type Server } from 'node:http'
import type { AddressInfo } from 'node:net'
import { after, before, beforeEach, describe, it } from 'node:test'

import { Client } from '@modelcontextprotocol/sdk/client/index.js'
import { InMemoryTransport } from '@modelcontextprotocol/sdk/inMemory.js'

import { TeamBoardClient } from '../src/api.ts'
import { loadConfig } from '../src/config.ts'
import { createServer } from '../src/server.ts'

/** 가짜 TeamBoard 백엔드: 요청을 기록하고 경로별로 준비한 응답을 돌려줍니다. */
interface Recorded { method: string; path: string; query: Record<string, string>; body: unknown; auth: string | undefined }
type Reply = { status?: number; body?: unknown }
type Handler = (req: Recorded) => Reply

let http: Server
let baseUrl: string
let routes: Map<string, Handler>
let calls: Recorded[]

function route(method: string, path: string, h: Handler | Reply): void {
  routes.set(`${method} ${path}`, typeof h === 'function' ? h : () => h)
}

async function readBody(req: IncomingMessage): Promise<unknown> {
  const chunks: Buffer[] = []
  for await (const c of req) chunks.push(c as Buffer)
  const s = Buffer.concat(chunks).toString()
  return s ? JSON.parse(s) : undefined
}

before(async () => {
  http = createHttpServer(async (req, res) => {
    const url = new URL(req.url!, 'http://x')
    const rec: Recorded = {
      method: req.method!,
      path: url.pathname.replace(/^\/api\/v1/, ''),
      query: Object.fromEntries(url.searchParams),
      body: await readBody(req),
      auth: req.headers.authorization,
    }
    calls.push(rec)
    const h = routes.get(`${rec.method} ${rec.path}`)
    const reply = h ? h(rec) : { status: 404, body: { code: 'NOT_FOUND', message: '없음' } }
    res.writeHead(reply.status ?? 200, { 'Content-Type': 'application/json' })
    res.end(reply.body === undefined ? '' : JSON.stringify(reply.body))
  })
  await new Promise<void>((r) => http.listen(0, '127.0.0.1', r))
  baseUrl = `http://127.0.0.1:${(http.address() as AddressInfo).port}`
})

after(() => new Promise<void>((r) => http.close(() => r())))

let client: Client

beforeEach(async () => {
  routes = new Map()
  calls = []
  const api = new TeamBoardClient(loadConfig({ TEAMBOARD_URL: `${baseUrl}/`, TEAMBOARD_API_KEY: 'tb_agent_abc_secret' }))
  const server = createServer(api)
  const [a, b] = InMemoryTransport.createLinkedPair()
  client = new Client({ name: 'test', version: '0' })
  await Promise.all([server.connect(a), client.connect(b)])
})

async function call(name: string, args: Record<string, unknown> = {}) {
  const r = await client.callTool({ name, arguments: args })
  const text = (r.content as { type: string; text: string }[])[0]!.text
  return { isError: r.isError === true, data: JSON.parse(text) }
}

describe('teamboard-mcp', () => {
  it('설정이 없으면 알려 준다', () => {
    assert.throws(() => loadConfig({}), /TEAMBOARD_URL, TEAMBOARD_API_KEY/)
  })

  it('도구 목록을 내놓고 읽기 도구에는 readOnlyHint 가 있다', async () => {
    const { tools } = await client.listTools()
    const names = tools.map((t) => t.name)
    for (const n of ['whoami', 'list_projects', 'get_project_overview', 'list_tasks', 'move_task', 'create_meeting',
      'read_document', 'update_document', 'append_to_document', 'list_comments', 'add_comment', 'list_activities', 'list_notifications']) {
      assert.ok(names.includes(n), n)
    }
    assert.equal(tools.find((t) => t.name === 'list_tasks')!.annotations?.readOnlyHint, true)
    assert.equal(tools.find((t) => t.name === 'update_document')!.annotations?.destructiveHint, true)
  })

  it('API 키를 Bearer 로 보내고 /api/v1 아래를 부른다', async () => {
    route('GET', '/users/me', { body: { id: 7, name: '리뷰 봇' } })
    const r = await call('whoami')
    assert.deepEqual(r.data, { id: 7, name: '리뷰 봇' })
    assert.equal(calls[0]!.auth, 'Bearer tb_agent_abc_secret')
  })

  it('list_projects 는 팀마다 프로젝트를 모은다', async () => {
    route('GET', '/teams', { body: [{ id: 1 }, { id: 2 }] })
    route('GET', '/teams/1/projects', { body: [{ id: 10, myRole: 'EDITOR' }] })
    route('GET', '/teams/2/projects', { body: [{ id: 20, myRole: 'VIEWER' }] })
    const r = await call('list_projects')
    assert.deepEqual(r.data.map((x: { id: number }) => x.id), [10, 20])
  })

  it('list_tasks 는 필터를 쿼리로 보낸다', async () => {
    route('GET', '/projects/3/tasks', { body: [] })
    await call('list_tasks', { projectId: 3, status: 'TODO', assigneeId: 7 })
    assert.deepEqual(calls[0]!.query, { status: 'TODO', assigneeId: '7' })
  })

  it('add_comment 는 댓글 본문·답글·멘션을 POST 한다', async () => {
    route('POST', '/projects/3/comments', (req) => ({ status: 201, body: { id: 9, ...(req.body as object) } }))
    await call('add_comment', { projectId: 3, targetType: 'TASK', targetId: 5, content: '@봇 확인', mentionIds: [7] })
    assert.deepEqual(calls.at(-1)!.body, { targetType: 'TASK', targetId: 5, content: '@봇 확인', mentionIds: [7] })
  })

  it('list_comments 는 대상을 쿼리로 보낸다', async () => {
    route('GET', '/projects/3/comments', { body: [] })
    await call('list_comments', { projectId: 3, targetType: 'DOCUMENT', targetId: 4 })
    assert.deepEqual(calls.at(-1)!.query, { targetType: 'DOCUMENT', targetId: '4' })
  })

  it('list_activities 는 프로젝트가 있으면 프로젝트 활동을, 없으면 내 전체 활동을 부른다', async () => {
    route('GET', '/projects/3/activities', { body: { items: [], nextCursor: null } })
    route('GET', '/activities', { body: { items: [], nextCursor: null } })
    await call('list_activities', { projectId: 3, targetType: 'TASK', targetId: 5, before: 40 })
    assert.deepEqual(calls.at(-1)!.query, { before: '40', targetType: 'TASK', targetId: '5' })
    await call('list_activities', { size: 10 })
    assert.equal(calls.at(-1)!.path, '/activities')
    assert.deepEqual(calls.at(-1)!.query, { size: '10' })
  })

  it('move_task 는 version 이 없으면 먼저 읽고 status 로 PATCH 한다', async () => {
    route('GET', '/projects/3/tasks/5', { body: { id: 5, version: 4, assigneeIds: [] } })
    route('PATCH', '/projects/3/tasks/5/status', (req) => ({ body: { id: 5, ...(req.body as object) } }))
    const r = await call('move_task', { projectId: 3, taskId: 5, status: 'DONE' })
    assert.equal(r.isError, false)
    assert.deepEqual(calls[1]!.body, { status: 'DONE', version: 4 })
  })

  it('update_task 는 null 로 지우고 안 준 필드는 보내지 않는다', async () => {
    route('PATCH', '/projects/3/tasks/5', { body: {} })
    await call('update_task', { projectId: 3, taskId: 5, version: 2, dueDate: null, title: '새 제목' })
    assert.deepEqual(calls[0]!.body, { dueDate: null, title: '새 제목', version: 2 })
  })

  it('assign_task 는 기존 담당자에 더하고 뺀다', async () => {
    route('GET', '/projects/3/tasks/5', { body: { id: 5, version: 1, assigneeIds: [1, 2] } })
    route('PATCH', '/projects/3/tasks/5', { body: {} })
    await call('assign_task', { projectId: 3, taskId: 5, add: [7], remove: [1] })
    assert.deepEqual(calls[1]!.body, { version: 1, assigneeIds: [2, 7] })
  })

  it('409 는 오류 결과와 다시 시도 안내로 돌려준다', async () => {
    route('PUT', '/projects/3/documents/9/markdown', {
      status: 409, body: { code: 'DOCUMENT_CHANGED', message: '다른 사람이 먼저 고쳤습니다.', details: { revision: 'b2c3', markdown: '# 최신' } },
    })
    const r = await call('update_document', { projectId: 3, documentId: 9, markdown: '# 새 내용', baseRevision: 'a1b2' })
    assert.equal(r.isError, true)
    assert.equal(r.data.status, 409)
    assert.equal(r.data.code, 'DOCUMENT_CHANGED')
    assert.deepEqual(r.data.details, { revision: 'b2c3', markdown: '# 최신' })
    assert.deepEqual(calls[0]!.body, { markdown: '# 새 내용', baseRevision: 'a1b2' })
    assert.match(r.data.hint, /다시 읽고/)
  })

  it('403 은 역할 안내를 붙인다', async () => {
    route('POST', '/projects/3/tasks', { status: 403, body: { code: 'FORBIDDEN', message: '권한 없음' } })
    const r = await call('create_task', { projectId: 3, title: '테스트' })
    assert.equal(r.isError, true)
    assert.match(r.data.hint, /VIEWER/)
  })

  it('잘못된 입력은 백엔드를 부르기 전에 막는다', async () => {
    const r = await client.callTool({ name: 'list_calendar', arguments: { projectId: 3, from: '12/01', to: '2026-12-31' } })
    assert.equal(r.isError, true)
    assert.equal(calls.length, 0)
  })

  it('get_project_overview 는 마감 지난 작업과 곧 마감인 작업을 나눈다', async () => {
    const d = (n: number) => {
      const t = new Date()
      t.setUTCDate(t.getUTCDate() + n)
      return t.toISOString().slice(0, 10)
    }
    route('GET', '/projects/3', { body: { id: 3, name: 'P' } })
    route('GET', '/projects/3/tasks', {
      body: [
        { id: 1, title: 'a', status: 'TODO', dueDate: d(-2), assigneeIds: [] },
        { id: 2, title: 'b', status: 'IN_PROGRESS', dueDate: d(3), assigneeIds: [] },
        { id: 3, title: 'c', status: 'DONE', dueDate: d(-5), assigneeIds: [] },
        { id: 4, title: 'd', status: 'TODO', dueDate: null, assigneeIds: [] },
      ],
    })
    route('GET', '/projects/3/milestones', { body: [] })
    route('GET', '/projects/3/meetings', { body: [{ meetingId: 1, cancelled: false }, { meetingId: 2, cancelled: true }] })
    const r = await call('get_project_overview', { projectId: 3 })
    assert.deepEqual(r.data.taskCounts, { TODO: 2, IN_PROGRESS: 1, REVIEW: 0, DONE: 1 })
    assert.deepEqual(r.data.overdue.map((t: { id: number }) => t.id), [1])
    assert.deepEqual(r.data.dueWithin7Days.map((t: { id: number }) => t.id), [2])
    assert.equal(r.data.upcomingMeetings.length, 1)
  })

  it('서버에 못 붙으면 연결 오류로 알려 준다', async () => {
    const api = new TeamBoardClient({ baseUrl: 'http://127.0.0.1:1', apiKey: 'k' })
    const [a, b] = InMemoryTransport.createLinkedPair()
    const c = new Client({ name: 't', version: '0' })
    await Promise.all([createServer(api).connect(a), c.connect(b)])
    const r = await c.callTool({ name: 'whoami', arguments: {} })
    assert.equal(r.isError, true)
    assert.match((r.content as { text: string }[])[0]!.text, /NETWORK_ERROR/)
  })
})
