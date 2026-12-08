import { reactive } from 'vue'

/**
 * 화면 확인용 예시 데이터 (프로젝트 1 "스마트 출석 앱").
 * 각 기능에서 API 를 붙이면 이 파일 대신 실제 응답을 쓰고, 다 바뀌면 파일을 지워 주세요.
 */

export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'REVIEW' | 'DONE'
export type Priority = 'HIGH' | 'MEDIUM' | 'LOW'

export interface Member {
  id: number
  name: string
  role: string
}

export interface MockDoc {
  id: number
  projectId: number
  title: string
  category: '기획' | '설계' | '개발' | '회의록'
  folder: string
  author: string
  updatedAt: string
  version: number
  content: string
}

export interface MockTask {
  id: number
  projectId: number
  title: string
  status: TaskStatus
  priority: Priority
  /** 담당자 여러 명. 첫 사람이 대표로 카드에 보입니다. */
  assignees: string[]
  startDate: string
  dueDate: string
  milestoneId: number
  /** 같은 열(status) 안 순서. 작을수록 위. 사이에 끼울 때는 두 값의 평균을 씁니다. */
  sortOrder: number
}

export interface MockMilestone {
  id: number
  projectId: number
  title: string
  dueDate: string
}

export interface MockMeeting {
  id: number
  projectId: number
  title: string
  date: string
  time: string
  place: string
}

export interface MockActivity {
  id: number
  projectId: number
  actor: string
  action: string
  target: string
  at: string
}

export const ME = '홍길동'

export const members: Member[] = [
  { id: 1, name: '홍길동', role: '팀장 · 백엔드' },
  { id: 2, name: '김민지', role: '프론트엔드' },
  { id: 3, name: '이서준', role: '백엔드' },
  { id: 4, name: '박하은', role: '기획 · 디자인' },
]

export const docs: MockDoc[] = [
  {
    id: 1,
    projectId: 1,
    title: '요구사항 정의서',
    category: '기획',
    folder: '기획',
    author: '박하은',
    updatedAt: '2026-12-07 16:20',
    version: 5,
    content: `# 요구사항 정의서

## 1. 개요
강의실에서 QR 코드로 출석을 체크하고, 교수와 학생이 출결 현황을 확인하는 모바일 웹 앱.

## 2. 사용자
- 학생: 출석 체크, 내 출결 조회, 공결 신청
- 교수: 강의별 QR 생성, 출결 현황 조회·수정, 엑셀 내보내기

## 3. 기능 요구사항
- FR-01 교수는 수업마다 1분간 유효한 QR 코드를 만든다.
- FR-02 학생은 QR을 찍어 출석하며, 위치가 강의실 반경 50m 안이어야 한다.
- FR-03 지각 기준(10분)을 넘기면 자동으로 지각 처리한다.
- FR-04 교수는 출결을 수동으로 수정할 수 있고 수정 이력이 남는다.

## 4. 비기능 요구사항
- 동시 접속 300명에서 출석 처리 1초 이내
- 개인정보(학번·위치)는 암호화해 저장`,
  },
  {
    id: 2,
    projectId: 1,
    title: '화면 설계서 (와이어프레임)',
    category: '설계',
    folder: '설계',
    author: '박하은',
    updatedAt: '2026-12-05 11:02',
    version: 3,
    content: `# 화면 설계서

## 학생
1. 로그인 → 2. 오늘 수업 목록 → 3. QR 스캔 → 4. 출석 완료

## 교수
1. 강의 선택 → 2. QR 생성(카운트다운) → 3. 실시간 출석 현황 → 4. 수정·내보내기

※ Figma 링크는 팀 드라이브 참고`,
  },
  {
    id: 3,
    projectId: 1,
    title: 'ERD 및 API 명세',
    category: '설계',
    folder: '설계',
    author: '이서준',
    updatedAt: '2026-12-06 21:45',
    version: 4,
    content: `# ERD 및 API 명세

## 테이블
- user(id, student_no, name, role)
- course(id, name, professor_id)
- session(id, course_id, starts_at, qr_token, qr_expires_at)
- attendance(id, session_id, user_id, status, checked_at)

## API
- POST /api/sessions/{id}/qr — QR 토큰 발급 (교수)
- POST /api/attendance — 출석 체크 (학생)
- GET  /api/courses/{id}/attendance — 출결 현황
- PATCH /api/attendance/{id} — 출결 수정 (교수)`,
  },
  {
    id: 4,
    projectId: 1,
    title: '개발 환경 세팅 가이드',
    category: '개발',
    folder: '개발',
    author: '홍길동',
    updatedAt: '2026-12-02 09:30',
    version: 2,
    content: `# 개발 환경 세팅

1. JDK 21, Node 22 설치
2. docker compose up -d 로 MySQL 실행
3. backend: ./gradlew bootRun
4. frontend: npm install && npm run dev

브랜치 규칙: feature/<기능명>, PR 은 리뷰어 1명 승인 후 머지`,
  },
  {
    id: 5,
    projectId: 1,
    title: '12/04 주간 회의록',
    category: '회의록',
    folder: '회의록',
    author: '김민지',
    updatedAt: '2026-12-04 18:10',
    version: 1,
    content: `# 12/04 주간 회의록

참석: 홍길동, 김민지, 이서준, 박하은

## 결정 사항
- QR 유효 시간 1분으로 확정
- 위치 인증은 2차 범위로 미룸 (중간 발표 이후)

## 할 일
- 김민지: QR 스캔 화면 12/10까지
- 이서준: 출석 API 12/09까지
- 박하은: 중간 발표 자료 초안 12/11까지`,
  },
]

export const milestones: MockMilestone[] = [
  { id: 1, projectId: 1, title: '기획·설계 완료', dueDate: '2026-12-05' },
  { id: 2, projectId: 1, title: '중간 발표 (MVP 시연)', dueDate: '2026-12-15' },
  { id: 3, projectId: 1, title: '최종 발표', dueDate: '2026-12-22' },
]

/** reactive: 작업 화면에서 드래그로 바꾼 상태가 개요·일정·홈에도 바로 반영됩니다. (새로고침하면 처음으로 돌아감) */
export const tasks = reactive<MockTask[]>([
  {
    id: 1,
    projectId: 1,
    title: '요구사항 정의서 작성',
    status: 'DONE',
    priority: 'HIGH',
    assignees: ['박하은'],
    startDate: '2026-11-24',
    dueDate: '2026-11-28',
    milestoneId: 1,
    sortOrder: 1,
  },
  {
    id: 2,
    projectId: 1,
    title: 'ERD 설계',
    status: 'DONE',
    priority: 'HIGH',
    assignees: ['이서준'],
    startDate: '2026-11-27',
    dueDate: '2026-12-03',
    milestoneId: 1,
    sortOrder: 2,
  },
  {
    id: 3,
    projectId: 1,
    title: '와이어프레임',
    status: 'DONE',
    priority: 'MEDIUM',
    assignees: ['박하은'],
    startDate: '2026-11-29',
    dueDate: '2026-12-05',
    milestoneId: 1,
    sortOrder: 3,
  },
  {
    id: 4,
    projectId: 1,
    title: '로그인 API (JWT)',
    status: 'REVIEW',
    priority: 'HIGH',
    assignees: ['홍길동'],
    startDate: '2026-12-03',
    dueDate: '2026-12-08',
    milestoneId: 2,
    sortOrder: 4,
  },
  {
    id: 5,
    projectId: 1,
    title: '출석 체크 API',
    status: 'IN_PROGRESS',
    priority: 'HIGH',
    assignees: ['이서준', '홍길동'],
    startDate: '2026-12-04',
    dueDate: '2026-12-09',
    milestoneId: 2,
    sortOrder: 5,
  },
  {
    id: 6,
    projectId: 1,
    title: 'QR 스캔 화면',
    status: 'IN_PROGRESS',
    priority: 'HIGH',
    assignees: ['김민지', '홍길동'],
    startDate: '2026-12-05',
    dueDate: '2026-12-10',
    milestoneId: 2,
    sortOrder: 6,
  },
  {
    id: 7,
    projectId: 1,
    title: 'QR 토큰 발급·만료 처리',
    status: 'IN_PROGRESS',
    priority: 'MEDIUM',
    assignees: ['홍길동'],
    startDate: '2026-12-07',
    dueDate: '2026-12-11',
    milestoneId: 2,
    sortOrder: 7,
  },
  {
    id: 8,
    projectId: 1,
    title: '교수용 출석 현황 화면',
    status: 'TODO',
    priority: 'MEDIUM',
    assignees: ['김민지'],
    startDate: '2026-12-10',
    dueDate: '2026-12-13',
    milestoneId: 2,
    sortOrder: 8,
  },
  {
    id: 9,
    projectId: 1,
    title: '중간 발표 자료',
    status: 'TODO',
    priority: 'HIGH',
    assignees: ['박하은', '김민지'],
    startDate: '2026-12-08',
    dueDate: '2026-12-11',
    milestoneId: 2,
    sortOrder: 9,
  },
  {
    id: 10,
    projectId: 1,
    title: '출결 엑셀 내보내기',
    status: 'TODO',
    priority: 'LOW',
    assignees: ['홍길동'],
    startDate: '2026-12-16',
    dueDate: '2026-12-19',
    milestoneId: 3,
    sortOrder: 10,
  },
  {
    id: 11,
    projectId: 1,
    title: '위치 인증 (반경 50m)',
    status: 'TODO',
    priority: 'LOW',
    assignees: ['이서준'],
    startDate: '2026-12-16',
    dueDate: '2026-12-20',
    milestoneId: 3,
    sortOrder: 11,
  },
])

export const meetings: MockMeeting[] = [
  {
    id: 1,
    projectId: 1,
    title: '주간 회의',
    date: '2026-12-04',
    time: '17:00',
    place: '공학관 302호',
  },
  {
    id: 2,
    projectId: 1,
    title: '주간 회의',
    date: '2026-12-11',
    time: '17:00',
    place: '공학관 302호',
  },
  { id: 3, projectId: 1, title: '발표 리허설', date: '2026-12-14', time: '19:00', place: 'Zoom' },
  {
    id: 4,
    projectId: 1,
    title: '주간 회의',
    date: '2026-12-18',
    time: '17:00',
    place: '공학관 302호',
  },
]

export const activities: MockActivity[] = [
  {
    id: 1,
    projectId: 1,
    actor: '김민지',
    action: '작업 상태를 "진행 중"으로 바꿨습니다',
    target: 'QR 스캔 화면',
    at: '2026-12-08 10:12',
  },
  {
    id: 2,
    projectId: 1,
    actor: '홍길동',
    action: '리뷰를 요청했습니다',
    target: '로그인 API (JWT)',
    at: '2026-12-08 09:40',
  },
  {
    id: 3,
    projectId: 1,
    actor: '홍길동',
    action: '작업을 시작했습니다',
    target: 'QR 토큰 발급·만료 처리',
    at: '2026-12-07 22:05',
  },
  {
    id: 4,
    projectId: 1,
    actor: '박하은',
    action: '문서를 수정했습니다 (v5)',
    target: '요구사항 정의서',
    at: '2026-12-07 16:20',
  },
  {
    id: 5,
    projectId: 1,
    actor: '이서준',
    action: '문서를 수정했습니다 (v4)',
    target: 'ERD 및 API 명세',
    at: '2026-12-06 21:45',
  },
  {
    id: 6,
    projectId: 1,
    actor: '박하은',
    action: '작업을 완료했습니다',
    target: '와이어프레임',
    at: '2026-12-05 11:05',
  },
  {
    id: 7,
    projectId: 1,
    actor: '김민지',
    action: '회의록을 올렸습니다',
    target: '12/04 주간 회의록',
    at: '2026-12-04 18:10',
  },
]

export const statusLabel: Record<TaskStatus, string> = {
  TODO: '할 일',
  IN_PROGRESS: '진행 중',
  REVIEW: '리뷰',
  DONE: '완료',
}

export const priorityLabel: Record<Priority, string> = { HIGH: '높음', MEDIUM: '보통', LOW: '낮음' }
export const priorityTag: Record<Priority, 'danger' | 'warning' | 'info'> = {
  HIGH: 'danger',
  MEDIUM: 'warning',
  LOW: 'info',
}

/** 예시 데이터의 "오늘". 마감 임박·지남 표시가 항상 같게 보이도록 고정합니다. */
export const TODAY = '2026-12-08'

/** 카드처럼 좁은 곳: "김민지" / "김민지 외 1명" */
export function assigneeShort(names: string[]): string {
  if (!names.length) return '미배정'
  return names.length === 1 ? names[0]! : `${names[0]} 외 ${names.length - 1}명`
}

/** 목록·툴팁처럼 넓은 곳: "김민지, 홍길동" */
export function assigneeFull(names: string[]): string {
  return names.length ? names.join(', ') : '미배정'
}

export function byProject<T extends { projectId: number }>(list: T[], projectId: number): T[] {
  return list.filter((item) => item.projectId === projectId)
}
