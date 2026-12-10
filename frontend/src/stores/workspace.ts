import { computed, ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { teamsApi, type Team } from '@/api/teams'
import { useAuthStore } from '@/stores/auth'
import { hasRole, projectsApi, type Project, type ProjectRole } from '@/api/projects'

/**
 * 로그인 없이 화면만 볼 때(VITE_DEV_SKIP_AUTH=true) 백엔드 호출이 실패하면 쓰는 예시 데이터.
 * UI 작업용이며 운영 빌드에서는 쓰지 않습니다.
 */
const devDemo = import.meta.env.DEV && import.meta.env.VITE_DEV_SKIP_AUTH === 'true'
const demoTeams = [
  {
    id: 1,
    name: '캡스톤 디자인 3조',
    description: null,
    ownerId: 1,
    myRole: 'OWNER',
    createdAt: '',
  },
  {
    id: 2,
    name: '사이드 프로젝트',
    description: null,
    ownerId: 1,
    myRole: 'MEMBER',
    createdAt: '',
  },
] satisfies Team[]
function demoProject(id: number, teamId = 1, name = '스마트 출석 앱'): Project {
  return {
    id,
    teamId,
    name,
    description: null,
    status: 'IN_PROGRESS',
    startDate: '2026-11-01',
    endDate: '2026-12-31',
    createdBy: 1,
    createdAt: '',
    updatedAt: '',
    myRole: 'MANAGER',
    memberRole: 'MANAGER',
    archived: false,
  }
}
const demoProjects: Record<number, Project[]> = {
  1: [demoProject(1), demoProject(2, 1, '중간 발표 준비')],
  2: [demoProject(3, 2, '포트폴리오 사이트')],
}

/**
 * 내 팀·프로젝트 목록과 "지금 보고 있는" 팀·프로젝트, 그리고 그 프로젝트에서의 내 역할.
 * 레이아웃(상단바·사이드바)은 teams, projectsOfCurrentTeam, currentTeam, currentProject 를 읽고,
 * 다른 화면은 can('EDITOR') 처럼 내 역할로 버튼을 숨깁니다. 최종 판단은 항상 서버가 합니다.
 */
export const useWorkspaceStore = defineStore('workspace', () => {
  const teams = ref<Team[]>([])
  /** 팀별로 불러온 "내가 멤버인" 프로젝트 */
  const projectsByTeam = ref<Record<number, Project[]>>({})
  /** 지금 보고 있는 프로젝트 상세 (내 역할 포함) */
  const project = ref<Project | null>(null)
  const projectError = ref<number | null>(null)

  const currentTeamId = ref<number | null>(null)
  const currentProjectId = ref<number | null>(null)

  const currentTeam = computed(() => teams.value.find((t) => t.id === currentTeamId.value) ?? null)
  const currentProject = computed(() =>
    project.value && project.value.id === currentProjectId.value ? project.value : null,
  )
  const projectsOfCurrentTeam = computed(() =>
    currentTeamId.value == null ? [] : (projectsByTeam.value[currentTeamId.value] ?? []),
  )
  const myProjectRole = computed<ProjectRole | null>(() => currentProject.value?.myRole ?? null)

  function can(min: ProjectRole) {
    return hasRole(myProjectRole.value, min)
  }

  async function loadTeams() {
    try {
      teams.value = await teamsApi.list()
    } catch (e) {
      if (!devDemo) throw e
      teams.value = demoTeams
    }
  }

  async function loadProjects(teamId: number) {
    try {
      projectsByTeam.value[teamId] = await projectsApi.listInTeam(teamId)
    } catch (e) {
      if (!devDemo) throw e
      projectsByTeam.value[teamId] = demoProjects[teamId] ?? []
    }
  }

  async function loadProject(projectId: number) {
    projectError.value = null
    try {
      project.value = await projectsApi.get(projectId)
    } catch (e) {
      if (devDemo) {
        project.value =
          Object.values(demoProjects)
            .flat()
            .find((p) => p.id === projectId) ?? demoProject(projectId)
        return
      }
      project.value = null
      projectError.value = (e as { response?: { status?: number } }).response?.status ?? 0
      throw e
    }
  }

  /** 라우트가 바뀔 때 레이아웃이 부릅니다. 프로젝트 화면이면 그 프로젝트의 팀도 같이 맞춥니다. */
  async function syncFromRoute(params: { teamId?: number | null; projectId?: number | null }) {
    // 로그인 전(첫 진입·로그인 화면)에는 부르지 않습니다. 401이 로그인 이동과 겹치지 않게 합니다.
    if (!devDemo && !useAuthStore().isLoggedIn) return
    currentProjectId.value = params.projectId ?? null
    if (params.projectId != null) {
      if (project.value?.id !== params.projectId) {
        await loadProject(params.projectId).catch(() => undefined)
      }
      if (project.value) currentTeamId.value = project.value.teamId
    } else if (params.teamId != null) {
      currentTeamId.value = params.teamId
    }
    if (!teams.value.length) await loadTeams().catch(() => undefined)
    if (currentTeamId.value != null && !projectsByTeam.value[currentTeamId.value]) {
      await loadProjects(currentTeamId.value).catch(() => undefined)
    }
  }

  function reset() {
    teams.value = []
    projectsByTeam.value = {}
    project.value = null
  }

  // 로그아웃 뒤 다른 계정으로 로그인하면(새로고침 없이) 이전 계정의 프로젝트·역할이 남지 않게 비웁니다.
  const auth = useAuthStore()
  watch(
    () => auth.user?.id ?? null,
    (now, before) => {
      if (now !== before) reset()
    },
  )

  return {
    teams,
    project,
    projectError,
    currentTeam,
    currentProject,
    projectsOfCurrentTeam,
    myProjectRole,
    can,
    loadTeams,
    loadProjects,
    loadProject,
    syncFromRoute,
    reset,
  }
})
