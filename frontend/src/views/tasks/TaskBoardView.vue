<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import {
  TODAY,
  assigneeFull,
  assigneeShort,
  byProject,
  members,
  milestones,
  priorityLabel,
  priorityTag,
  statusLabel,
  tasks,
  type TaskStatus,
} from '@/mocks/projectData'

const route = useRoute()
const projectId = computed(() => Number(route.params.projectId))

const view = ref<'board' | 'list'>('board')
const assignee = ref('')

const filtered = computed(() =>
  byProject(tasks, projectId.value).filter(
    (t) => !assignee.value || t.assignees.includes(assignee.value),
  ),
)
const columns = computed(() =>
  (Object.keys(statusLabel) as TaskStatus[]).map((s) => ({
    status: s,
    label: statusLabel[s],
    items: filtered.value.filter((t) => t.status === s).sort((x, y) => x.sortOrder - y.sortOrder),
  })),
)

/**
 * 작업 이동을 반영하는 한 곳. 지금은 예시 데이터만 바꿉니다.
 * TODO(작업 기능): taskApi.move(taskId, { status, sortOrder }) 호출로 바꿔 주세요.
 */
function onMove(taskId: number, status: TaskStatus, sortOrder: number) {
  const task = tasks.find((t) => t.id === taskId)
  if (!task) return
  task.status = status
  task.sortOrder = sortOrder
}

/** 놓을 자리의 위(a)·아래(b) 카드로 새 sortOrder 를 정합니다. */
function sortOrderBetween(above?: { sortOrder: number }, below?: { sortOrder: number }) {
  if (above && below) return (above.sortOrder + below.sortOrder) / 2
  if (below) return below.sortOrder - 1
  if (above) return above.sortOrder + 1
  return 1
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
  onMove(id, status, sortOrderBetween(others[index - 1], others[index]))
}

const milestoneName = (id: number) => milestones.find((m) => m.id === id)?.title ?? ''
</script>

<template>
  <div>
    <PageHeader title="작업" description="카드를 끌어 다른 열에 놓으면 상태가 바뀝니다">
      <template #actions>
        <el-button type="primary" disabled>새 작업</el-button>
      </template>
    </PageHeader>

    <div class="tasks__filters">
      <el-radio-group v-model="view">
        <el-radio-button value="board">칸반</el-radio-button>
        <el-radio-button value="list">목록</el-radio-button>
      </el-radio-group>
      <el-select v-model="assignee" placeholder="담당자 전체" clearable style="width: 160px">
        <el-option v-for="m in members" :key="m.id" :label="m.name" :value="m.name" />
      </el-select>
    </div>

    <div v-if="view === 'board'" class="tasks__board">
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
          draggable="true"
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
        >
          <div class="tasks__title">{{ t.title }}</div>
          <el-tooltip :content="assigneeFull(t.assignees)" placement="top" :show-after="300">
            <div class="tasks__assignee" data-test="task-assignee">
              <span class="tasks__avatars">
                <el-avatar
                  v-for="name in t.assignees.slice(0, 3)"
                  :key="name"
                  :size="20"
                  class="tasks__avatar"
                >
                  {{ name.slice(0, 1) }}
                </el-avatar>
              </span>
              <span>{{ assigneeShort(t.assignees) }}</span>
            </div>
          </el-tooltip>
          <div class="tasks__meta">
            <el-tag size="small" :type="priorityTag[t.priority]">{{
              priorityLabel[t.priority]
            }}</el-tag>
            <span :class="{ tasks__late: t.status !== 'DONE' && t.dueDate <= TODAY }">
              ~{{ t.dueDate.slice(5) }}
            </span>
          </div>
        </el-card>
        <div v-if="!col.items.length" class="tasks__empty">여기로 끌어다 놓기</div>
      </section>
    </div>

    <el-card v-else shadow="never">
      <el-table :data="filtered">
        <el-table-column prop="title" label="작업" />
        <el-table-column label="상태" width="100">
          <template #default="{ row }">{{ statusLabel[row.status as TaskStatus] }}</template>
        </el-table-column>
        <el-table-column label="우선순위" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="priorityTag[row.priority as keyof typeof priorityTag]">
              {{ priorityLabel[row.priority as keyof typeof priorityLabel] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="담당" width="140">
          <template #default="{ row }">{{ assigneeFull(row.assignees) }}</template>
        </el-table-column>
        <el-table-column label="기간" width="200">
          <template #default="{ row }">{{ row.startDate }} ~ {{ row.dueDate.slice(5) }}</template>
        </el-table-column>
        <el-table-column label="마일스톤" width="170">
          <template #default="{ row }">{{ milestoneName(row.milestoneId) }}</template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.tasks__filters {
  display: flex;
  justify-content: space-between;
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
