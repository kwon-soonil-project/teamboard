<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/common/PageHeader.vue'
import { useAuthStore } from '@/stores/auth'
import { useWorkspaceStore } from '@/stores/workspace'
import {
  projectRoleLabel,
  projectStatusLabel,
  projectsApi,
  type ProjectMember,
  type ProjectRole,
  type ProjectStatus,
} from '@/api/projects'
import { teamsApi, type TeamMember } from '@/api/teams'
import { errorMessage } from '@/api/http'

// 동작 확인용 최소 화면입니다. 디자인은 화면 작업 때 다듬습니다.
const router = useRouter()
const auth = useAuthStore()
const workspace = useWorkspaceStore()

const project = computed(() => workspace.currentProject!)
const isManager = computed(() => workspace.can('MANAGER'))
/** 보관돼 읽기 전용이어도 실제 MANAGER면 보관 해제·휴지통 보내기를 할 수 있습니다. */
const isMemberManager = computed(() => project.value.memberRole === 'MANAGER')
const myId = computed(() => auth.user?.id)

const members = ref<ProjectMember[]>([])
const teamMembers = ref<TeamMember[]>([])
const info = reactive({
  name: '',
  description: '',
  status: 'PLANNING' as ProjectStatus,
  period: null as [string, string] | null,
})
const add = reactive({ userId: null as number | null, role: 'EDITOR' as ProjectRole })

const candidates = computed(() =>
  teamMembers.value.filter((t) => !members.value.some((m) => m.userId === t.userId)),
)
const roles: ProjectRole[] = ['MANAGER', 'EDITOR', 'VIEWER']

async function run(fn: () => Promise<unknown>, done?: string) {
  try {
    await fn()
    if (done) ElMessage.success(done)
  } catch (e) {
    ElMessage.error(errorMessage(e))
  }
}

async function load() {
  const p = project.value
  info.name = p.name
  info.description = p.description ?? ''
  info.status = p.status
  info.period = p.startDate && p.endDate ? [p.startDate, p.endDate] : null
  await run(async () => {
    members.value = await projectsApi.members(p.id)
    teamMembers.value = isManager.value ? await teamsApi.members(p.teamId) : []
  })
}

function saveInfo() {
  run(async () => {
    await projectsApi.update(project.value.id, {
      name: info.name,
      description: info.description,
      status: info.status,
      startDate: info.period?.[0] ?? null,
      endDate: info.period?.[1] ?? null,
      clearPeriod: info.period == null,
    })
    await workspace.loadProject(project.value.id)
    await workspace.loadProjects(project.value.teamId)
  }, '저장했어요')
}

function putMember(userId: number, role: ProjectRole) {
  run(async () => {
    await projectsApi.putMember(project.value.id, userId, role)
    add.userId = null
    members.value = await projectsApi.members(project.value.id)
    if (userId === myId.value) await workspace.loadProject(project.value.id)
  })
}

function removeMember(m: ProjectMember) {
  const self = m.userId === myId.value
  run(async () => {
    await ElMessageBox.confirm(
      self ? '이 프로젝트에서 나갈까요?' : `${m.name}님을 프로젝트에서 뺄까요?`,
    )
    await projectsApi.removeMember(project.value.id, m.userId)
    if (self) {
      const teamId = project.value.teamId
      await workspace.loadProjects(teamId)
      await router.push(`/teams/${teamId}`)
    } else {
      members.value = await projectsApi.members(project.value.id)
    }
  })
}

function toggleArchive() {
  const archived = project.value.archived
  run(
    async () => {
      if (!archived) {
        await ElMessageBox.confirm(
          '보관하면 읽기 전용이 되고 팀 홈 목록에서 빠져요. 언제든 보관을 풀 수 있어요.',
          '프로젝트 보관',
        )
      }
      const p = archived
        ? await projectsApi.unarchive(project.value.id)
        : await projectsApi.archive(project.value.id)
      await workspace.loadProject(p.id)
      await workspace.loadProjects(p.teamId)
    },
    archived ? '보관을 풀었어요' : '보관했어요',
  )
}

function deleteProject() {
  run(async () => {
    await ElMessageBox.confirm(
      '프로젝트를 휴지통으로 보낼까요? 30일 안에는 팀 휴지통에서 복구할 수 있어요.',
      '휴지통으로 보내기',
    )
    const teamId = project.value.teamId
    await projectsApi.remove(project.value.id)
    await workspace.loadProjects(teamId)
    await router.push(`/teams/${teamId}`)
  })
}

watch(() => [project.value.id, project.value.status], load, { immediate: true })
</script>

<template>
  <PageHeader title="프로젝트 설정" :description="project.name" />

  <el-card shadow="never" class="block">
    <template #header>기본 정보</template>
    <el-form label-position="top" :disabled="!isManager">
      <el-form-item label="이름"><el-input v-model="info.name" maxlength="100" /></el-form-item>
      <el-form-item label="설명">
        <el-input v-model="info.description" type="textarea" maxlength="2000" />
      </el-form-item>
      <el-form-item label="상태">
        <el-select v-model="info.status" style="width: 160px">
          <el-option
            v-for="(label, key) in projectStatusLabel"
            :key="key"
            :label="label"
            :value="key"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="기간">
        <el-date-picker v-model="info.period" type="daterange" value-format="YYYY-MM-DD" />
      </el-form-item>
      <el-button v-if="isManager" type="primary" @click="saveInfo">저장</el-button>
    </el-form>
  </el-card>

  <el-card shadow="never" class="block">
    <template #header>멤버</template>
    <el-form v-if="isManager" inline>
      <el-form-item>
        <el-select
          v-model="add.userId"
          placeholder="팀원 선택"
          style="width: 220px"
          data-test="add-member"
        >
          <el-option
            v-for="t in candidates"
            :key="t.userId"
            :label="`${t.name} (${t.email})`"
            :value="t.userId"
          />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-select v-model="add.role" style="width: 120px">
          <el-option v-for="r in roles" :key="r" :label="projectRoleLabel[r]" :value="r" />
        </el-select>
      </el-form-item>
      <el-button type="primary" :disabled="!add.userId" @click="putMember(add.userId!, add.role)"
        >추가</el-button
      >
    </el-form>

    <el-table :data="members" data-test="project-members">
      <el-table-column prop="name" label="이름" />
      <el-table-column prop="email" label="이메일" />
      <el-table-column label="역할" width="160">
        <template #default="{ row }">
          <el-select
            v-if="isManager"
            :model-value="row.role"
            size="small"
            @change="(r: ProjectRole) => putMember(row.userId, r)"
          >
            <el-option v-for="r in roles" :key="r" :label="projectRoleLabel[r]" :value="r" />
          </el-select>
          <span v-else>{{ projectRoleLabel[row.role as ProjectRole] }}</span>
        </template>
      </el-table-column>
      <el-table-column width="100">
        <template #default="{ row }">
          <el-button
            v-if="row.userId === myId"
            size="small"
            @click="removeMember(row as ProjectMember)"
            >나가기</el-button
          >
          <el-button
            v-else-if="isManager"
            size="small"
            type="danger"
            plain
            @click="removeMember(row as ProjectMember)"
          >
            빼기
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>

  <el-card v-if="isMemberManager" shadow="never" class="block">
    <template #header>보관·삭제</template>
    <el-button data-test="toggle-archive" @click="toggleArchive">
      {{ project.archived ? '보관 해제' : '프로젝트 보관' }}
    </el-button>
    <el-button type="danger" plain data-test="trash-project" @click="deleteProject">
      휴지통으로 보내기
    </el-button>
  </el-card>
</template>

<style scoped>
.block {
  margin-bottom: var(--tb-space-4);
}
</style>
