<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/common/PageHeader.vue'
import TeamAgentsCard from '@/components/team/TeamAgentsCard.vue'
import TeamDocumentCategoriesCard from '@/components/team/TeamDocumentCategoriesCard.vue'
import { useAuthStore } from '@/stores/auth'
import { useWorkspaceStore } from '@/stores/workspace'
import {
  teamsApi,
  type Invitation,
  type InvitationType,
  type Team,
  type TeamMember,
  type TeamRole,
} from '@/api/teams'
import { projectsApi } from '@/api/projects'
import { errorMessage } from '@/api/http'

// 동작 확인용 최소 화면입니다. 디자인은 화면 작업 때 다듬습니다.
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const workspace = useWorkspaceStore()

const teamId = computed(() => Number(route.params.teamId))
const team = ref<Team | null>(null)
const members = ref<TeamMember[]>([])
const invitations = ref<Invitation[]>([])
const managerless = ref<{ id: number; name: string }[]>([])
const info = reactive({ name: '', description: '' })
const invite = reactive({
  type: 'LINK' as InvitationType,
  email: '',
  role: 'MEMBER' as 'MEMBER' | 'ADMIN',
  maxUses: undefined as number | undefined,
})

const myRole = computed<TeamRole | null>(() => team.value?.myRole ?? null)
const isAdmin = computed(() => myRole.value === 'OWNER' || myRole.value === 'ADMIN')
const isOwner = computed(() => myRole.value === 'OWNER')
const myId = computed(() => auth.user?.id)

async function run(fn: () => Promise<unknown>, done?: string) {
  try {
    await fn()
    if (done) ElMessage.success(done)
  } catch (e) {
    ElMessage.error(errorMessage(e))
  }
}

async function load() {
  await run(async () => {
    team.value = await teamsApi.get(teamId.value)
    info.name = team.value.name
    info.description = team.value.description ?? ''
    members.value = await teamsApi.members(teamId.value)
    invitations.value = isAdmin.value ? await teamsApi.invitations(teamId.value) : []
    managerless.value = isOwner.value ? await projectsApi.managerless(teamId.value) : []
  })
}

function saveInfo() {
  run(async () => {
    await teamsApi.update(teamId.value, { name: info.name, description: info.description })
    await workspace.loadTeams()
  }, '저장했어요')
}

function changeRole(m: TeamMember, role: TeamRole) {
  run(async () => {
    if (role === 'OWNER') {
      await ElMessageBox.confirm(`${m.name}님에게 팀 소유권을 넘길까요? 나는 ADMIN이 됩니다.`)
    }
    await teamsApi.changeRole(teamId.value, m.userId, role)
    await load()
  })
}

function removeMember(m: TeamMember) {
  const self = m.userId === myId.value
  run(async () => {
    await ElMessageBox.confirm(self ? '팀에서 나갈까요?' : `${m.name}님을 팀에서 제거할까요?`)
    await teamsApi.removeMember(teamId.value, m.userId)
    if (self) {
      await workspace.loadTeams()
      await router.push('/')
    } else {
      await load()
    }
  })
}

function createInvitation() {
  run(async () => {
    const inv = await teamsApi.invite(teamId.value, {
      type: invite.type,
      email: invite.type === 'EMAIL' ? invite.email : undefined,
      role: invite.role,
      maxUses: invite.type === 'LINK' ? invite.maxUses : undefined,
    })
    await copyLink(inv)
    invite.email = ''
    invitations.value = await teamsApi.invitations(teamId.value)
  })
}

async function copyLink(inv: Invitation) {
  const url = `${window.location.origin}${inv.invitePath}`
  await navigator.clipboard?.writeText(url).catch(() => undefined)
  ElMessage.success(`초대 링크를 복사했어요: ${url}`)
}

function revoke(inv: Invitation) {
  run(async () => {
    await teamsApi.revokeInvitation(teamId.value, inv.id)
    invitations.value = await teamsApi.invitations(teamId.value)
  })
}

function becomeManager(projectId: number) {
  run(async () => {
    await projectsApi.putMember(projectId, myId.value!, 'MANAGER')
    await load()
  }, '관리자로 지정했어요')
}

function deleteTeam() {
  run(async () => {
    await ElMessageBox.confirm('팀과 팀의 모든 프로젝트를 삭제할까요? 되돌릴 수 없어요.')
    await teamsApi.remove(teamId.value)
    workspace.reset()
    await router.push('/')
  })
}

watch(teamId, load, { immediate: true })
</script>

<template>
  <div class="page-container">
    <PageHeader title="팀 설정" :description="team?.name" />

    <el-card shadow="never" class="block">
      <template #header>기본 정보</template>
      <el-form label-position="top" :disabled="!isAdmin">
        <el-form-item label="팀 이름"><el-input v-model="info.name" maxlength="100" /></el-form-item>
        <el-form-item label="설명">
          <el-input v-model="info.description" type="textarea" maxlength="500" />
        </el-form-item>
        <el-button v-if="isAdmin" type="primary" @click="saveInfo">저장</el-button>
      </el-form>
    </el-card>

    <el-card shadow="never" class="block">
      <template #header>팀원</template>
      <el-table :data="members" data-test="team-members">
        <el-table-column label="이름">
          <template #default="{ row }">
            <el-tag v-if="row.accountType === 'AGENT'" size="small" type="info" class="ai-badge">AI</el-tag>
            {{ row.name }}
          </template>
        </el-table-column>
        <el-table-column label="이메일">
          <template #default="{ row }">{{ row.accountType === 'AGENT' ? '-' : row.email }}</template>
        </el-table-column>
        <el-table-column label="역할" width="180">
          <template #default="{ row }">
            <el-select
              v-if="isOwner && row.userId !== myId && row.accountType !== 'AGENT'"
              :model-value="row.role"
              size="small"
              @change="(r: TeamRole) => changeRole(row as TeamMember, r)"
            >
              <el-option label="OWNER (소유권 이전)" value="OWNER" />
              <el-option label="ADMIN" value="ADMIN" />
              <el-option label="MEMBER" value="MEMBER" />
            </el-select>
            <span v-else>{{ row.role }}</span>
          </template>
        </el-table-column>
        <el-table-column width="110">
          <template #default="{ row }">
            <el-button
              v-if="row.userId === myId && row.role !== 'OWNER'"
              size="small"
              @click="removeMember(row as TeamMember)"
            >
              나가기
            </el-button>
            <el-button
              v-else-if="
                row.userId !== myId &&
                row.role !== 'OWNER' &&
                (isOwner || (myRole === 'ADMIN' && row.role === 'MEMBER'))
              "
              size="small"
              type="danger"
              plain
              @click="removeMember(row as TeamMember)"
            >
              제거
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card v-if="isAdmin" shadow="never" class="block">
      <template #header>초대</template>
      <el-form inline @submit.prevent="createInvitation">
        <el-form-item>
          <el-radio-group v-model="invite.type">
            <el-radio-button value="LINK">공유 링크</el-radio-button>
            <el-radio-button value="EMAIL">이메일</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="invite.type === 'EMAIL'">
          <el-input v-model="invite.email" placeholder="이메일" style="width: 220px" />
        </el-form-item>
        <el-form-item v-else>
          <el-input-number v-model="invite.maxUses" :min="1" placeholder="최대 횟수(무제한)" />
        </el-form-item>
        <el-form-item>
          <el-select v-model="invite.role" style="width: 120px">
            <el-option label="MEMBER" value="MEMBER" />
            <el-option v-if="isOwner" label="ADMIN" value="ADMIN" />
          </el-select>
        </el-form-item>
        <el-button type="primary" data-test="create-invitation" @click="createInvitation">
          초대 만들기
        </el-button>
      </el-form>

      <el-table :data="invitations" empty-text="대기 중인 초대가 없어요">
        <el-table-column label="종류" width="90">
          <template #default="{ row }">{{ row.type === 'EMAIL' ? '이메일' : '링크' }}</template>
        </el-table-column>
        <el-table-column label="대상">
          <template #default="{ row }">
            {{ row.email ?? `${row.usedCount}/${row.maxUses ?? '∞'}회 사용` }}
          </template>
        </el-table-column>
        <el-table-column prop="role" label="역할" width="100" />
        <el-table-column label="만료" width="180">
          <template #default="{ row }">{{ row.expiresAt.slice(0, 16).replace('T', ' ') }}</template>
        </el-table-column>
        <el-table-column width="170">
          <template #default="{ row }">
            <el-button size="small" @click="copyLink(row as Invitation)">링크 복사</el-button>
            <el-button size="small" type="danger" plain @click="revoke(row as Invitation)">취소</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <TeamDocumentCategoriesCard v-if="team" :team-id="teamId" :can-edit="isAdmin" class="block" />

    <TeamAgentsCard v-if="isAdmin" :team-id="teamId" class="block" @changed="load" />

    <el-card v-if="isOwner && managerless.length" shadow="never" class="block">
      <template #header>관리자가 없는 프로젝트</template>
      <ul>
        <li v-for="p in managerless" :key="p.id">
          {{ p.name }}
          <el-button size="small" link type="primary" @click="becomeManager(p.id)">
            내가 관리자 맡기
          </el-button>
        </li>
      </ul>
    </el-card>

    <el-card v-if="isOwner" shadow="never" class="block">
      <template #header>위험 구역</template>
      <el-button type="danger" @click="deleteTeam">팀 삭제</el-button>
    </el-card>
  </div>
</template>

<style scoped>
.block {
  margin-bottom: var(--tb-space-4);
}
.ai-badge {
  margin-right: 4px;
}
</style>
