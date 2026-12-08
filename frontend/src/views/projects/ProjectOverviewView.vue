<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import { useWorkspaceStore } from '@/stores/workspace'
import { projectRoleLabel, projectStatusLabel } from '@/api/projects'
import { STATUS_LABEL, type TaskStatus } from '@/api/tasks'
import { useDocumentCategories } from '@/composables/useDocumentCategories'
import { formatMeetingTime } from '@/api/meetings'
import { dashboardApi, type Dashboard, type DashboardTask } from '@/api/dashboard'
import { useProjectSocket } from '@/realtime/useProjectSocket'
import { fetchProjectActivities, type Activity } from '@/api/activities'
import ActivityList from '@/components/activity/ActivityList.vue'

// 개요 화면은 대시보드 API와 최근 활동 API로 채웁니다.
const route = useRoute()
const projectId = computed(() => Number(route.params.projectId))
const { label: categoryLabel } = useDocumentCategories(projectId)
const workspace = useWorkspaceStore()
const project = computed(() => workspace.currentProject!)
const dashboard = ref<Dashboard | null>(null)
const loadError = ref(false)
const activities = ref<Activity[]>([])
const RECENT_ACTIVITY_SIZE = 8

async function load() {
  const id = projectId.value
  try {
    const [data, page] = await Promise.all([
      dashboardApi.get(id),
      fetchProjectActivities(id, { size: RECENT_ACTIVITY_SIZE }).catch(() => null),
    ])
    if (id === projectId.value) {
      dashboard.value = data
      if (page) activities.value = page.items
      loadError.value = false
    }
  } catch {
    loadError.value = true
  }
}

watch(
  projectId,
  () => {
    dashboard.value = null
    activities.value = []
    load()
  },
  { immediate: true },
)

// 다른 사람이 작업·문서·회의를 바꾸면 잠깐 모았다가 다시 불러옵니다.
const socket = useProjectSocket(projectId)
let reloadTimer: ReturnType<typeof setTimeout> | undefined
function scheduleReload() {
  clearTimeout(reloadTimer)
  reloadTimer = setTimeout(load, 800)
}
socket.on('*', scheduleReload)
socket.onReconnect(load)
onBeforeUnmount(() => clearTimeout(reloadTimer))

const statusOrder: TaskStatus[] = ['TODO', 'IN_PROGRESS', 'REVIEW', 'DONE']

function assigneeNames(task: DashboardTask): string {
  if (!task.assignees.length) return '미배정'
  return task.assignees.map((a) => a.name ?? `사용자 ${a.userId}`).join(', ')
}

function shortDate(date: string | null): string {
  return date ? date.slice(5).replace('-', '/') : '-'
}

function daysLate(due: string | null): number {
  if (!due || !dashboard.value) return 0
  const diff = Date.parse(dashboard.value.today) - Date.parse(due)
  return Math.round(diff / 86_400_000)
}

const maxOpen = computed(() => Math.max(1, ...(dashboard.value?.members ?? []).map((m) => m.open)))
</script>

<template>
  <div>
    <PageHeader :title="project.name" :description="project.description ?? undefined" />

    <el-descriptions :column="4" border class="overview__info">
      <el-descriptions-item label="상태">{{
        projectStatusLabel[project.status]
      }}</el-descriptions-item>
      <el-descriptions-item label="내 역할">
        <span data-test="my-role">{{ projectRoleLabel[project.myRole] }}</span>
      </el-descriptions-item>
      <el-descriptions-item label="시작일">{{ project.startDate ?? '-' }}</el-descriptions-item>
      <el-descriptions-item label="종료일">{{ project.endDate ?? '-' }}</el-descriptions-item>
    </el-descriptions>

    <el-alert
      v-if="loadError && !dashboard"
      type="error"
      :closable="false"
      title="개요를 불러오지 못했어요. 잠시 후 다시 시도해 주세요."
    />

    <div v-loading="!dashboard && !loadError">
      <template v-if="dashboard">
        <div class="overview__stats">
          <el-card shadow="never" data-test="progress">
            <div class="overview__label">전체 진척률</div>
            <el-progress :percentage="dashboard.progress.percent" :stroke-width="12" />
            <div class="overview__sub">
              작업 {{ dashboard.progress.total }}개 중 {{ dashboard.progress.done }}개 완료 ·
              <span v-for="s in statusOrder.slice(0, 3)" :key="s" class="overview__status">
                {{ STATUS_LABEL[s] }} {{ dashboard.progress.byStatus[s] ?? 0 }}
              </span>
            </div>
          </el-card>
          <el-card shadow="never">
            <div class="overview__label">이번 주 마감</div>
            <div class="overview__num" data-test="due-count">{{ dashboard.dueThisWeek.total }}</div>
            <div class="overview__sub">
              {{ shortDate(dashboard.weekStart) }} ~ {{ shortDate(dashboard.weekEnd) }}
            </div>
          </el-card>
          <el-card shadow="never">
            <div class="overview__label">지연된 작업</div>
            <div
              class="overview__num"
              :class="{ overview__late: dashboard.overdue.total > 0 }"
              data-test="overdue-count"
            >
              {{ dashboard.overdue.total }}
            </div>
            <div class="overview__sub">마감이 지났는데 끝나지 않음</div>
          </el-card>
          <el-card shadow="never">
            <div class="overview__label">담당자 없는 작업</div>
            <div class="overview__num">{{ dashboard.unassignedOpenTasks }}</div>
            <div class="overview__sub">끝나지 않은 작업 기준</div>
          </el-card>
          <el-card shadow="never">
            <div class="overview__label">다음 마일스톤</div>
            <template v-if="dashboard.nextMilestone">
              <div class="overview__milestone">{{ dashboard.nextMilestone.name }}</div>
              <el-progress
                :percentage="dashboard.nextMilestone.progress"
                :stroke-width="6"
                class="overview__ms-bar"
              />
              <div class="overview__sub">{{ dashboard.nextMilestone.dueDate }}</div>
            </template>
            <div v-else class="overview__sub">예정된 마일스톤이 없어요</div>
          </el-card>
        </div>

        <div class="overview__grid">
          <el-card shadow="never">
            <template #header>
              <div class="overview__head">
                <span>이번 주 마감</span>
                <RouterLink :to="{ name: 'task-board' }" class="overview__more"
                  >작업 보기</RouterLink
                >
              </div>
            </template>
            <el-table
              :data="dashboard.dueThisWeek.items"
              size="small"
              empty-text="이번 주에 마감되는 작업이 없어요"
              data-test="due-list"
            >
              <el-table-column prop="title" label="작업" show-overflow-tooltip />
              <el-table-column label="담당" width="120" show-overflow-tooltip>
                <template #default="{ row }">{{ assigneeNames(row as DashboardTask) }}</template>
              </el-table-column>
              <el-table-column label="마감" width="70">
                <template #default="{ row }">{{ shortDate(row.dueDate) }}</template>
              </el-table-column>
            </el-table>
            <div
              v-if="dashboard.dueThisWeek.total > dashboard.dueThisWeek.items.length"
              class="overview__sub"
            >
              외 {{ dashboard.dueThisWeek.total - dashboard.dueThisWeek.items.length }}개
            </div>
          </el-card>

          <el-card shadow="never">
            <template #header>
              <div class="overview__head">
                <span>지연된 작업</span>
                <RouterLink :to="{ name: 'task-board' }" class="overview__more"
                  >작업 보기</RouterLink
                >
              </div>
            </template>
            <el-table
              :data="dashboard.overdue.items"
              size="small"
              empty-text="지연된 작업이 없어요"
              data-test="overdue-list"
            >
              <el-table-column prop="title" label="작업" show-overflow-tooltip />
              <el-table-column label="담당" width="120" show-overflow-tooltip>
                <template #default="{ row }">{{ assigneeNames(row as DashboardTask) }}</template>
              </el-table-column>
              <el-table-column label="지연" width="70">
                <template #default="{ row }">
                  <span class="overview__late">{{ daysLate(row.dueDate) }}일</span>
                </template>
              </el-table-column>
            </el-table>
            <div
              v-if="dashboard.overdue.total > dashboard.overdue.items.length"
              class="overview__sub"
            >
              외 {{ dashboard.overdue.total - dashboard.overdue.items.length }}개
            </div>
          </el-card>

          <el-card shadow="never">
            <template #header>멤버별 작업</template>
            <ul class="overview__members" data-test="members">
              <li v-for="m in dashboard.members" :key="m.userId">
                <el-avatar :size="28">{{ (m.name ?? '?').slice(0, 1) }}</el-avatar>
                <div class="overview__member-body">
                  <div class="overview__member-name">
                    {{ m.name ?? `사용자 ${m.userId}` }}
                    <el-tag v-if="m.accountType === 'AGENT'" size="small" type="info">AI</el-tag>
                    <span class="overview__sub overview__role">{{ projectRoleLabel[m.role] }}</span>
                  </div>
                  <div
                    class="overview__bar"
                    :title="`진행 중 ${m.inProgress} · 검토 ${m.review} · 할 일 ${m.todo}`"
                  >
                    <span
                      class="overview__bar-progress"
                      :style="{ width: `${(m.inProgress / maxOpen) * 100}%` }"
                    />
                    <span
                      class="overview__bar-review"
                      :style="{ width: `${(m.review / maxOpen) * 100}%` }"
                    />
                    <span
                      class="overview__bar-todo"
                      :style="{ width: `${(m.todo / maxOpen) * 100}%` }"
                    />
                  </div>
                  <div class="overview__sub">
                    진행 {{ m.open }}개 · 완료 {{ m.done }}개
                    <span v-if="m.overdue" class="overview__late">· 지연 {{ m.overdue }}개</span>
                  </div>
                </div>
              </li>
            </ul>
          </el-card>

          <el-card shadow="never">
            <template #header>
              <div class="overview__head">
                <span>최근 문서</span>
                <RouterLink :to="{ name: 'doc-list' }" class="overview__more">문서 보기</RouterLink>
              </div>
            </template>
            <el-empty
              v-if="!dashboard.recentDocuments.length"
              description="아직 문서가 없어요"
              :image-size="48"
            />
            <ul v-else class="overview__list" data-test="recent-docs">
              <li v-for="d in dashboard.recentDocuments" :key="d.id">
                <el-tag size="small" effect="plain">{{ categoryLabel(d.category) }}</el-tag>
                <RouterLink
                  :to="{ name: 'doc-edit', params: { docId: d.id } }"
                  class="overview__link"
                >
                  {{ d.title }}
                </RouterLink>
                <span class="overview__sub overview__meta">
                  {{ d.lastEditorName ?? '' }} {{ formatMeetingTime(d.updatedAt).slice(5) }}
                </span>
              </li>
            </ul>
          </el-card>

          <el-card shadow="never">
            <template #header>
              <div class="overview__head">
                <span>다가오는 회의</span>
                <RouterLink :to="{ name: 'meetings' }" class="overview__more">회의 보기</RouterLink>
              </div>
            </template>
            <el-empty
              v-if="!dashboard.upcomingMeetings.length"
              description="2주 안에 잡힌 회의가 없어요"
              :image-size="48"
            />
            <ul v-else class="overview__list" data-test="meetings">
              <li
                v-for="m in dashboard.upcomingMeetings"
                :key="`${m.meetingId}-${m.originalStartAt}`"
              >
                <span class="overview__when">{{ formatMeetingTime(m.startAt).slice(5) }}</span>
                <span class="overview__link">{{ m.title }}</span>
                <span v-if="m.location" class="overview__sub overview__meta">{{ m.location }}</span>
              </li>
            </ul>
          </el-card>

          <el-card shadow="never">
            <template #header>
              <div class="overview__head">
                <span>최근 활동</span>
                <RouterLink :to="{ name: 'project-activity' }" class="overview__more">
                  활동 보기
                </RouterLink>
              </div>
            </template>
            <el-empty v-if="!activities.length" description="아직 활동이 없어요" :image-size="48" />
            <ActivityList v-else :items="activities" :grouped="false" data-test="recent-activity" />
          </el-card>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.overview__info {
  margin-bottom: var(--tb-space-4);
}
.overview__stats {
  display: grid;
  grid-template-columns: 2fr repeat(3, 1fr) 1.5fr;
  gap: var(--tb-space-4);
  margin-bottom: var(--tb-space-4);
}
.overview__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(340px, 1fr));
  gap: var(--tb-space-4);
}
.overview__head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.overview__more {
  font-size: var(--tb-font-caption);
  color: var(--el-color-primary);
  text-decoration: none;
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
.overview__ms-bar {
  margin-top: var(--tb-space-1);
}
.overview__sub {
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
  margin-top: var(--tb-space-1);
}
.overview__status + .overview__status::before {
  content: ' · ';
}
.overview__late {
  color: var(--el-color-danger);
  font-weight: 600;
}
.overview__members,
.overview__list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  gap: var(--tb-space-3);
}
.overview__members li {
  display: flex;
  align-items: flex-start;
  gap: var(--tb-space-2);
}
.overview__member-body {
  flex: 1;
  min-width: 0;
}
.overview__member-name {
  display: flex;
  align-items: center;
  gap: var(--tb-space-1);
}
.overview__role {
  margin: 0 0 0 auto;
}
.overview__bar {
  display: flex;
  height: 8px;
  margin-top: var(--tb-space-1);
  border-radius: 4px;
  background: var(--el-fill-color-light);
  overflow: hidden;
}
.overview__bar-progress {
  background: var(--el-color-primary);
}
.overview__bar-review {
  background: var(--el-color-warning);
}
.overview__bar-todo {
  background: var(--el-color-info-light-5);
}
.overview__list li {
  display: flex;
  align-items: center;
  gap: var(--tb-space-2);
  min-width: 0;
}
.overview__link {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--el-text-color-primary);
  text-decoration: none;
}
a.overview__link:hover {
  color: var(--el-color-primary);
}
.overview__meta {
  margin: 0;
  white-space: nowrap;
}
.overview__when {
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-regular);
  white-space: nowrap;
}
</style>
