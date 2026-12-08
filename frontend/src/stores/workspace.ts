import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

export interface TeamSummary {
  id: number
  name: string
}

export interface ProjectSummary {
  id: number
  teamId: number
  name: string
}

/**
 * 상단바의 팀·프로젝트 이동 메뉴가 쓰는 목록과 "지금 보고 있는" 팀·프로젝트.
 *
 * 지금은 화면 틀 확인용 예시 데이터입니다.
 * 팀·프로젝트 기능에서 API(GET /teams, GET /teams/{id}/projects)로 채우도록 바꿔 주세요.
 * 레이아웃은 teams, projectsOfCurrentTeam, currentTeam, currentProject 만 읽습니다.
 */
export const useWorkspaceStore = defineStore('workspace', () => {
  const teams = ref<TeamSummary[]>([
    { id: 1, name: '캡스톤 디자인 3조' },
    { id: 2, name: '사이드 프로젝트' },
  ])
  const projects = ref<ProjectSummary[]>([
    { id: 1, teamId: 1, name: '스마트 출석 앱' },
    { id: 2, teamId: 1, name: '중간 발표 준비' },
    { id: 3, teamId: 2, name: '포트폴리오 사이트' },
  ])

  const currentTeamId = ref<number | null>(null)
  const currentProjectId = ref<number | null>(null)

  const currentTeam = computed(() => teams.value.find((t) => t.id === currentTeamId.value) ?? null)
  const currentProject = computed(
    () => projects.value.find((p) => p.id === currentProjectId.value) ?? null,
  )
  const projectsOfCurrentTeam = computed(() =>
    projects.value.filter((p) => p.teamId === currentTeamId.value),
  )

  /** 라우트가 바뀔 때 레이아웃이 부릅니다. 프로젝트 화면이면 그 프로젝트의 팀도 같이 맞춥니다. */
  function syncFromRoute(params: { teamId?: number | null; projectId?: number | null }) {
    currentProjectId.value = params.projectId ?? null
    if (currentProject.value) {
      currentTeamId.value = currentProject.value.teamId
    } else if (params.teamId != null) {
      currentTeamId.value = params.teamId
    }
  }

  return {
    teams,
    projects,
    currentTeam,
    currentProject,
    projectsOfCurrentTeam,
    syncFromRoute,
  }
})
