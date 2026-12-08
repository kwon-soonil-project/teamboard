/**
 * 화면 확인용 예시 데이터. (UI 다듬기용, 실제 API 아님)
 * 각 기능 화면이 실제 API로 바뀌면 이 파일을 쓰는 곳도 함께 사라집니다.
 */

export interface SampleMember {
  id: number
  name: string
  color: string
}

export const members: SampleMember[] = [
  { id: 1, name: '김민준', color: '#409eff' },
  { id: 2, name: '이서연', color: '#67c23a' },
  { id: 3, name: '박지호', color: '#e6a23c' },
  { id: 4, name: '최유나', color: '#f56c6c' },
]

export const memberById = (id: number) => members.find((m) => m.id === id)

export type DocCategory = '기획' | '설계' | '개발' | '회의' | '기타'

export interface SampleDoc {
  id: number
  parentId: number | null
  title: string
  category: DocCategory
  authorId: number
  updatedAt: string
}

export const docs: SampleDoc[] = [
  {
    id: 1,
    parentId: null,
    title: '서비스 기획서',
    category: '기획',
    authorId: 1,
    updatedAt: '2026-12-07 21:14',
  },
  {
    id: 2,
    parentId: 1,
    title: '요구사항 정의',
    category: '기획',
    authorId: 2,
    updatedAt: '2026-12-06 18:02',
  },
  {
    id: 3,
    parentId: 1,
    title: '화면 흐름도',
    category: '기획',
    authorId: 4,
    updatedAt: '2026-12-05 11:40',
  },
  {
    id: 4,
    parentId: null,
    title: 'API 설계',
    category: '설계',
    authorId: 3,
    updatedAt: '2026-12-08 10:22',
  },
  {
    id: 5,
    parentId: null,
    title: 'DB 스키마',
    category: '설계',
    authorId: 3,
    updatedAt: '2026-12-04 16:55',
  },
  {
    id: 6,
    parentId: null,
    title: '개발 환경 세팅 가이드',
    category: '개발',
    authorId: 1,
    updatedAt: '2026-12-03 09:30',
  },
  {
    id: 7,
    parentId: null,
    title: '12/5 주간 회의록',
    category: '회의',
    authorId: 2,
    updatedAt: '2026-12-05 17:10',
  },
]

export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'REVIEW' | 'DONE'
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'

export interface SampleTask {
  id: number
  title: string
  status: TaskStatus
  priority: TaskPriority
  milestoneId: number
  assigneeIds: number[]
  startDate: string
  dueDate: string
  progress: number
}

export const tasks: SampleTask[] = [
  {
    id: 1,
    title: '요구사항 정의서 작성',
    status: 'DONE',
    priority: 'HIGH',
    milestoneId: 1,
    assigneeIds: [2],
    startDate: '2026-11-24',
    dueDate: '2026-11-28',
    progress: 100,
  },
  {
    id: 2,
    title: '화면 흐름도 그리기',
    status: 'DONE',
    priority: 'MEDIUM',
    milestoneId: 1,
    assigneeIds: [4],
    startDate: '2026-11-27',
    dueDate: '2026-12-03',
    progress: 100,
  },
  {
    id: 3,
    title: 'API 명세 작성',
    status: 'REVIEW',
    priority: 'HIGH',
    milestoneId: 2,
    assigneeIds: [3],
    startDate: '2026-12-02',
    dueDate: '2026-12-09',
    progress: 90,
  },
  {
    id: 4,
    title: '로그인·회원가입 구현',
    status: 'IN_PROGRESS',
    priority: 'URGENT',
    milestoneId: 2,
    assigneeIds: [1, 3],
    startDate: '2026-12-07',
    dueDate: '2026-12-12',
    progress: 40,
  },
  {
    id: 5,
    title: 'QR 출석 화면 디자인',
    status: 'IN_PROGRESS',
    priority: 'MEDIUM',
    milestoneId: 2,
    assigneeIds: [4],
    startDate: '2026-12-08',
    dueDate: '2026-12-15',
    progress: 20,
  },
  {
    id: 6,
    title: '비콘 연동 조사',
    status: 'TODO',
    priority: 'MEDIUM',
    milestoneId: 2,
    assigneeIds: [2],
    startDate: '2026-12-10',
    dueDate: '2026-12-18',
    progress: 0,
  },
  {
    id: 7,
    title: '교수용 대시보드',
    status: 'TODO',
    priority: 'LOW',
    milestoneId: 3,
    assigneeIds: [1],
    startDate: '2026-12-15',
    dueDate: '2026-12-26',
    progress: 0,
  },
  {
    id: 8,
    title: '중간 발표 자료 만들기',
    status: 'TODO',
    priority: 'HIGH',
    milestoneId: 3,
    assigneeIds: [2, 4],
    startDate: '2026-12-16',
    dueDate: '2026-12-19',
    progress: 0,
  },
]

export const statusLabels: Record<TaskStatus, string> = {
  TODO: '할 일',
  IN_PROGRESS: '진행 중',
  REVIEW: '검토',
  DONE: '완료',
}

export const priorityLabels: Record<
  TaskPriority,
  { label: string; type: 'info' | 'primary' | 'warning' | 'danger' }
> = {
  LOW: { label: '낮음', type: 'info' },
  MEDIUM: { label: '보통', type: 'primary' },
  HIGH: { label: '높음', type: 'warning' },
  URGENT: { label: '긴급', type: 'danger' },
}

export interface SampleMilestone {
  id: number
  name: string
  dueDate: string
}

export const milestones: SampleMilestone[] = [
  { id: 1, name: '기획 완료', dueDate: '2026-12-05' },
  { id: 2, name: '1차 개발', dueDate: '2026-12-19' },
  { id: 3, name: '중간 발표', dueDate: '2026-12-22' },
]

export interface SampleMeeting {
  id: number
  title: string
  date: string
  time: string
  recurring?: boolean
}

export const meetings: SampleMeeting[] = [
  { id: 1, title: '주간 회의', date: '2026-12-05', time: '14:00', recurring: true },
  { id: 2, title: '주간 회의', date: '2026-12-12', time: '14:00', recurring: true },
  { id: 3, title: '주간 회의', date: '2026-12-19', time: '14:00', recurring: true },
  { id: 4, title: '지도교수 면담', date: '2026-12-10', time: '16:30' },
  { id: 5, title: '발표 리허설', date: '2026-12-21', time: '19:00' },
]

export interface SampleActivity {
  id: number
  actorId: number
  text: string
  at: string
}

export const activities: SampleActivity[] = [
  { id: 1, actorId: 3, text: "작업 'API 명세 작성'을 검토로 옮겼어요", at: '2026-12-08 10:22' },
  { id: 2, actorId: 4, text: "작업 'QR 출석 화면 디자인'을 시작했어요", at: '2026-12-08 09:47' },
  { id: 3, actorId: 1, text: "문서 '서비스 기획서'를 고쳤어요", at: '2026-12-07 21:14' },
  {
    id: 4,
    actorId: 2,
    text: "회의 '지도교수 면담'을 12/10 16:30에 잡았어요",
    at: '2026-12-07 15:03',
  },
  { id: 5, actorId: 2, text: "문서 '12/5 주간 회의록'을 만들었어요", at: '2026-12-05 17:10' },
]

/** 예시 데이터 기준 '오늘' */
export const TODAY = '2026-12-08'
