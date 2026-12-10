<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { projectsApi, type ProjectMember } from '@/api/projects'
import { useProjectSocket } from '@/realtime/useProjectSocket'
import { useAuthStore } from '@/stores/auth'
import { useWorkspaceStore } from '@/stores/workspace'
import { usePresenceStore } from '@/stores/presence'

/**
 * 상단바의 "지금 이 프로젝트를 보는 팀원" 아바타 (최소 모양, 디자인은 따로 다듬습니다).
 * 멤버 변경도 여기서 받아, 내 역할이 바뀌면 프로젝트를 다시 불러오고 내가 빠지면 팀 홈으로 보냅니다.
 */
const props = defineProps<{ projectId: number }>()

const router = useRouter()
const auth = useAuthStore()
const workspace = useWorkspaceStore()
const members = ref<ProjectMember[]>([])

const socket = useProjectSocket(() => props.projectId)

async function loadMembers() {
  members.value = await projectsApi.members(props.projectId).catch(() => [])
}
watch(() => props.projectId, loadMembers, { immediate: true })
socket.onReconnect(loadMembers)

socket.on<{ userId: number }>('MEMBER_CHANGED', (e) => {
  void loadMembers()
  if (e.payload.userId === auth.user?.id) void workspace.loadProject(props.projectId)
})
socket.on<{ userId: number }>('MEMBER_REMOVED', (e) => {
  if (e.payload.userId !== auth.user?.id) {
    void loadMembers()
    return
  }
  ElMessage.warning('이 프로젝트에서 제외되었습니다.')
  const teamId = workspace.currentTeam?.id
  void router.push(teamId ? `/teams/${teamId}` : '/')
})

// 프로젝트 정보·보관 상태가 바뀌면 다시 읽고, 휴지통으로 가면 팀 홈으로 보냅니다.
socket.on('PROJECT_UPDATED', () => {
  void workspace.loadProject(props.projectId)
})
socket.on<null>('PROJECT_DELETED', (e) => {
  const teamId = workspace.currentTeam?.id
  if (e.actorId !== auth.user?.id) ElMessage.warning('이 프로젝트가 휴지통으로 이동했습니다.')
  if (teamId) void workspace.loadProjects(teamId)
  void router.push(teamId ? `/teams/${teamId}` : '/')
})

// 문서 목록의 "OOO 님이 편집 중" 표시에서도 쓰도록 공유합니다.
const presence = usePresenceStore()
watch(
  [() => socket.viewers.value, members],
  ([v, m]) => {
    presence.projectId = props.projectId
    presence.viewers = v
    presence.names = Object.fromEntries(m.map((x) => [x.userId, x.name ?? x.email ?? `사용자 ${x.userId}`]))
  },
  { immediate: true },
)

const viewers = computed(() =>
  socket.viewers.value.map((v) => {
    const member = members.value.find((m) => m.userId === v.userId)
    return { userId: v.userId, name: member?.name ?? member?.email ?? `사용자 ${v.userId}` }
  }),
)
</script>

<template>
  <div v-if="viewers.length" class="presence" data-test="project-presence">
    <el-tooltip v-for="v in viewers" :key="v.userId" :content="v.name" placement="bottom">
      <el-avatar :size="26">{{ v.name.slice(0, 1) }}</el-avatar>
    </el-tooltip>
  </div>
</template>

<style scoped>
.presence {
  display: flex;
  gap: 4px;
}
</style>
