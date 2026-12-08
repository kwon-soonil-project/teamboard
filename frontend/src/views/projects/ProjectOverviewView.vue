<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import { useWorkspaceStore } from '@/stores/workspace'
import {
  projectRoleLabel,
  projectStatusLabel,
  projectsApi,
  type ProjectMember,
} from '@/api/projects'
import {
  TODAY,
  activities,
  assigneeFull,
  byProject,
  milestones,
  statusLabel,
  tasks,
  type TaskStatus,
} from '@/mocks/projectData'

// 프로젝트 정보·멤버는 실제 API, 진행률·마감·활동은 작업·활동 기능이 붙기 전까지 예시 데이터입니다.
const route = useRoute()
const projectId = computed(() => Number(route.params.projectId))
const workspace = useWorkspaceStore()
const project = computed(() => workspace.currentProject!)
const members = ref<ProjectMember[]>([])
watch(
  projectId,
  async (id) => {
    members.value = await projectsApi.members(id).catch(() => [])
  },
  { immediate: true },
)

const projectTasks = computed(() => byProject(tasks, projectId.value))
const doneCount = computed(() => projectTasks.value.filter((t) => t.status === 'DONE').length)
const progress = computed(() =>
  projectTasks.value.length ? Math.round((doneCount.value / projectTasks.value.length) * 100) : 0,
)
const countByStatus = computed(() =>
  (Object.keys(statusLabel) as TaskStatus[]).map((s) => ({
    status: s,
    label: statusLabel[s],
    count: projectTasks.value.filter((t) => t.status === s).length,
  })),
)
const upcoming = computed(() =>
  projectTasks.value
    .filter((t) => t.status !== 'DONE')
    .sort((a, b) => a.dueDate.localeCompare(b.dueDate))
    .slice(0, 5),
)
const nextMilestone = computed(() =>
  byProject(milestones, projectId.value).find((m) => m.dueDate >= TODAY),
)
const recent = computed(() => byProject(activities, projectId.value).slice(0, 5))
</script>

<template>
  <div>
    <PageHeader :title="project.name" :description="project.description ?? undefined" />

    <el-descriptions :column="4" border class="overview__info">
      <el-descriptions-item label="상태">{{ projectStatusLabel[project.status] }}</el-descriptions-item>
      <el-descriptions-item label="내 역할">
        <span data-test="my-role">{{ projectRoleLabel[project.myRole] }}</span>
      </el-descriptions-item>
      <el-descriptions-item label="시작일">{{ project.startDate ?? '-' }}</el-descriptions-item>
      <el-descriptions-item label="종료일">{{ project.endDate ?? '-' }}</el-descriptions-item>
    </el-descriptions>

    <el-empty v-if="!projectTasks.length" description="이 프로젝트에는 예시 데이터가 없습니다" />

    <template v-else>
      <div class="overview__stats">
        <el-card shadow="never">
          <div class="overview__label">전체 진행률</div>
          <el-progress :percentage="progress" :stroke-width="12" />
          <div class="overview__sub">
            작업 {{ projectTasks.length }}개 중 {{ doneCount }}개 완료
          </div>
        </el-card>
        <el-card v-for="s in countByStatus" :key="s.status" shadow="never">
          <div class="overview__label">{{ s.label }}</div>
          <div class="overview__num">{{ s.count }}</div>
        </el-card>
        <el-card v-if="nextMilestone" shadow="never">
          <div class="overview__label">다음 마일스톤</div>
          <div class="overview__milestone">{{ nextMilestone.title }}</div>
          <div class="overview__sub">{{ nextMilestone.dueDate }}</div>
        </el-card>
      </div>

      <div class="overview__grid">
        <el-card shadow="never">
          <template #header>다가오는 마감</template>
          <el-table :data="upcoming" size="small">
            <el-table-column prop="title" label="작업" />
            <el-table-column label="담당" width="140">
              <template #default="{ row }">{{ assigneeFull(row.assignees) }}</template>
            </el-table-column>
            <el-table-column label="마감" width="110">
              <template #default="{ row }">
                <span :class="{ overview__late: row.dueDate <= TODAY }">{{ row.dueDate }}</span>
              </template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card shadow="never">
          <template #header>최근 활동</template>
          <el-timeline>
            <el-timeline-item v-for="a in recent" :key="a.id" :timestamp="a.at" size="normal">
              <b>{{ a.actor }}</b> · {{ a.target }} — {{ a.action }}
            </el-timeline-item>
          </el-timeline>
        </el-card>

        <el-card shadow="never">
          <template #header>팀원</template>
          <ul class="overview__members">
            <li v-for="m in members" :key="m.userId">
              <el-avatar :size="28">{{ (m.name ?? '?').slice(0, 1) }}</el-avatar>
              <span>{{ m.name }}</span>
              <span class="overview__sub">{{ projectRoleLabel[m.role] }}</span>
            </li>
          </ul>
        </el-card>
      </div>
    </template>
  </div>
</template>

<style scoped>
.overview__info {
  margin-bottom: var(--tb-space-4);
}
.overview__stats {
  display: grid;
  grid-template-columns: 2fr repeat(4, 1fr) 1.5fr;
  gap: var(--tb-space-4);
  margin-bottom: var(--tb-space-4);
}
.overview__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: var(--tb-space-4);
}
.overview__label {
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
  margin-bottom: var(--tb-space-2);
}
.overview__num {
  font-size: 28px;
  font-weight: 700;
}
.overview__milestone {
  font-weight: 700;
}
.overview__sub {
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
  margin-top: var(--tb-space-1);
}
.overview__late {
  color: var(--el-color-danger);
  font-weight: 600;
}
.overview__members {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  gap: var(--tb-space-3);
}
.overview__members li {
  display: flex;
  align-items: center;
  gap: var(--tb-space-2);
}
.overview__members .overview__sub {
  margin: 0 0 0 auto;
}
</style>
