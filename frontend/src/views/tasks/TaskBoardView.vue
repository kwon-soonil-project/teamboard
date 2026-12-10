<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/common/PageHeader.vue'
import {
  isConflict,
  labelApi,
  milestoneApi,
  PRIORITY_LABEL,
  STATUS_LABEL,
  taskApi,
  type Label,
  type Milestone,
  type Task,
  type TaskPriority,
  type TaskStatus,
} from '@/api/tasks'
import { projectsApi, type ProjectMember } from '@/api/projects'
import { useWorkspaceStore } from '@/stores/workspace'
import { demoTaskData } from '@/mocks/taskDemo'
import { useProjectEvents } from '@/realtime/useProjectEvents'
import type { ProjectEvent } from '@/realtime/types'
import { commentApi } from '@/api/comments'
import TaskDetailDrawer from '@/components/tasks/TaskDetailDrawer.vue'
import LabelManager from '@/components/tasks/LabelManager.vue'
import {
  assigneeFull,
  assigneeName,
  assigneeShort,
  isLate,
  priorityTag,
  sortOrderBetween,
} from '@/utils/taskFormat'

const route = useRoute()
const router = useRouter()
const projectId = computed(() => Number(route.params.projectId))
const workspace = useWorkspaceStore()
/** 로그인 없이 화면만 볼 때는 API가 실패하면 예시 데이터로 보여 줍니다. */
const devDemo = import.meta.env.DEV && import.meta.env.VITE_DEV_SKIP_AUTH === 'true'
const demo = ref(false)
/** VIEWER는 끌기·추가가 막힙니다. (최종 판단은 서버) */
const canEdit = computed(() => demo.value || workspace.can('EDITOR'))

const view = ref<'board' | 'list'>('board')
// 필터 (모두 화면에서 거릅니다)
const assignee = ref<number | ''>('')
const statusFilter = ref<TaskStatus | ''>('')
const milestoneFilter = ref<number | ''>('')
const labelFilter = ref<number | ''>('')
const period = ref<[string, string] | null>(null)
const filterCount = computed(
  () =>
    [assignee.value, statusFilter.value, milestoneFilter.value, labelFilter.value].filter(
      (v) => v !== '',
    ).length + (period.value ? 1 : 0),
)
function clearFilters() {
  assignee.value = ''
  statusFilter.value = ''
  milestoneFilter.value = ''
  labelFilter.value = ''
  period.value = null
}

const tasks = ref<Task[]>([])
const milestones = ref<Milestone[]>([])
const labels = ref<Label[]>([])
const labelsOpen = ref(false)
const members = ref<ProjectMember[]>([])
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const [t, m, mem, l] = await Promise.all([
      taskApi.list(projectId.value),
      milestoneApi.list(projectId.value),
      projectsApi.members(projectId.value),
      labelApi.list(projectId.value),
    ])
    tasks.value = t
    milestones.value = m
    members.value = mem
    labels.value = l
    demo.value = false
  } catch {
    if (devDemo) {
      const d = demoTaskData(projectId.value)
      tasks.value = d.tasks
      milestones.value = d.milestones
      members.value = d.members
      labels.value = []
      demo.value = true
    } else {
      ElMessage.error('작업을 불러오지 못했습니다.')
    }
  } finally {
    loading.value = false
  }
}
watch(projectId, load, { immediate: true })

// ── 실시간: 다른 사람의 변경을 바로 반영합니다. 늦게 온 옛 버전 이벤트는 무시합니다.
function applyTask(task: Task) {
  const i = tasks.value.findIndex((t) => t.id === task.id)
  if (i < 0) tasks.value.push(task)
  else if (tasks.value[i]!.version <= task.version) tasks.value[i] = task
}
// 이벤트 종류별 처리. useProjectEvents 는 화면을 떠나도 상단바 접속자 표시를 지우지 않습니다.
const handlers: Record<string, (e: ProjectEvent) => void> = {}
const socket = { on: (type: string, fn: (e: ProjectEvent) => void) => void (handlers[type] = fn) }
socket.on('TASK_CREATED', (e) => applyTask(e.payload as Task))
socket.on('TASK_UPDATED', (e) => applyTask(e.payload as Task))
socket.on('TASK_MOVED', (e) => applyTask(e.payload as Task))
socket.on('TASK_DELETED', (e) => {
  const ids = new Set((e.payload as { deletedIds: number[] }).deletedIds)
  tasks.value = tasks.value
    .filter((t) => !ids.has(t.id))
    .map((t) =>
      t.predecessorIds?.some((p) => ids.has(p))
        ? { ...t, predecessorIds: t.predecessorIds.filter((p) => !ids.has(p)) }
        : t,
    )
})
socket.on('MILESTONE_CREATED', () =>
  milestoneApi.list(projectId.value).then((m) => (milestones.value = m)),
)
socket.on('MILESTONE_UPDATED', () =>
  milestoneApi.list(projectId.value).then((m) => (milestones.value = m)),
)
socket.on('MILESTONE_DELETED', () => load())
function loadLabels() {
  labelApi
    .list(projectId.value)
    .then((l) => (labels.value = l))
    .catch(() => {})
}
socket.on('LABEL_CREATED', loadLabels)
socket.on('LABEL_UPDATED', () => load()) // 카드의 라벨 이름·색도 바뀌므로 작업까지 다시 불러옵니다
socket.on('LABEL_DELETED', () => load())

// ── 댓글 수(카드의 말풍선)와 작업 상세(댓글) 서랍. 알림의 ?taskId= 로도 열립니다.
const commentCounts = ref<Record<string, number>>({})
function loadCommentCounts() {
  if (demo.value) return
  commentApi
    .counts(projectId.value, 'TASK')
    .then((c) => (commentCounts.value = c))
    .catch(() => {})
}
watch(projectId, loadCommentCounts, { immediate: true })
socket.on('COMMENT_CREATED', loadCommentCounts)
socket.on('COMMENT_DELETED', loadCommentCounts)
useProjectEvents(projectId, Object.keys(handlers), (e) => {
  if (e) handlers[e.type]?.(e)
  else load() // 다시 연결되면 전체를 새로 불러옵니다
})

const openTaskId = computed<number | null>(() => {
  const raw = Number(route.query.taskId)
  return Number.isFinite(raw) && raw > 0 ? raw : null
})
const openTask = computed(() => tasks.value.find((t) => t.id === openTaskId.value) ?? null)
function openDetail(id: number | null) {
  const query = { ...route.query }
  if (id == null) delete query.taskId
  else query.taskId = String(id)
  void router.replace({ query })
}

/** 칸반·목록에는 상위 작업만 보이고, 하위 작업은 상세의 체크리스트로 봅니다. */
const filtered = computed(() =>
  tasks.value.filter((t) => {
    if (t.parentId != null) return false
    if (assignee.value !== '' && !t.assigneeIds.includes(assignee.value)) return false
    if (statusFilter.value !== '' && t.status !== statusFilter.value) return false
    if (milestoneFilter.value !== '' && t.milestoneId !== milestoneFilter.value) return false
    if (labelFilter.value !== '' && !t.labels.some((l) => l.id === labelFilter.value)) return false
    if (period.value) {
      // 기간이 겹치는 작업만 (날짜가 없는 작업은 빠짐)
      const start = t.startDate ?? t.dueDate
      const end = t.dueDate ?? t.startDate
      if (!start || !end || start > period.value[1] || end < period.value[0]) return false
    }
    return true
  }),
)
/** 상위 작업별 하위 작업 진행 (완료 / 전체) */
const subtaskProgress = computed(() => {
  const map: Record<number, { done: number; total: number }> = {}
  for (const t of tasks.value) {
    if (t.parentId == null) continue
    const p = (map[t.parentId] ??= { done: 0, total: 0 })
    p.total++
    if (t.status === 'DONE') p.done++
  }
  return map
})
const columns = computed(() =>
  (Object.keys(STATUS_LABEL) as TaskStatus[]).map((s) => ({
    status: s,
    label: STATUS_LABEL[s],
    items: filtered.value.filter((t) => t.status === s).sort((x, y) => x.sortOrder - y.sortOrder),
  })),
)

/** 작업 이동을 반영하는 한 곳. 화면을 먼저 바꾸고 서버에 저장합니다. 409면 최신 목록으로 되돌립니다. */
async function onMove(taskId: number, status: TaskStatus, sortOrder: number) {
  const task = tasks.value.find((t) => t.id === taskId)
  if (!task) return
  const before = { status: task.status, sortOrder: task.sortOrder }
  task.status = status
  task.sortOrder = sortOrder
  if (demo.value) return
  try {
    Object.assign(
      task,
      await taskApi.move(projectId.value, taskId, { version: task.version, status, sortOrder }),
    )
  } catch (e) {
    Object.assign(task, before)
    ElMessage.error(
      isConflict(e)
        ? '다른 사람이 먼저 수정했습니다. 최신 내용으로 다시 불러옵니다.'
        : '작업을 옮기지 못했습니다.',
    )
    await load()
  }
}

// ── 드래그: 카드 위에 놓으면 그 카드 앞에, 열의 빈 곳에 놓으면 맨 아래에 들어갑니다.
const draggingId = ref<number | null>(null)
const overColumn = ref<TaskStatus | null>(null)
const overCardId = ref<number | null>(null)

function onDragStart(e: DragEvent, id: number) {
  draggingId.value = id
  e.dataTransfer?.setData('text/plain', String(id))
  if (e.dataTransfer) e.dataTransfer.effectAllowed = 'move'
}
function onDragEnd() {
  draggingId.value = null
  overColumn.value = null
  overCardId.value = null
}
function onDragOver(status: TaskStatus, cardId: number | null = null) {
  overColumn.value = status
  overCardId.value = cardId
}
function onDrop(status: TaskStatus, beforeId: number | null = null) {
  const id = draggingId.value
  onDragEnd()
  if (id == null || id === beforeId) return
  const column = columns.value.find((c) => c.status === status)
  if (!column) return
  const others = column.items.filter((t) => t.id !== id)
  const found = beforeId == null ? -1 : others.findIndex((t) => t.id === beforeId)
  const index = found < 0 ? others.length : found
  void onMove(id, status, sortOrderBetween(others[index - 1], others[index]))
}

const milestoneName = (id: number | null) => milestones.value.find((m) => m.id === id)?.name ?? ''
const memberLabel = (m: ProjectMember) => m.name ?? m.email ?? `#${m.userId}`

// ── 새 작업
const priorities = Object.keys(PRIORITY_LABEL) as TaskPriority[]
const dialogOpen = ref(false)
const saving = ref(false)
const form = reactive({
  title: '',
  priority: 'MEDIUM' as TaskPriority,
  milestoneId: null as number | null,
  range: null as [string, string] | null,
  assigneeIds: [] as number[],
})
async function create() {
  if (!form.title.trim()) {
    ElMessage.warning('제목을 입력해 주세요.')
    return
  }
  saving.value = true
  try {
    const created = await taskApi.create(projectId.value, {
      title: form.title,
      priority: form.priority,
      milestoneId: form.milestoneId,
      startDate: form.range?.[0] ?? null,
      dueDate: form.range?.[1] ?? null,
      assigneeIds: form.assigneeIds,
    })
    applyTask(created)
    dialogOpen.value = false
    Object.assign(form, {
      title: '',
      priority: 'MEDIUM',
      milestoneId: null,
      range: null,
      assigneeIds: [],
    })
  } catch {
    ElMessage.error('작업을 만들지 못했습니다.')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div>
    <PageHeader title="작업" description="카드를 끌어 다른 열에 놓으면 상태가 바뀝니다">
      <template #actions>
        <el-button :disabled="demo" @click="labelsOpen = true">라벨</el-button>
        <el-button type="primary" :disabled="!canEdit || demo" @click="dialogOpen = true"
          >새 작업</el-button
        >
      </template>
    </PageHeader>

    <div class="tasks__filters">
      <el-radio-group v-model="view">
        <el-radio-button value="board">칸반</el-radio-button>
        <el-radio-button value="list">목록</el-radio-button>
      </el-radio-group>
      <div class="tasks__filter-set" data-test="task-filters">
        <el-select v-model="assignee" placeholder="담당자 전체" clearable style="width: 130px">
          <el-option
            v-for="m in members"
            :key="m.userId"
            :label="memberLabel(m)"
            :value="m.userId"
          />
        </el-select>
        <el-select v-model="statusFilter" placeholder="상태 전체" clearable style="width: 110px">
          <el-option v-for="(label, s) in STATUS_LABEL" :key="s" :label="label" :value="s" />
        </el-select>
        <el-select
          v-model="milestoneFilter"
          placeholder="마일스톤 전체"
          clearable
          style="width: 150px"
        >
          <el-option v-for="m in milestones" :key="m.id" :label="m.name" :value="m.id" />
        </el-select>
        <el-select v-model="labelFilter" placeholder="라벨 전체" clearable style="width: 120px">
          <el-option v-for="l in labels" :key="l.id" :label="l.name" :value="l.id">
            <span class="tasks__swatch" :style="{ background: l.color }" />{{ l.name }}
          </el-option>
        </el-select>
        <el-date-picker
          v-model="period"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="기간 시작"
          end-placeholder="끝"
          style="width: 230px"
        />
        <el-button v-if="filterCount" link type="primary" @click="clearFilters"
          >필터 지우기</el-button
        >
      </div>
    </div>

    <div v-if="view === 'board'" v-loading="loading" class="tasks__board">
      <section
        v-for="col in columns"
        :key="col.status"
        :class="['tasks__column', { 'tasks__column--over': overColumn === col.status }]"
        @dragover.prevent="onDragOver(col.status)"
        @drop.prevent="onDrop(col.status)"
      >
        <header class="tasks__column-head">
          {{ col.label }} <span class="tasks__count">{{ col.items.length }}</span>
        </header>
        <el-card
          v-for="t in col.items"
          :key="t.id"
          shadow="hover"
          :draggable="canEdit"
          :class="[
            'tasks__card',
            {
              'tasks__card--dragging': draggingId === t.id,
              'tasks__card--before': overCardId === t.id && draggingId !== t.id,
            },
          ]"
          @dragstart="onDragStart($event, t.id)"
          @dragend="onDragEnd"
          @dragover.prevent.stop="onDragOver(col.status, t.id)"
          @drop.prevent.stop="onDrop(col.status, t.id)"
          @click="openDetail(t.id)"
        >
          <div v-if="t.labels.length" class="tasks__labels">
            <span
              v-for="l in t.labels"
              :key="l.id"
              class="tasks__label"
              :style="{ background: l.color }"
              >{{ l.name }}</span
            >
          </div>
          <div class="tasks__title">{{ t.title }}</div>
          <el-tooltip :content="assigneeFull(t.assignees)" placement="top" :show-after="300">
            <div class="tasks__assignee" data-test="task-assignee">
              <span class="tasks__avatars">
                <el-avatar
                  v-for="a in t.assignees.slice(0, 3)"
                  :key="a.userId"
                  :size="20"
                  :src="a.profileImageUrl ?? undefined"
                  class="tasks__avatar"
                >
                  {{ assigneeName(a).slice(0, 1) }}
                </el-avatar>
              </span>
              <span>{{ assigneeShort(t.assignees) }}</span>
            </div>
          </el-tooltip>
          <div class="tasks__meta">
            <el-tag size="small" :type="priorityTag[t.priority]">{{
              PRIORITY_LABEL[t.priority]
            }}</el-tag>
            <span v-if="t.dueDate" :class="{ tasks__late: isLate(t) }">
              ~{{ t.dueDate.slice(5) }}
            </span>
            <span v-if="subtaskProgress[t.id]" class="tasks__subtasks" data-test="task-subtasks"
              >☑ {{ subtaskProgress[t.id]!.done }}/{{ subtaskProgress[t.id]!.total }}</span
            >
            <span v-if="commentCounts[t.id]" class="tasks__comments" data-test="task-comments">
              댓글 {{ commentCounts[t.id] }}
            </span>
          </div>
        </el-card>
        <div v-if="!col.items.length" class="tasks__empty">여기로 끌어다 놓기</div>
      </section>
    </div>

    <el-card v-else shadow="never">
      <el-table
        v-loading="loading"
        :data="filtered"
        empty-text="작업이 없습니다"
        @row-click="(row: Task) => openDetail(row.id)"
      >
        <el-table-column prop="title" label="작업" />
        <el-table-column label="상태" width="100">
          <template #default="{ row }">{{ STATUS_LABEL[row.status as TaskStatus] }}</template>
        </el-table-column>
        <el-table-column label="우선순위" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="priorityTag[row.priority as TaskPriority]">
              {{ PRIORITY_LABEL[row.priority as TaskPriority] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="담당" width="140">
          <template #default="{ row }">{{ assigneeFull((row as Task).assignees) }}</template>
        </el-table-column>
        <el-table-column label="기간" width="200">
          <template #default="{ row }">
            {{ row.startDate ?? '' }} ~ {{ row.dueDate?.slice(5) ?? '' }}
          </template>
        </el-table-column>
        <el-table-column label="라벨" width="160">
          <template #default="{ row }">
            <span
              v-for="l in (row as Task).labels"
              :key="l.id"
              class="tasks__label"
              :style="{ background: l.color }"
              >{{ l.name }}</span
            >
          </template>
        </el-table-column>
        <el-table-column label="마일스톤" width="170">
          <template #default="{ row }">{{ milestoneName(row.milestoneId) }}</template>
        </el-table-column>
      </el-table>
    </el-card>

    <TaskDetailDrawer
      :project-id="projectId"
      :task="openTask"
      :tasks="tasks"
      :milestones="milestones"
      :labels="labels"
      :members="members"
      :can-edit="canEdit"
      :demo="demo"
      @close="openDetail(null)"
      @changed="applyTask"
      @reload="load"
      @label-created="(l) => labels.push(l)"
    />

    <LabelManager
      v-model="labelsOpen"
      :project-id="projectId"
      :labels="labels"
      :can-edit="canEdit"
      @changed="load"
    />

    <el-dialog v-model="dialogOpen" title="새 작업" width="480px">
      <el-form label-width="80px" @submit.prevent="create">
        <el-form-item label="제목">
          <el-input v-model="form.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="기간">
          <el-date-picker v-model="form.range" type="daterange" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="담당자">
          <el-select v-model="form.assigneeIds" multiple placeholder="미배정">
            <el-option
              v-for="m in members"
              :key="m.userId"
              :label="memberLabel(m)"
              :value="m.userId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="우선순위">
          <el-select v-model="form.priority">
            <el-option v-for="p in priorities" :key="p" :label="PRIORITY_LABEL[p]" :value="p" />
          </el-select>
        </el-form-item>
        <el-form-item label="마일스톤">
          <el-select v-model="form.milestoneId" clearable placeholder="없음">
            <el-option v-for="m in milestones" :key="m.id" :label="m.name" :value="m.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">취소</el-button>
        <el-button type="primary" :loading="saving" @click="create">추가</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.tasks__comments {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.tasks__filter-set {
  display: flex;
  flex-wrap: wrap;
  gap: var(--tb-space-2);
  align-items: center;
  justify-content: flex-end;
}
.tasks__labels {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  margin-bottom: var(--tb-space-1);
}
.tasks__label {
  display: inline-block;
  padding: 0 6px;
  border-radius: 4px;
  font-size: 11px;
  line-height: 18px;
  color: #fff;
  margin-right: 4px;
}
.tasks__swatch {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 2px;
  margin-right: 6px;
}
.tasks__subtasks {
  color: var(--el-text-color-secondary);
}
.tasks__filters {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--tb-space-3);
  margin-bottom: var(--tb-space-4);
}
.tasks__board {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: var(--tb-space-4);
  align-items: start;
}
.tasks__column {
  background: var(--el-fill-color-light);
  border-radius: var(--tb-radius);
  padding: var(--tb-space-3);
  display: grid;
  gap: var(--tb-space-2);
}
.tasks__column-head {
  font-weight: 700;
  margin-bottom: var(--tb-space-1);
}
.tasks__count {
  color: var(--el-text-color-secondary);
  font-weight: 400;
}
.tasks__column {
  min-height: 120px;
  transition: background 0.15s;
}
.tasks__column--over {
  background: var(--el-color-primary-light-9);
  outline: 2px dashed var(--el-color-primary-light-5);
}
.tasks__card {
  cursor: grab;
}
.tasks__card--dragging {
  opacity: 0.4;
}
.tasks__card--before {
  box-shadow: 0 -3px 0 var(--el-color-primary);
}
.tasks__empty {
  text-align: center;
  padding: var(--tb-space-4) 0;
  color: var(--el-text-color-placeholder);
  font-size: var(--tb-font-caption);
}
.tasks__card :deep(.el-card__body) {
  padding: var(--tb-space-3);
}
.tasks__title {
  margin-bottom: var(--tb-space-2);
}
.tasks__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--tb-space-2);
  font-size: var(--tb-font-caption);
  color: var(--el-text-color-secondary);
}
.tasks__assignee {
  display: flex;
  margin-bottom: var(--tb-space-2);
  align-items: center;
  gap: var(--tb-space-1);
  color: var(--el-text-color-regular);
  white-space: nowrap;
}
.tasks__avatars {
  display: inline-flex;
}
.tasks__avatar {
  font-size: 10px;
  border: 2px solid var(--el-bg-color);
  box-sizing: content-box;
}
.tasks__avatar + .tasks__avatar {
  margin-left: -8px;
}
.tasks__late {
  color: var(--el-color-danger);
  font-weight: 600;
}
</style>
