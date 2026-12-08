<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import {
  TODAY,
  assigneeShort,
  byProject,
  meetings,
  milestones,
  statusLabel,
  tasks,
} from '@/mocks/projectData'

const route = useRoute()
const projectId = computed(() => Number(route.params.projectId))

const view = ref<'gantt' | 'calendar'>('gantt')
const calendarDate = ref(new Date(`${TODAY}T00:00:00`))

const projectTasks = computed(() => byProject(tasks, projectId.value))
const projectMilestones = computed(() => byProject(milestones, projectId.value))
const projectMeetings = computed(() => byProject(meetings, projectId.value))

// ── 간트: 가장 이른 시작일 ~ 가장 늦은 마감일을 하루 단위로 나눕니다.
const DAY = 86_400_000
const toTime = (d: string) => new Date(`${d}T00:00:00`).getTime()
const range = computed(() => {
  const dates = [
    ...projectTasks.value.flatMap((t) => [t.startDate, t.dueDate]),
    ...projectMilestones.value.map((m) => m.dueDate),
  ].sort()
  return { start: dates[0] ?? TODAY, end: dates[dates.length - 1] ?? TODAY }
})
const days = computed(() => {
  const n = (toTime(range.value.end) - toTime(range.value.start)) / DAY + 1
  return Array.from({ length: n }, (_, i) => {
    const d = new Date(toTime(range.value.start) + i * DAY)
    return { label: d.getDate(), month: d.getMonth() + 1, weekend: d.getDay() % 6 === 0 }
  })
})
const pct = (date: string, plusDay = 0) =>
  (((toTime(date) - toTime(range.value.start)) / DAY + plusDay) / days.value.length) * 100
const barStyle = (start: string, end: string) => ({
  left: `${pct(start)}%`,
  width: `${pct(end, 1) - pct(start)}%`,
})

// ── 캘린더: 날짜별로 마감 작업·마일스톤·회의를 모읍니다.
function eventsOn(date: string) {
  return [
    ...projectMilestones.value
      .filter((m) => m.dueDate === date)
      .map((m) => ({ key: `m${m.id}`, kind: 'milestone', text: `◆ ${m.title}` })),
    ...projectMeetings.value
      .filter((m) => m.date === date)
      .map((m) => ({ key: `c${m.id}`, kind: 'meeting', text: `${m.time} ${m.title}` })),
    ...projectTasks.value
      .filter((t) => t.dueDate === date)
      .map((t) => ({ key: `t${t.id}`, kind: 'task', text: `마감: ${t.title}` })),
  ]
}
</script>

<template>
  <div>
    <PageHeader title="일정" description="간트 / 캘린더, 마일스톤·회의">
      <template #actions>
        <el-radio-group v-model="view">
          <el-radio-button value="gantt">간트</el-radio-button>
          <el-radio-button value="calendar">캘린더</el-radio-button>
        </el-radio-group>
      </template>
    </PageHeader>

    <el-empty v-if="!projectTasks.length" description="이 프로젝트에는 예시 데이터가 없습니다" />

    <template v-else>
      <el-card v-if="view === 'gantt'" shadow="never" class="gantt">
        <div class="gantt__row gantt__head">
          <div class="gantt__name">작업</div>
          <div class="gantt__track gantt__days">
            <span
              v-for="(d, i) in days"
              :key="i"
              :class="{ gantt__weekend: d.weekend }"
              :style="{ width: `${100 / days.length}%` }"
            >
              {{ d.label === 1 || i === 0 ? `${d.month}/${d.label}` : d.label }}
            </span>
          </div>
        </div>

        <div class="gantt__row gantt__milestones">
          <div class="gantt__name">마일스톤</div>
          <div class="gantt__track">
            <el-tooltip
              v-for="m in projectMilestones"
              :key="m.id"
              :content="`${m.title} (${m.dueDate})`"
            >
              <span class="gantt__diamond" :style="{ left: `${pct(m.dueDate, 0.5)}%` }">◆</span>
            </el-tooltip>
          </div>
        </div>

        <div v-for="t in projectTasks" :key="t.id" class="gantt__row">
          <div class="gantt__name">
            {{ t.title }}
            <span class="gantt__who">{{ assigneeShort(t.assignees) }}</span>
          </div>
          <div class="gantt__track">
            <el-tooltip :content="`${statusLabel[t.status]} · ${t.startDate} ~ ${t.dueDate}`">
              <div
                :class="['gantt__bar', `gantt__bar--${t.status}`]"
                :style="barStyle(t.startDate, t.dueDate)"
              />
            </el-tooltip>
          </div>
        </div>

        <div class="gantt__row">
          <div class="gantt__name" />
          <div class="gantt__track">
            <div class="gantt__today" :style="{ left: `${pct(TODAY, 0.5)}%` }">오늘</div>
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
.gantt__bar--DONE {
  background: var(--el-color-success-light-3);
}
.gantt__bar--IN_PROGRESS {
  background: var(--el-color-primary);
}
.gantt__bar--REVIEW {
  background: var(--el-color-warning);
}
.gantt__bar--TODO {
  background: var(--el-color-info-light-5);
}
.gantt__diamond {
  position: absolute;
  top: 6px;
  transform: translateX(-50%);
  color: var(--el-color-danger);
  cursor: default;
}
.gantt__today {
  position: absolute;
  top: 6px;
  transform: translateX(-50%);
  font-size: var(--tb-font-caption);
  color: var(--el-color-danger);
  font-weight: 700;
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
