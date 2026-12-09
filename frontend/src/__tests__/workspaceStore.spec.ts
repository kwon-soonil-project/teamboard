import { beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'
import { createPinia, setActivePinia } from 'pinia'
import { useAuthStore } from '@/stores/auth'
import { useWorkspaceStore } from '@/stores/workspace'
import type { Project } from '@/api/projects'

vi.mock('@/realtime/session', () => ({
  startRealtime: vi.fn<() => void>(),
  stopRealtime: vi.fn<() => Promise<void>>(),
}))

describe('workspace store', () => {
  beforeEach(() => setActivePinia(createPinia()))

  it('다른 계정으로 바뀌면 이전 계정의 프로젝트·역할을 비운다', async () => {
    const auth = useAuthStore()
    auth.user = { id: 1 } as unknown as typeof auth.user
    const workspace = useWorkspaceStore()
    workspace.project = { id: 7, myRole: 'MANAGER' } as Project
    await nextTick()
    expect(workspace.project?.myRole).toBe('MANAGER')

    auth.user = null // 로그아웃
    await nextTick()
    expect(workspace.project).toBeNull()

    workspace.project = { id: 7, myRole: 'EDITOR' } as Project
    auth.user = { id: 2 } as unknown as typeof auth.user // 다른 계정 로그인
    await nextTick()
    expect(workspace.project).toBeNull()
  })
})
