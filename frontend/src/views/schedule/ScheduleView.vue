<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/common/PageHeader.vue'
import {
  calendarApi,
  isConflict,
  milestoneApi,
  STATUS_LABEL,
  taskApi,
  type Milestone,
  type Task,
} from '@/api/tasks'
import { useWorkspaceStore } from '@/stores/workspace'
import { listMeetings } from '@/api/meetings'
import { demoTaskData } from '@/mocks/taskDemo'
import { meetings as demoMeetings } from '@/mocks/projectData'
import { useProjectEvents } from '@/realtime/useProjectEvents'
import { ganttLinks } from '@/utils/ganttLinks'
import { addDays, assigneeShort, dragDates, todayIso, type DragMode } from '@/utils/taskFormat'

const route = useRoute()
const projectId = computed(() => Number(route.params.projectId))
/** 로그인 없이 화면만 볼 때는 API가 실패하면 예시 데이터로 보여 줍니다. */
const devDemo = import.meta.env.DEV && import.meta.env.VITE_DEV_SKIP_AUTH === 'true'

const TODAY = todayIso()
const view = ref<'gantt' | 'calendar'>('gantt')
const calendarDate = ref(new Date())

interface ScheduleMeeting {
  id: string
  date: string
  time: string
  title: string
  place: string
}

const tasks = ref<Task[]>([])
const projectMilestones = ref<Milestone[]>([])
const projectMeetings = ref<ScheduleMeeting[]>([])
const loading = ref(false)

/** 지난달 1일 ~ 석 달 뒤 말일을 불러옵니다. (서버 최대 400일) */
function loadRange() {
  const now = new Date()
  return {
    from: todayIso(new Date(now.getFullYear(), now.getMonth() - 1, 1)),
    to: todayIso(new Date(now.getFullYear(), now.getMonth() + 4, 0)),
  }
}

async function load() {
  loading.value = true
  const { from, to } = loadRange()
  try {
    const [cal, meetings] = await Promise.all([
      calendarApi.get(projectId.value, from, to),
      listMeetings(projectId.value, `${from}T00:00:00`, `${to}T23:59:59`),
    ])
    demo.value = false
    tasks.value = cal.tasks
    projectMilestones.value = cal.milestones
    projectMeetings.value = meetings
      .filter((m) => !m.cancelled)
      .map((m) => ({
        id: `${m.meetingId}-${m.originalStartAt}`,
        date: m.startAt.slice(0, 10),
        time: m.startAt.slice(11, 16),
        title: m.title,
        place: m.location ?? m.meetingUrl ?? '',
      }))
  } catch {
    if (devDemo) {
      demo.value = true
      const d = demoTaskData(projectId.value)
      tasks.value = d.tasks
      projectMilestones.value = d.milestones
      projectMeetings.value = demoMeetings
        .filter((m) => m.projectId === projectId.value)
        .map((m) => ({ ...m, id: String(m.id) }))
    } else {
      ElMessage.error('일정을 불러오지 못했습니다.')
    }
  } finally {
    loading.value = false
  }
}
watch(projectId, load, { immediate: true })

// 실시간: 작업·마일스톤·회의가 바뀌면 잠시 모았다가 다시 불러옵니다.
const SCHEDULE_EVENTS = [
  'TASK_CREATED',
  'TASK_UPDATED',
  'TASK_MOVED',
  'TASK_DELETED',
  'MILESTONE_CREATED',
  'MILESTONE_UPDATED',
  'MILESTONE_DELETED',
  'MEETING_CREATED',
  'MEETING_UPDATED',
  'MEETING_DELETED',
  'MEETING_RESPONSE_UPDATED',
]
let reloadTimer: ReturnType<typeof setTimeout> | undefined
function scheduleReload() {
  clearTimeout(reloadTimer)
  reloadTimer = setTimeout(load, 300)
}
// 이벤트만 받습니다(useProjectSocket 은 화면을 떠날 때 상단바 접속자까지 지움).
useProjectEvents(projectId, SCHEDULE_EVENTS, (e) => (e ? scheduleReload() : load()))

// ── 간트 막대 끌기: 가운데를 끌면 옮기고, 양 끝을 끌면 시작일·마감일을 바꿉니다. (EDITOR 이상)
const workspace = useWorkspaceStore()
const demo = ref(false)
const canEdit = computed(() => demo.value || workspace.can('EDITOR'))
interface Drag {
  kind: 'task' | 'milestone'
  id: number
  mode: DragMode
  startX: number
  dayWidth: number
  delta: number
}
const drag = ref<Drag | null>(null)

function startDrag(e: PointerEvent, kind: Drag['kind'], id: number, mode: DragMode) {
  if (!canEdit.value || e.button !== 0) return
  const track = (e.currentTarget as HTMLElement).closest('.gantt__track') as HTMLElement | null
  if (!track) return
  e.preventDefault()
  drag.value = {
    kind,
    id,
    mode,
    startX: e.clientX,
    dayWidth: track.clientWidth / days.value.length,
    delta: 0,
  }
  window.addEventListener('pointermove', onDragMove)
  window.addEventListener('pointerup', endDrag, { once: true })
}
function onDragMove(e: PointerEvent) {
  if (drag.value)
    drag.value.delta = Math.round((e.clientX - drag.value.startX) / drag.value.dayWidth)
}
async function endDrag() {
  window.removeEventListener('pointermove', onDragMove)
  const d = drag.value
  drag.value = null
  if (!d || d.delta === 0) return
  try {
    if (d.kind === 'task') {
      const t = tasks.value.find((x) => x.id === d.id)
      if (!t) return
      const dates = dragDates(t, d.mode, d.delta)
      if (demo.value) return void Object.assign(t, dates)
      Object.assign(
        t,
        await taskApi.update(projectId.value, t.id, { version: t.version, ...dates }),
      )
    } else {
      const m = projectMilestones.value.find((x) => x.id === d.id)
      if (!m?.dueDate) return
      const dueDate = addDays(m.dueDate, d.delta)
      if (demo.value) return void (m.dueDate = dueDate)
      Object.assign(
        m,
        await milestoneApi.update(projectId.value, m.id, { version: m.version, dueDate }),
      )
    }
  } catch (e) {
    ElMessage.error(
      isConflict(e)
        ? '다른 사람이 먼저 수정했습니다. 최신 일정으로 다시 그립니다.'
        : '날짜를 바꾸지 못했습니다.',
    )
    await load()
  }
}

/** 간트에 그릴 작업: 날짜가 하나도 없으면 빼고, 한쪽만 있으면 하루짜리로 그립니다. 끄는 중이면 미리 보기 날짜로. */
const projectTasks = computed(() =>
  tasks.value.flatMap((t) => {
    const d = drag.value
    const dates = d?.kind === 'task' && d.id === t.id ? dragDates(t, d.mode, d.delta) : t
    const start = dates.startDate ?? dates.dueDate
    const end = dates.dueDate ?? dates.startDate
    return start && end ? [{ ...t, start, end }] : []
  }),
)
const datedMilestones = computed(() =>
  projectMilestones.value.flatMap((m) => {
    if (!m.dueDate) return []
    const d = drag.value
    const dueDate =
      d?.kind === 'milestone' && d.id === m.id ? addDays(m.dueDate, d.delta) : m.dueDate
    return [{ ...m, dueDate }]
  }),
)

// ── 간트: 가장 이른 시작일 ~ 가장 늦은 마감일을 하루 단위로 나눕니다.
const DAY = 86_400_000
const toTime = (d: string) => new Date(`${d}T00:00:00`).getTime()
let frozenRange: { start: string; end: string } | null = null
const range = computed(() => {
  // 끄는 동안에는 눈금이 흔들리지 않게 범위를 고정합니다.
  if (drag.value && frozenRange) return frozenRange
  const dates = [
    ...projectTasks.value.flatMap((t) => [t.start, t.end]),
    ...datedMilestones.value.map((m) => m.dueDate),
    TODAY, // 오늘 세로선이 늘 보이게
  ].sort()
  frozenRange = { start: dates[0] ?? TODAY, end: dates[dates.length - 1] ?? TODAY }
  return frozenRange
})
const days = computed(() => {
  const n = (toTime(range.value.end) - toTime(range.value.start)) / DAY + 1
  return Array.from({ length: n }, (_, i) => {
    const d = new Date(toTime(range.value.start) + i * DAY)
    return {
      label: d.getDate(),
      month: d.getMonth() + 1,
      weekend: d.getDay() % 6 === 0,
      today: todayIso(d) === TODAY,
    }
  })
})
const pct = (date: string, plusDay = 0) =>
  (((toTime(date) - toTime(range.value.start)) / DAY + plusDay) / days.value.length) * 100
const barStyle = (start: string, end: string) => ({
  left: `${pct(start)}%`,
  width: `${pct(end, 1) - pct(start)}%`,
})

// ── 선후 관계 화살표: 작업 행 위에 SVG를 겹쳐 그립니다. 막대 끄는 중에도 따라 움직입니다.
const ROW_HEIGHT = 32
const LEGEND_STATUSES = ['TODO', 'IN_PROGRESS', 'REVIEW', 'DONE'] as const
const NAME_WIDTH = 200
const tasksBox = ref<HTMLElement | null>(null)
const trackWidth = ref(0)
let resizeObserver: ResizeObserver | undefined
watch(tasksBox, (el) => {
  resizeObserver?.disconnect()
  if (!el || typeof ResizeObserver === 'undefined') return
  resizeObserver = new ResizeObserver(() => (trackWidth.value = el.clientWidth - NAME_WIDTH))
  resizeObserver.observe(el)
})
onBeforeUnmount(() => resizeObserver?.disconnect())
const links = computed(() => {
  const w = trackWidth.value
  if (w <= 0) return []
  return ganttLinks(
    projectTasks.value.map((t, row) => ({
      id: t.id,
      row,
      left: (pct(t.start) / 100) * w,
      right: (pct(t.end, 1) / 100) * w,
      start: t.start,
      end: t.end,
      predecessorIds: t.predecessorIds ?? [],
    })),
    ROW_HEIGHT,
  )
})
const titleOf = (id: number) => tasks.value.find((t) => t.id === id)?.title ?? `#${id}`
const isOverdue = (t: Task) => t.status !== 'DONE' && !!t.dueDate && t.dueDate < TODAY
function barTooltip(t: Task & { start: string; end: string }) {
  const base = `${STATUS_LABEL[t.status]}${isOverdue(t) ? ' (마감 지남)' : ''} · ${t.start} ~ ${t.end}`
  const preds = t.predecessorIds ?? []
  return preds.length ? `${base} · 선행: ${preds.map(titleOf).join(', ')}` : base
}

// ── 캘린더: 날짜별로 마감 작업·마일스톤·회의를 모읍니다.
function eventsOn(date: string) {
  return [
    ...datedMilestones.value
      .filter((m) => m.dueDate === date)
      .map((m) => ({ key: `m${m.id}`, kind: 'milestone', text: `◆ ${m.name}` })),
    ...projectMeetings.value
      .filter((m) => m.date === date)
      .map((m) => ({ key: `c${m.id}`, kind: 'meeting', text: `${m.time} ${m.title}` })),
    ...tasks.value
      .filter((t) => t.dueDate === date)
      .map((t) => ({ key: `t${t.id}`, kind: 'task', text: `마감: ${t.title}` })),
  ]
}
</script>

<template>
  <div>
    <PageHeader
      title="일정"
      description="간트 / 캘린더, 마일스톤·회의. 간트 막대를 끌면 날짜가 바뀝니다"
    >
      <template #actions>
        <el-radio-group v-model="view">
          <el-radio-button value="gantt">간트</el-radio-button>
          <el-radio-button value="calendar">캘린더</el-radio-button>
        </el-radio-group>
      </template>
    </PageHeader>

    <el-empty
      v-if="!loading && !projectTasks.length && !datedMilestones.length"
      description="날짜가 있는 작업·마일스톤이 없습니다"
    />

    <template v-else>
      <el-card v-if="view === 'gantt'" shadow="never" class="gantt">
        <div class="gantt__legend" data-test="gantt-legend">
          <span v-for="s in LEGEND_STATUSES" :key="s"
            ><i :class="['gantt__chip', `gantt__bar--${s}`]" />{{ STATUS_LABEL[s] }}</span
          >
          <span><i class="gantt__chip gantt__bar--overdue" />마감 지남</span>
          <span><i class="gantt__line" />선후 관계</span>
          <span><i class="gantt__line gantt__line--bad" />선행 작업보다 먼저 시작</span>
        </div>
        <div class="gantt__body">
          <div
            class="gantt__today"
            :style="{
              left: `calc(${NAME_WIDTH}px + (100% - ${NAME_WIDTH}px) * ${pct(TODAY, 0.5) / 100})`,
            }"
            data-test="gantt-today"
          />
          <div class="gantt__row gantt__head">
            <div class="gantt__name">작업</div>
            <div class="gantt__track gantt__days">
              <span
                v-for="(d, i) in days"
                :key="i"
                :class="{ gantt__weekend: d.weekend, 'gantt__today-label': d.today }"
                :title="d.today ? '오늘' : undefined"
                :style="{ width: `${100 / days.length}%` }"
              >
                {{ d.label === 1 || i === 0 ? `${d.month}/${d.label}` : d.label }}
              </span>
            </div>
          </div>

          <div v-if="datedMilestones.length" class="gantt__row gantt__milestones">
            <div class="gantt__name">마일스톤</div>
            <div class="gantt__track">
              <el-tooltip
                v-for="m in datedMilestones"
                :key="m.id"
                :content="`${m.name} (${m.dueDate})`"
              >
                <span
                  :class="['gantt__diamond', { 'gantt__diamond--editable': canEdit }]"
                  :style="{ left: `${pct(m.dueDate, 0.5)}%` }"
                  @pointerdown="startDrag($event, 'milestone', m.id, 'move')"
                  >◆</span
                >
              </el-tooltip>
            </div>
          </div>

          <div ref="tasksBox" class="gantt__tasks">
            <svg
              v-if="links.length"
              class="gantt__links"
              :width="trackWidth"
              :height="projectTasks.length * ROW_HEIGHT"
              :style="{ left: `${NAME_WIDTH}px` }"
              data-test="gantt-links"
            >
              <defs>
                <marker
                  id="gantt-arrow"
                  viewBox="0 0 8 8"
                  refX="8"
                  refY="4"
                  markerWidth="5"
                  markerHeight="5"
                  orient="auto"
                >
                  <path d="M0,0 L8,4 L0,8 z" class="gantt__arrowhead" />
                </marker>
                <marker
                  id="gantt-arrow-bad"
                  viewBox="0 0 8 8"
                  refX="8"
                  refY="4"
                  markerWidth="5"
                  markerHeight="5"
                  orient="auto"
                >
                  <path d="M0,0 L8,4 L0,8 z" class="gantt__arrowhead gantt__arrowhead--bad" />
                </marker>
              </defs>
              <path
                v-for="l in links"
                :key="l.key"
                :d="l.d"
                :class="['gantt__link', { 'gantt__link--bad': l.violated }]"
                :marker-end="`url(#${l.violated ? 'gantt-arrow-bad' : 'gantt-arrow'})`"
                data-test="gantt-link"
              />
            </svg>
            <div v-for="t in projectTasks" :key="t.id" class="gantt__row gantt__task-row">
              <div class="gantt__name">
                {{ t.title }}
                <span class="gantt__who">{{ assigneeShort(t.assignees) }}</span>
              </div>
              <div class="gantt__track">
                <el-tooltip :content="barTooltip(t)" :disabled="drag != null">
                  <div
                    :class="[
                      'gantt__bar',
                      `gantt__bar--${t.status}`,
                      {
                        'gantt__bar--overdue': isOverdue(t),
                        'gantt__bar--editable': canEdit,
                        'gantt__bar--dragging': drag?.kind === 'task' && drag.id === t.id,
                      },
                    ]"
                    :style="barStyle(t.start, t.end)"
                    data-test="gantt-bar"
                    @pointerdown="startDrag($event, 'task', t.id, 'move')"
                  >
                    <template v-if="canEdit">
                      <span
                        class="gantt__handle gantt__handle--start"
                        @pointerdown.stop="startDrag($event, 'task', t.id, 'start')"
                      />
                      <span
                        class="gantt__handle gantt__handle--end"
                        @pointerdown.stop="startDrag($event, 'task', t.id, 'end')"
                      />
                    </template>
                  </div>
                </el-tooltip>
              </div>
            </div>
          </div>
        </div>
      </el-card>

      <el-card v-else shadow="never">
        <el-calendar v-model="calendarDate">
          <template #date-cell="{ data }">
            <div class="cal__day">{{ data.day.slice(8) }}</div>
            <div
              v-for="e in eventsOn(data.day)"
              :key="e.key"
              :class="['cal__event', `cal__event--${e.kind}`]"
            >
              {{ e.text }}
            </div>
          </template>
        </el-calendar>
      </el-card>

      <el-card shadow="never" class="schedule__meetings">
        <template #header>회의</template>
        <el-table :data="projectMeetings" size="small">
          <el-table-column prop="date" label="날짜" width="120" />
          <el-table-column prop="time" label="시간" width="80" />
          <el-table-column prop="title" label="회의" />
          <el-table-column prop="place" label="장소" width="160" />
        </el-table>
      </el-card>
    </template>
  </div>
</template>

<style scoped>
.gantt :deep(.el-card__body) {
  overflow-x: auto;
}
.gantt__row {
  display: flex;
  align-items: center;
  min-height: 32px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  min-width: 1060px;
}
.gantt__tasks {
  position: relative;
  min-width: 1060px;
}
.gantt__task-row {
  height: 32px;
  min-height: 0;
  box-sizing: border-box;
}
.gantt__links {
  position: absolute;
  top: 0;
  pointer-events: none;
  overflow: visible;
}
.gantt__link {
  fill: none;
  stroke: var(--el-color-primary-dark-2);
  stroke-width: 2;
  stroke-linejoin: round;
}
.gantt__link--bad {
  stroke: var(--el-color-danger);
  stroke-dasharray: 4 3;
}
.gantt__arrowhead {
  fill: var(--el-color-primary-dark-2);
}
.gantt__arrowhead--bad {
  fill: var(--el-color-danger);
}
.gantt__head {
  font-size: var(--tb-font-caption);
  color: var(--el-text-color-secondary);
}
.gantt__name {
  width: 200px;
  flex-shrink: 0;
  padding-right: var(--tb-space-2);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.gantt__who {
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
  margin-left: var(--tb-space-1);
}
.gantt__track {
  position: relative;
  flex: 1;
  height: 32px;
}
.gantt__days {
  display: flex;
}
.gantt__days span {
  display: flex;
  align-items: center;
  justify-content: center;
}
.gantt__weekend {
  color: var(--el-color-danger-light-3);
}
.gantt__bar {
  position: absolute;
  top: 8px;
  height: 16px;
  border-radius: 4px;
}
.gantt__bar--editable {
  cursor: grab;
  touch-action: none;
}
.gantt__bar--dragging {
  cursor: grabbing;
  opacity: 0.8;
  outline: 2px solid var(--el-color-primary-light-5);
}
.gantt__handle {
  position: absolute;
  top: 0;
  width: 8px;
  height: 100%;
  cursor: ew-resize;
}
.gantt__handle--start {
  left: 0;
}
.gantt__handle--end {
  right: 0;
}
.gantt__diamond--editable {
  cursor: grab;
  touch-action: none;
}
.gantt__bar--DONE {
  background: var(--el-color-success-light-3);
}
.gantt__bar--IN_PROGRESS {
  background: var(--el-color-primary);
}
.gantt__bar--REVIEW {
  background: var(--el-color-warning);
}
/* 할 일: 아직 시작 전이라 테두리만 */
.gantt__bar--TODO {
  background: var(--el-color-info-light-9);
  border: 1.5px solid var(--el-color-info);
  box-sizing: border-box;
}
.gantt__bar--overdue {
  box-shadow: 0 0 0 2px var(--el-color-danger);
}
.gantt__diamond {
  position: absolute;
  top: 6px;
  transform: translateX(-50%);
  color: var(--el-color-danger);
  cursor: default;
}
.gantt__body {
  position: relative;
  min-width: 1060px;
}
/* 오늘 세로선: 날짜 머리 아래부터 끝까지 */
.gantt__today {
  position: absolute;
  top: 32px;
  bottom: 0;
  width: 2px;
  transform: translateX(-50%);
  background: var(--el-color-danger);
  opacity: 0.7;
  pointer-events: none;
  z-index: 2;
}
.gantt__today-label {
  color: #fff;
  background: var(--el-color-danger);
  border-radius: 4px;
  font-weight: 700;
}
.gantt__legend {
  display: flex;
  flex-wrap: wrap;
  gap: var(--tb-space-4);
  margin-bottom: var(--tb-space-3);
  font-size: var(--tb-font-caption);
  color: var(--el-text-color-secondary);
}
.gantt__legend span {
  display: inline-flex;
  align-items: center;
  gap: var(--tb-space-1);
}
.gantt__chip {
  display: inline-block;
  width: 16px;
  height: 10px;
  border-radius: 3px;
}
.gantt__chip.gantt__bar--overdue {
  background: var(--el-bg-color);
}
.gantt__line {
  display: inline-block;
  width: 18px;
  border-top: 2px solid var(--el-color-primary-dark-2);
}
.gantt__line--bad {
  border-top: 2px dashed var(--el-color-danger);
}
.cal__day {
  font-size: var(--tb-font-caption);
  margin-bottom: 2px;
}
.cal__event {
  font-size: 11px;
  line-height: 1.5;
  padding: 0 4px;
  border-radius: 3px;
  margin-bottom: 2px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.cal__event--milestone {
  background: var(--el-color-danger-light-9);
  color: var(--el-color-danger);
  font-weight: 600;
}
.cal__event--meeting {
  background: var(--el-color-success-light-9);
  color: var(--el-color-success-dark-2);
}
.cal__event--task {
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
}
.schedule__meetings {
  margin-top: var(--tb-space-4);
}
</style>
