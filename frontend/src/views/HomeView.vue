<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/common/PageHeader.vue'
import { useSystemStore, type ServiceState } from '@/stores/system'
import { useWorkspaceStore } from '@/stores/workspace'
import { STATUS_LABEL, taskApi, type Task } from '@/api/tasks'
import { invitationsApi, teamsApi, type MyInvitation } from '@/api/teams'
import { errorMessage } from '@/api/http'
import { RESPONSE_LABEL, formatMeetingTime, listMyMeetings, type MyMeeting } from '@/api/meetings'

/** 내게 배정된, 아직 끝나지 않은 작업 (마감 가까운 순은 서버가 정합니다) */
const myTasks = ref<Task[]>([])
/** 앞으로 2주 동안 내가 참석자인 회의 (모든 프로젝트) */
const myMeetings = ref<MyMeeting[]>([])

function localDateTime(d: Date): string {
  return d.toLocaleString('sv-SE').replace(' ', 'T')
}
const today = new Date().toLocaleDateString('sv-SE') // YYYY-MM-DD (로컬 날짜)

const system = useSystemStore()
const workspace = useWorkspaceStore()

const label: Record<ServiceState, string> = { checking: '확인 중', up: '정상', down: '연결 안 됨' }
const tagType: Record<ServiceState, 'info' | 'success' | 'danger'> = {
  checking: 'info',
  up: 'success',
  down: 'danger',
}

const router = useRouter()
const invitations = ref<MyInvitation[]>([])
const dialog = ref(false)
const form = reactive({ name: '', description: '' })

async function load() {
  await Promise.all([
    workspace.loadTeams().catch(() => undefined),
    invitationsApi
      .mine()
      .then((r) => (invitations.value = r))
      .catch(() => undefined),
    listMyMeetings(localDateTime(new Date()), localDateTime(new Date(Date.now() + 14 * 86_400_000)))
      .then((r) => (myMeetings.value = r))
      .catch(() => undefined),
    taskApi
      .myTasks()
      .then((r) => (myTasks.value = r.filter((t) => t.status !== 'DONE')))
      .catch(() => undefined),
  ])
}

async function createTeam() {
  try {
    const team = await teamsApi.create({
      name: form.name,
      description: form.description || undefined,
    })
    dialog.value = false
    await workspace.loadTeams()
    await router.push(`/teams/${team.id}`)
  } catch (e) {
    ElMessage.error(errorMessage(e))
  }
}

onMounted(() => {
  system.check()
  load()
})
</script>

<template>
  <div class="page-container">
    <PageHeader title="홈" description="내 팀, 다가오는 회의, 내게 배정된 작업을 한눈에 봅니다.">
      <template #actions>
        <el-button type="primary" data-test="new-team" @click="dialog = true">새 팀</el-button>
      </template>
    </PageHeader>

    <div class="home__grid">
      <el-card shadow="never">
        <template #header>내 팀</template>
        <ul v-if="workspace.teams.length" class="home__list">
          <li v-for="team in workspace.teams" :key="team.id">
            <RouterLink :to="`/teams/${team.id}`">{{ team.name }}</RouterLink>
          </li>
        </ul>
        <el-empty v-else description="아직 팀이 없어요" :image-size="60" />
      </el-card>

      <el-card v-if="invitations.length" shadow="never">
        <template #header>받은 초대</template>
        <ul class="home__list">
          <li v-for="inv in invitations" :key="inv.token">
            <RouterLink :to="`/invite/${inv.token}`">{{ inv.teamName }}</RouterLink>
            <span v-if="inv.inviterName"> ({{ inv.inviterName }}님)</span>
          </li>
        </ul>
      </el-card>

      <el-card shadow="never">
        <template #header>다가오는 내 회의</template>
        <el-empty
          v-if="!myMeetings.length"
          description="2주 안에 회의가 없습니다"
          :image-size="60"
        />
        <ul v-else class="home__list" data-test="my-meetings">
          <li v-for="m in myMeetings" :key="`${m.meeting.meetingId}-${m.meeting.originalStartAt}`">
            <span class="home__due">{{ formatMeetingTime(m.meeting.startAt).slice(5) }}</span>
            <RouterLink :to="`/projects/${m.meeting.projectId}/meetings`">{{
              m.meeting.title
            }}</RouterLink>
            <span class="home__due">{{ m.projectName }}</span>
            <el-tag v-if="m.meeting.myResponse" size="small" class="home__tag">
              {{ RESPONSE_LABEL[m.meeting.myResponse] }}
            </el-tag>
          </li>
        </ul>
      </el-card>

      <el-card shadow="never">
        <template #header>내게 배정된 작업</template>
        <el-empty v-if="!myTasks.length" description="배정된 작업이 없습니다" :image-size="60" />
        <ul v-else class="home__list">
          <li v-for="t in myTasks" :key="t.id">
            <RouterLink :to="`/projects/${t.projectId}/tasks`">{{ t.title }}</RouterLink>
            <el-tag size="small" class="home__tag">{{ STATUS_LABEL[t.status] }}</el-tag>
            <span
              v-if="t.dueDate"
              :class="['home__due', { 'home__due--late': t.dueDate <= today }]"
            >
              ~{{ t.dueDate.slice(5) }}
            </span>
          </li>
        </ul>
      </el-card>
    </div>

    <el-dialog v-model="dialog" title="새 팀" width="420px">
      <el-form label-position="top" @submit.prevent="createTeam">
        <el-form-item label="팀 이름" required>
          <el-input v-model="form.name" maxlength="100" />
        </el-form-item>
        <el-form-item label="설명">
          <el-input v-model="form.description" type="textarea" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">취소</el-button>
        <el-button type="primary" :disabled="!form.name.trim()" @click="createTeam"
          >만들기</el-button
        >
      </template>
    </el-dialog>

    <!-- 개발용: 서버 연결 상태. 기능이 자리 잡으면 지웁니다. -->
    <el-card class="home__status" shadow="never">
      <template #header>
        <div class="home__status-header">
          <span>서버 연결 상태 (개발용)</span>
          <el-button size="small" @click="system.check()">다시 확인</el-button>
        </div>
      </template>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="백엔드 (Spring)">
          <el-tag :type="tagType[system.backend]" data-test="backend-status">
            {{ label[system.backend] }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="문서 동기화 (Hocuspocus)">
          <el-tag :type="tagType[system.collab]" data-test="collab-status">
            {{ label[system.collab] }}
          </el-tag>
        </el-descriptions-item>
      </el-descriptions>
    </el-card>
  </div>
</template>

<style scoped>
.home__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: var(--tb-space-4);
}
.home__list {
  margin: 0;
  padding-left: var(--tb-space-4);
  line-height: 2;
}
.home__tag {
  margin-left: var(--tb-space-2);
}
.home__due {
  margin-left: var(--tb-space-2);
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
}
.home__due--late {
  color: var(--el-color-danger);
}
.home__status {
  margin-top: var(--tb-space-6);
}
.home__status-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
