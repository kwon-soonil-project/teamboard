import type { Milestone, Task } from '@/api/tasks'
import type { ProjectMember } from '@/api/projects'
import { members, milestones, tasks } from './projectData'

/**
 * 로그인 없이 화면만 볼 때(VITE_DEV_SKIP_AUTH=true) 작업 API 대신 쓰는 예시 데이터.
 * projectData.ts 의 예시를 실제 API 응답 모양으로 바꿉니다.
 */
export function demoTaskData(projectId: number) {
  const idOf = (name: string) => members.find((m) => m.name === name)?.id ?? 0
  const demoTasks: Task[] = tasks
    .filter((t) => t.projectId === projectId)
    .map((t, i, all) => ({
      id: t.id,
      projectId: t.projectId,
      milestoneId: t.milestoneId,
      parentId: null,
      title: t.title,
      description: null,
      status: t.status,
      priority: t.priority,
      startDate: t.startDate,
      dueDate: t.dueDate,
      progress: t.status === 'DONE' ? 100 : 0,
      sortOrder: t.sortOrder,
      assigneeIds: t.assignees.map(idOf),
      assignees: t.assignees.map((name) => ({ userId: idOf(name), name, profileImageUrl: null })),
      labels: [],
      documents: [],
      // 예시: 이 작업 시작 전에 끝나는 가장 가까운 앞 작업을 선행 작업으로
      predecessorIds: all
        .slice(0, i)
        .filter((p) => (p.dueDate ?? '') < (t.startDate ?? ''))
        .slice(-1)
        .map((p) => p.id),
      createdBy: 1,
      version: 0,
      createdAt: '',
      updatedAt: '',
    }))
  const demoMilestones: Milestone[] = milestones
    .filter((m) => m.projectId === projectId)
    .map((m) => ({
      id: m.id,
      projectId: m.projectId,
      name: m.title,
      description: null,
      dueDate: m.dueDate,
      status: 'OPEN',
      taskCount: 0,
      doneTaskCount: 0,
      progress: 0,
      createdBy: 1,
      version: 0,
    }))
  const demoMembers: ProjectMember[] = members.map((m) => ({
    userId: m.id,
    name: m.name,
    email: null,
    role: 'EDITOR',
    addedAt: '',
    accountType: 'HUMAN',
  }))
  return { tasks: demoTasks, milestones: demoMilestones, members: demoMembers }
}
