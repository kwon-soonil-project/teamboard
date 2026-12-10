import { http } from './http'

/** 시각은 서버 시간대(Asia/Seoul) 기준 'YYYY-MM-DDTHH:mm:ss' 문자열입니다. */
export type LocalDateTime = string

export type AttendeeResponse = 'PENDING' | 'ACCEPTED' | 'DECLINED' | 'TENTATIVE'
export type EditScope = 'THIS' | 'FOLLOWING' | 'ALL'
export type Frequency = 'DAILY' | 'WEEKLY' | 'MONTHLY'
export type DayOfWeek =
  'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY'

export interface Recurrence {
  frequency: Frequency
  interval?: number
  daysOfWeek?: DayOfWeek[]
  /** 반복 끝날(포함), 'YYYY-MM-DD' */
  until: string
  /** 응답에만 있음 */
  rrule?: string
}

const DAY_LABEL: Record<DayOfWeek, string> = {
  MONDAY: '월',
  TUESDAY: '화',
  WEDNESDAY: '수',
  THURSDAY: '목',
  FRIDAY: '금',
  SATURDAY: '토',
  SUNDAY: '일',
}
const DAY_ORDER = Object.keys(DAY_LABEL) as DayOfWeek[]

/** 반복 규칙을 읽기 쉬운 문장으로. 예: "매주 월·수요일 (~2027-01-31)", "2주마다 금요일", "매일" */
export function recurrenceLabel(r: Recurrence | null | undefined): string {
  if (!r) return '없음'
  const n = r.interval && r.interval > 1 ? r.interval : 1
  const unit = {
    DAILY: ['매일', '일마다'],
    WEEKLY: ['매주', '주마다'],
    MONTHLY: ['매월', '개월마다'],
  }[r.frequency] as [string, string]
  let text = n === 1 ? unit[0] : `${n}${unit[1]}`
  const days = DAY_ORDER.filter((d) => r.daysOfWeek?.includes(d))
  if (r.frequency === 'WEEKLY' && days.length)
    text += ` ${days.map((d) => DAY_LABEL[d]).join('·')}요일`
  return r.until ? `${text} (~${r.until})` : text
}

export const RESPONSE_LABEL: Record<AttendeeResponse, string> = {
  PENDING: '응답 전',
  ACCEPTED: '참석',
  DECLINED: '불참',
  TENTATIVE: '미정',
}

/** '2026-12-10T14:00:00' → '2026-12-10 14:00' */
export function formatMeetingTime(value: LocalDateTime | null | undefined): string {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

/** 목록·캘린더용 회차 한 개 */
export interface MeetingOccurrence {
  meetingId: number
  projectId: number
  /** 회차 구분 값. 이 회차만 바꾸거나 취소할 때 occurrence 로 보냅니다. */
  originalStartAt: LocalDateTime
  startAt: LocalDateTime
  endAt: LocalDateTime
  title: string
  location: string | null
  meetingUrl: string | null
  recurring: boolean
  modified: boolean
  cancelled: boolean
  minutesDocumentId: number | null
  myResponse: AttendeeResponse | null
  version: number
}

export interface MeetingDetail {
  id: number
  projectId: number
  title: string
  agenda: string | null
  location: string | null
  meetingUrl: string | null
  startAt: LocalDateTime
  endAt: LocalDateTime
  recurrence: Recurrence | null
  minutesDocumentId: number | null
  createdBy: number
  version: number
  attendees: { userId: number; response: AttendeeResponse; respondedAt: LocalDateTime | null }[]
  exceptions: {
    originalStartAt: LocalDateTime
    startAt: LocalDateTime | null
    endAt: LocalDateTime | null
    cancelled: boolean
    title: string | null
    minutesDocumentId: number | null
  }[]
  /** occurrence 를 지정해 조회했을 때 그 회차의 실제 값 */
  occurrence: {
    originalStartAt: LocalDateTime
    startAt: LocalDateTime
    endAt: LocalDateTime
    title: string
    agenda: string | null
    location: string | null
    meetingUrl: string | null
    cancelled: boolean
    modified: boolean
    /** 이 회차의 회의록 (회차 전용이 없으면 회의 전체의 회의록) */
    minutesDocumentId: number | null
  } | null
}

export interface MeetingCreateRequest {
  title: string
  agenda?: string | null
  location?: string | null
  meetingUrl?: string | null
  startAt: LocalDateTime
  endAt: LocalDateTime
  recurrence?: Recurrence | null
  attendeeIds?: number[]
}

/** null/생략한 항목은 바꾸지 않습니다. version 필수. */
export interface MeetingUpdateRequest extends Partial<MeetingCreateRequest> {
  version: number
  removeRecurrence?: boolean
}

const base = (projectId: number) => `/api/v1/projects/${projectId}/meetings`

export async function listMeetings(projectId: number, from: LocalDateTime, to: LocalDateTime) {
  const { data } = await http.get<MeetingOccurrence[]>(base(projectId), { params: { from, to } })
  return data
}

export async function getMeeting(projectId: number, meetingId: number, occurrence?: LocalDateTime) {
  const { data } = await http.get<MeetingDetail>(`${base(projectId)}/${meetingId}`, {
    params: { occurrence },
  })
  return data
}

export async function createMeeting(projectId: number, req: MeetingCreateRequest) {
  const { data } = await http.post<MeetingDetail>(base(projectId), req)
  return data
}

export async function updateMeeting(
  projectId: number,
  meetingId: number,
  req: MeetingUpdateRequest,
  scope?: EditScope,
  occurrence?: LocalDateTime,
) {
  const { data } = await http.patch<MeetingDetail>(`${base(projectId)}/${meetingId}`, req, {
    params: { scope, occurrence },
  })
  return data
}

export async function deleteMeeting(
  projectId: number,
  meetingId: number,
  scope?: EditScope,
  occurrence?: LocalDateTime,
) {
  await http.delete(`${base(projectId)}/${meetingId}`, { params: { scope, occurrence } })
}

export async function respondMeeting(
  projectId: number,
  meetingId: number,
  response: Exclude<AttendeeResponse, 'PENDING'>,
) {
  const { data } = await http.put<MeetingDetail>(`${base(projectId)}/${meetingId}/response`, {
    response,
  })
  return data
}

/** 회의록 연결/해제. 반복 회의는 occurrence 를 주면 그 회차에만 연결합니다. */
export async function linkMinutes(
  projectId: number,
  meetingId: number,
  documentId: number | null,
  occurrence?: LocalDateTime,
) {
  const { data } = await http.put<MeetingDetail>(
    `${base(projectId)}/${meetingId}/minutes`,
    { documentId },
    { params: { occurrence } },
  )
  return data
}

/** 회의록 작성: 회의 정보로 채운 문서를 만들고 연결합니다. 이미 있으면 409 MEETING_MINUTES_EXISTS. */
export async function createMinutes(
  projectId: number,
  meetingId: number,
  occurrence?: LocalDateTime,
) {
  const { data } = await http.post<MeetingDetail>(`${base(projectId)}/${meetingId}/minutes`, null, {
    params: { occurrence },
  })
  return data
}

/** 내 회의: 내가 참석자인 모든 프로젝트의 회차 */
export interface MyMeeting {
  projectName: string
  meeting: MeetingOccurrence
}

export async function listMyMeetings(from: LocalDateTime, to: LocalDateTime) {
  const { data } = await http.get<MyMeeting[]>('/api/v1/users/me/meetings', {
    params: { from, to },
  })
  return data
}
