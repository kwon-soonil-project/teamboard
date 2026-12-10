import type { McpServer } from '@modelcontextprotocol/sdk/server/mcp.js'
import type { CallToolResult } from '@modelcontextprotocol/sdk/types.js'
import { z } from 'zod'

import { ApiError, type TeamBoardClient } from './api.ts'

/*
 * TeamBoard 를 에이전트 도구로 감쌉니다.
 * 권한은 서버가 판단합니다(에이전트 키 = 프로젝트 EDITOR 또는 VIEWER). 여기서는 요청을 만들고 결과·오류를 읽기 좋게 돌려줄 뿐입니다.
 * 낙관적 잠금(version)이 필요한 수정은 version 을 안 주면 최신 값을 먼저 읽어서 채웁니다.
 */

const id = z.number().int().positive()
const date = z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'YYYY-MM-DD 형식')
const dateTime = z.string().regex(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2})?$/, 'YYYY-MM-DDTHH:mm:ss 형식(시간대 없이, 서버 시간 기준)')
const taskStatus = z.enum(['TODO', 'IN_PROGRESS', 'REVIEW', 'DONE'])
const taskPriority = z.enum(['LOW', 'MEDIUM', 'HIGH', 'URGENT'])
// 기본 PLAN/DESIGN/DEV/MEETING/ETC, 팀이 추가한 카테고리는 C1, C2 ... (list_document_categories 로 확인)
const docCategory = z.string().max(20).describe('문서 카테고리 코드: PLAN, DESIGN, DEV, MEETING, ETC 또는 팀이 추가한 C1, C2 ...')
const commentTarget = z.enum(['TASK', 'DOCUMENT'])
const attendeeResponse = z.enum(['ACCEPTED', 'DECLINED', 'TENTATIVE'])
const recurrence = z.object({
  frequency: z.enum(['DAILY', 'WEEKLY', 'MONTHLY']),
  interval: z.number().int().min(1).optional().describe('몇 주기마다 (기본 1)'),
  daysOfWeek: z.array(z.enum(['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'])).optional()
    .describe('WEEKLY 일 때 요일'),
  until: date.describe('반복 종료일(포함)'),
})

interface Versioned { version: number }
interface Task extends Versioned { id: number; status: string; dueDate: string | null; title: string; assigneeIds: number[] }
interface Milestone { id: number; name: string; dueDate: string | null; progress: number; status: string }
interface Team { id: number; name: string }
interface Project { id: number; teamId: number; name: string; myRole: string }
interface MeetingOccurrence { cancelled: boolean }
interface DocMarkdown { revision: string; markdown: string }

const READ = { readOnlyHint: true, openWorldHint: false } as const
const WRITE = { readOnlyHint: false, destructiveHint: false, openWorldHint: false } as const

function ok(data: unknown): CallToolResult {
  return { content: [{ type: 'text', text: JSON.stringify(data ?? { ok: true }, null, 2) }] }
}

function fail(e: unknown): CallToolResult {
  if (!(e instanceof ApiError)) throw e
  const hint: Record<number, string> = {
    0: 'TeamBoard 서버 주소(TEAMBOARD_URL)와 네트워크를 확인하세요.',
    401: 'API 키가 없거나 끊겼습니다. 팀 관리자에게 새 키를 받아야 합니다.',
    403: '이 에이전트의 역할로는 할 수 없는 일입니다(VIEWER 이거나 에이전트에게 막힌 기능).',
    404: '대상이 없거나 이 에이전트가 그 프로젝트의 멤버가 아닙니다.',
    409: '그 사이 다른 사람이 먼저 고쳤습니다. 최신 내용을 다시 읽고 반영해서 다시 시도하세요.',
    429: '요청이 너무 많습니다. 잠시 뒤 다시 시도하세요.',
  }
  const body = { status: e.status, code: e.code, message: e.message, details: e.details, hint: hint[e.status] }
  return { isError: true, content: [{ type: 'text', text: JSON.stringify(body, null, 2) }] }
}

/** 핸들러를 감싸 ApiError 를 도구 오류 결과로 바꿉니다. */
function run<A>(fn: (args: A) => Promise<unknown>): (args: A) => Promise<CallToolResult> {
  return async (args: A) => {
    try {
      return ok(await fn(args))
    } catch (e) {
      return fail(e)
    }
  }
}

/** undefined 인 키를 뺍니다(PATCH 에서 "안 바꿈" 과 null "지움" 을 구분하기 위해). */
function defined<T extends Record<string, unknown>>(o: T): Partial<T> {
  return Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined)) as Partial<T>
}

function today(): string {
  return new Date().toISOString().slice(0, 10)
}

function addDays(d: string, n: number): string {
  const t = new Date(`${d}T00:00:00Z`)
  t.setUTCDate(t.getUTCDate() + n)
  return t.toISOString().slice(0, 10)
}

export function registerTools(server: McpServer, api: TeamBoardClient): void {
  const p = (projectId: number) => `/projects/${projectId}`

  // ── 기본 ──────────────────────────────────────────────
  server.registerTool('whoami', {
    title: '내 계정',
    description: '이 API 키로 들어온 에이전트 계정 정보(id, 이름)를 봅니다. 담당자 지정 등에서 내 id 가 필요할 때 씁니다.',
    annotations: READ,
  }, run(() => api.get('/users/me')))

  server.registerTool('list_projects', {
    title: '프로젝트 목록',
    description: '이 에이전트가 멤버로 들어가 있는 프로젝트 목록과 내 역할(EDITOR/VIEWER)을 봅니다.',
    inputSchema: { teamId: id.optional().describe('특정 팀만 보려면 팀 id') },
    annotations: READ,
  }, run(async ({ teamId }) => {
    const teams = teamId ? [{ id: teamId } as Team] : await api.get<Team[]>('/teams')
    const result: Project[] = []
    for (const t of teams) result.push(...await api.get<Project[]>(`/teams/${t.id}/projects`))
    return result
  }))

  server.registerTool('list_project_members', {
    title: '프로젝트 멤버',
    description: '프로젝트 멤버의 id·이름·역할을 봅니다. 작업 담당자나 회의 참석자를 고를 때 씁니다.',
    inputSchema: { projectId: id },
    annotations: READ,
  }, run(({ projectId }) => api.get(`${p(projectId)}/members`)))

  server.registerTool('get_project_overview', {
    title: '프로젝트 현황',
    description: '프로젝트 정보, 작업 상태별 개수, 마감이 지난 작업, 7일 안에 마감인 작업, 마일스톤 진행률, 7일 안의 회의를 한 번에 봅니다.',
    inputSchema: { projectId: id },
    annotations: READ,
  }, run(async ({ projectId }) => {
    const from = today()
    const soon = addDays(from, 7)
    const [project, tasks, milestones, meetings] = await Promise.all([
      api.get(p(projectId)),
      api.get<Task[]>(`${p(projectId)}/tasks`),
      api.get<Milestone[]>(`${p(projectId)}/milestones`),
      api.get<MeetingOccurrence[]>(`${p(projectId)}/meetings`, { from: `${from}T00:00:00`, to: `${soon}T23:59:59` }),
    ])
    const open = tasks.filter((t) => t.status !== 'DONE')
    const brief = (t: Task) => ({ id: t.id, title: t.title, status: t.status, dueDate: t.dueDate, assigneeIds: t.assigneeIds })
    return {
      project,
      taskCounts: Object.fromEntries(['TODO', 'IN_PROGRESS', 'REVIEW', 'DONE'].map((s) => [s, tasks.filter((t) => t.status === s).length])),
      overdue: open.filter((t) => t.dueDate && t.dueDate < from).map(brief),
      dueWithin7Days: open.filter((t) => t.dueDate && t.dueDate >= from && t.dueDate <= soon).map(brief),
      milestones: milestones.map((m) => ({ id: m.id, name: m.name, dueDate: m.dueDate, progress: m.progress, status: m.status })),
      upcomingMeetings: meetings.filter((m) => !m.cancelled),
    }
  }))

  // ── 작업 ──────────────────────────────────────────────
  server.registerTool('list_tasks', {
    title: '작업 목록',
    description: '프로젝트의 작업을 봅니다. 상태·담당자·마일스톤·기간(from~to, 시작일/마감일이 겹치는 작업)으로 거를 수 있습니다.',
    inputSchema: {
      projectId: id,
      status: taskStatus.optional(),
      assigneeId: id.optional(),
      milestoneId: id.optional(),
      from: date.optional(),
      to: date.optional(),
    },
    annotations: READ,
  }, run(({ projectId, ...q }) => api.get(`${p(projectId)}/tasks`, q)))

  server.registerTool('list_my_tasks', {
    title: '내 작업',
    description: '모든 프로젝트에서 이 에이전트가 담당자인 끝나지 않은 작업을 봅니다.',
    annotations: READ,
  }, run(() => api.get('/users/me/tasks')))

  server.registerTool('get_task', {
    title: '작업 보기',
    description: '작업 하나의 상세(설명, 담당자, 날짜, version)를 봅니다.',
    inputSchema: { projectId: id, taskId: id },
    annotations: READ,
  }, run(({ projectId, taskId }) => api.get(`${p(projectId)}/tasks/${taskId}`)))

  server.registerTool('create_task', {
    title: '작업 만들기',
    description: '작업을 만듭니다. EDITOR 역할이 필요합니다.',
    inputSchema: {
      projectId: id,
      title: z.string().min(1).max(200),
      description: z.string().optional().describe('마크다운'),
      status: taskStatus.optional(),
      priority: taskPriority.optional(),
      startDate: date.optional(),
      dueDate: date.optional(),
      milestoneId: id.optional(),
      parentId: id.optional().describe('하위 작업이면 상위 작업 id'),
      assigneeIds: z.array(id).max(50).optional(),
    },
    annotations: WRITE,
  }, run(({ projectId, ...body }) => api.post(`${p(projectId)}/tasks`, defined(body))))

  server.registerTool('update_task', {
    title: '작업 고치기',
    description: '작업의 필드를 고칩니다. 준 필드만 바뀌고, description/milestoneId/startDate/dueDate 는 null 을 주면 지워집니다. '
      + 'version 을 안 주면 최신 값을 읽어 씁니다(다른 사람 수정을 덮지 않으려면 get_task 로 읽은 version 을 주세요).',
    inputSchema: {
      projectId: id,
      taskId: id,
      version: z.number().int().optional(),
      title: z.string().min(1).max(200).optional(),
      description: z.string().nullable().optional(),
      status: taskStatus.optional(),
      priority: taskPriority.optional(),
      startDate: date.nullable().optional(),
      dueDate: date.nullable().optional(),
      milestoneId: id.nullable().optional(),
      progress: z.number().int().min(0).max(100).optional(),
      assigneeIds: z.array(id).max(50).optional().describe('담당자 전체 목록(바꿔치기)'),
    },
    annotations: WRITE,
  }, run(async ({ projectId, taskId, version, ...fields }) => {
    const path = `${p(projectId)}/tasks/${taskId}`
    const v = version ?? (await api.get<Task>(path)).version
    return api.patch(path, { ...defined(fields), version: v })
  }))

  server.registerTool('move_task', {
    title: '작업 상태 옮기기',
    description: '작업을 칸반의 다른 상태(TODO → IN_PROGRESS → REVIEW → DONE)로 옮깁니다.',
    inputSchema: { projectId: id, taskId: id, status: taskStatus, version: z.number().int().optional() },
    annotations: WRITE,
  }, run(async ({ projectId, taskId, status, version }) => {
    const path = `${p(projectId)}/tasks/${taskId}`
    const v = version ?? (await api.get<Task>(path)).version
    return api.patch(`${path}/status`, { status, version: v })
  }))

  server.registerTool('assign_task', {
    title: '담당자 지정',
    description: '작업 담당자를 더하거나 뺍니다. add/remove 에 사용자 id 를 넣으세요(자신을 넣으려면 whoami 의 id).',
    inputSchema: {
      projectId: id,
      taskId: id,
      add: z.array(id).optional(),
      remove: z.array(id).optional(),
    },
    annotations: WRITE,
  }, run(async ({ projectId, taskId, add = [], remove = [] }) => {
    const path = `${p(projectId)}/tasks/${taskId}`
    const task = await api.get<Task>(path)
    const next = new Set(task.assigneeIds)
    add.forEach((u) => next.add(u))
    remove.forEach((u) => next.delete(u))
    return api.patch(path, { version: task.version, assigneeIds: [...next] })
  }))

  // ── 일정 ──────────────────────────────────────────────
  server.registerTool('list_milestones', {
    title: '마일스톤',
    description: '프로젝트 마일스톤과 진행률을 봅니다.',
    inputSchema: { projectId: id },
    annotations: READ,
  }, run(({ projectId }) => api.get(`${p(projectId)}/milestones`)))

  server.registerTool('list_calendar', {
    title: '일정(작업·마일스톤)',
    description: '기간 안의 작업과 마일스톤을 봅니다(최대 400일). 회의는 list_meetings 로 봅니다.',
    inputSchema: { projectId: id, from: date, to: date },
    annotations: READ,
  }, run(({ projectId, from, to }) => api.get(`${p(projectId)}/calendar`, { from, to })))

  // ── 회의 ──────────────────────────────────────────────
  server.registerTool('list_meetings', {
    title: '회의 목록',
    description: '기간 안의 회의를 회차별로 펼쳐서 봅니다(반복 회의는 회차마다 한 줄).',
    inputSchema: { projectId: id, from: dateTime, to: dateTime },
    annotations: READ,
  }, run(({ projectId, from, to }) => api.get(`${p(projectId)}/meetings`, { from, to })))

  server.registerTool('get_meeting', {
    title: '회의 보기',
    description: '회의 상세(안건, 참석자 응답, 반복 규칙, 회의록 문서 id)를 봅니다. 반복 회의의 특정 회차는 occurrence 에 그 회차 원래 시작 시각을 넣습니다.',
    inputSchema: { projectId: id, meetingId: id, occurrence: dateTime.optional() },
    annotations: READ,
  }, run(({ projectId, meetingId, occurrence }) => api.get(`${p(projectId)}/meetings/${meetingId}`, { occurrence })))

  server.registerTool('create_meeting', {
    title: '회의 잡기',
    description: '회의를 만듭니다. 시각은 시간대 없이 서버 시간 기준입니다. 반복이면 recurrence 를 넣습니다.',
    inputSchema: {
      projectId: id,
      title: z.string().min(1).max(200),
      startAt: dateTime,
      endAt: dateTime,
      agenda: z.string().max(20000).optional().describe('마크다운'),
      location: z.string().max(200).optional(),
      meetingUrl: z.string().max(500).optional(),
      attendeeIds: z.array(id).optional(),
      recurrence: recurrence.optional(),
    },
    annotations: WRITE,
  }, run(({ projectId, ...body }) => api.post(`${p(projectId)}/meetings`, defined(body))))

  server.registerTool('respond_meeting', {
    title: '참석 응답',
    description: '이 에이전트가 참석자인 회의에 참석 여부를 답합니다.',
    inputSchema: { projectId: id, meetingId: id, response: attendeeResponse },
    annotations: WRITE,
  }, run(({ projectId, meetingId, response }) => api.put(`${p(projectId)}/meetings/${meetingId}/response`, { response })))

  server.registerTool('link_meeting_minutes', {
    title: '회의록 연결',
    description: '회의에 회의록 문서를 연결합니다. 회의록은 먼저 create_document(category MEETING)로 만드세요.',
    inputSchema: { projectId: id, meetingId: id, documentId: id },
    annotations: WRITE,
  }, run(({ projectId, meetingId, documentId }) => api.put(`${p(projectId)}/meetings/${meetingId}/minutes`, { documentId })))

  // ── 문서 ──────────────────────────────────────────────
  server.registerTool('list_document_categories', {
    title: '문서 카테고리 목록',
    description: '프로젝트(의 팀)에서 쓰는 문서 카테고리 코드와 이름을 봅니다. 문서를 만들 때 category 에 코드를 넣으세요.',
    inputSchema: { projectId: id },
    annotations: READ,
  }, run(({ projectId }) => api.get(`${p(projectId)}/document-categories`)))

  server.registerTool('list_documents', {
    title: '문서 목록',
    description: '프로젝트 문서 목록(트리 구조는 parentId)을 봅니다. 분류나 검색어로 거를 수 있습니다.',
    inputSchema: { projectId: id, category: docCategory.optional(), q: z.string().optional() },
    annotations: READ,
  }, run(({ projectId, category, q }) => api.get(`${p(projectId)}/documents`, { category, q })))

  server.registerTool('read_document', {
    title: '문서 읽기',
    description: '문서 내용을 마크다운으로 읽습니다. 사람이 편집 중인 최신 내용까지 포함됩니다. 고칠 때 쓸 revision 도 함께 돌려줍니다.',
    inputSchema: { projectId: id, documentId: id },
    annotations: READ,
  }, run(({ projectId, documentId }) => api.get(`${p(projectId)}/documents/${documentId}/markdown`)))

  server.registerTool('create_document', {
    title: '문서 만들기',
    description: '새 문서를 만듭니다. markdown 으로 첫 내용을 넣을 수 있습니다.',
    inputSchema: {
      projectId: id,
      title: z.string().min(1).max(200),
      category: docCategory,
      markdown: z.string().optional(),
      parentId: id.optional().describe('하위 문서로 만들려면 상위 문서 id'),
    },
    annotations: WRITE,
  }, run(({ projectId, ...body }) => api.post(`${p(projectId)}/documents`, defined(body))))

  server.registerTool('update_document', {
    title: '문서 고치기',
    description: '문서 내용을 마크다운 전체로 바꿉니다. read_document 에서 받은 revision 을 baseRevision 으로 주세요. '
      + '그 뒤 다른 사람이 고쳤으면 실패하니 다시 읽고 합쳐서 시도하세요. 편집 중인 사람 화면에도 바로 반영됩니다. '
      + '끝에 내용을 덧붙이기만 할 때는 append_to_document 가 안전합니다.',
    inputSchema: { projectId: id, documentId: id, markdown: z.string(), baseRevision: z.string().min(1) },
    annotations: { ...WRITE, destructiveHint: true },
  }, run(({ projectId, documentId, markdown, baseRevision }) =>
    api.put<DocMarkdown>(`${p(projectId)}/documents/${documentId}/markdown`, { markdown, baseRevision })))

  server.registerTool('append_to_document', {
    title: '문서에 덧붙이기',
    description: '문서 끝에 마크다운을 덧붙입니다. 회의록·작업 일지처럼 기존 내용을 건드리지 않을 때 씁니다.',
    inputSchema: { projectId: id, documentId: id, markdown: z.string().min(1) },
    annotations: WRITE,
  }, run(({ projectId, documentId, markdown }) =>
    api.post<DocMarkdown>(`${p(projectId)}/documents/${documentId}/markdown/append`, { markdown })))

  // ── 댓글 ──────────────────────────────────────────────
  server.registerTool('list_comments', {
    title: '댓글 보기',
    description: '작업이나 문서에 달린 댓글과 답글(replies)을 오래된 순으로 봅니다.',
    inputSchema: { projectId: id, targetType: commentTarget, targetId: id.describe('작업 id 또는 문서 id') },
    annotations: READ,
  }, run(({ projectId, targetType, targetId }) => api.get(`${p(projectId)}/comments`, { targetType, targetId })))

  server.registerTool('add_comment', {
    title: '댓글 달기',
    description: '작업이나 문서에 댓글을 답니다. 답글은 parentId 에 댓글 id 를 주세요. '
      + '사람을 부르려면 본문에 @이름 을 쓰고 그 사람 id 를 mentionIds 에 넣으면 알림이 갑니다(list_project_members 로 id 확인). '
      + 'VIEWER 역할도 댓글은 쓸 수 있습니다.',
    inputSchema: {
      projectId: id,
      targetType: commentTarget,
      targetId: id.describe('작업 id 또는 문서 id'),
      content: z.string().min(1).max(5000),
      parentId: id.optional(),
      mentionIds: z.array(id).optional(),
    },
    annotations: WRITE,
  }, run(({ projectId, ...body }) => api.post(`${p(projectId)}/comments`, defined(body))))

  // ── 활동 기록 ──────────────────────────────────────────
  server.registerTool('list_activities', {
    title: '활동 기록 보기',
    description: '프로젝트에서 누가 언제 무엇을 바꿨는지 최신순으로 봅니다(작업·문서·회의·마일스톤·댓글·멤버). '
      + 'projectId 를 빼면 이 에이전트가 속한 모든 프로젝트의 최근 활동을 봅니다(projectName 포함). '
      + '다음 페이지는 결과의 nextCursor 를 before 로 넘기세요. 작업 하나의 이력은 targetType=TASK, targetId 로 거릅니다. '
      + 'actor.accountType 이 AGENT 면 에이전트가 한 일입니다.',
    inputSchema: {
      projectId: id.optional(),
      before: id.optional().describe('이전 결과의 nextCursor'),
      size: z.number().int().min(1).max(100).optional().describe('기본 30(전체 프로젝트는 20)'),
      targetType: z.enum(['PROJECT', 'TASK', 'MILESTONE', 'DOCUMENT', 'MEETING', 'MEMBER']).optional()
        .describe('projectId 가 있을 때만'),
      targetId: id.optional().describe('projectId 가 있을 때만'),
      actorId: id.optional().describe('이 사람이 한 일만 (projectId 가 있을 때만)'),
    },
    annotations: READ,
  }, run(({ projectId, before, size, ...filters }) => projectId
    ? api.get(`${p(projectId)}/activities`, { before, size, ...filters })
    : api.get('/activities', { before, size })))

  // ── 알림 ──────────────────────────────────────────────
  server.registerTool('list_notifications', {
    title: '알림함',
    description: '이 에이전트에게 온 알림(작업 배정, 회의 초대 등)을 봅니다.',
    inputSchema: {
      unreadOnly: z.boolean().optional(),
      page: z.number().int().min(0).optional(),
      size: z.number().int().min(1).max(100).optional(),
    },
    annotations: READ,
  }, run(({ unreadOnly, page, size }) => api.get('/notifications', { unread: unreadOnly, page, size })))
}
