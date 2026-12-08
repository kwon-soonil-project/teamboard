<script setup lang="ts">
import { ref } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import PageHeader from '@/components/common/PageHeader.vue'
import { meetings, milestones, statusLabels, tasks } from '@/mocks/sample'

// 예시 데이터로 채운 화면입니다. 작업·간트, 회의 기능에서 실제 화면으로 바꿉니다.
const view = ref<'calendar' | 'gantt'>('calendar')
const month = ref(new Date('2026-12-08'))

type Item = { kind: 'task' | 'milestone' | 'meeting'; text: string }
function itemsOn(day: string): Item[] {
  return [
    ...milestones
      .filter((m) => m.dueDate === day)
      .map((m) => ({ kind: 'milestone' as const, text: `◆ ${m.name}` })),
    ...meetings
      .filter((m) => m.date === day)
      .map((m) => ({ kind: 'meeting' as const, text: `${m.time} ${m.title}` })),
    ...tasks
      .filter((t) => t.dueDate === day)
      .map((t) => ({ kind: 'task' as const, text: `${t.title} 마감` })),
  ]
}

// 간트: 11/24 ~ 12/27 (5주)
const start = Date.parse('2026-11-24')
const DAYS = 35
const dayIndex = (d: string) => Math.round((Date.parse(d) - start) / 86_400_000)
const weeks = Array.from({ length: 5 }, (_, i) => {
  const d = new Date(start + i * 7 * 86_400_000)
  return `${d.getMonth() + 1}/${d.getDate()}`
})
const todayLeft = `${(dayIndex('2026-12-08') / DAYS) * 100}%`
const bar = (s: string, e: string) => ({
  left: `${(dayIndex(s) / DAYS) * 100}%`,
  width: `${((dayIndex(e) - dayIndex(s) + 1) / DAYS) * 100}%`,
})
</script>

<template>
  <div>
    <PageHeader title="일정">
      <template #actions>
        <el-button :icon="Plus">마일스톤</el-button>
        <el-button type="primary" :icon="Plus">회의 등록</el-button>
      </template>
    </PageHeader>

    <div class="toolbar">
      <el-radio-group v-model="view">
        <el-radio-button value="calendar">캘린더</el-radio-button>
        <el-radio-button value="gantt">간트</el-radio-button>
      </el-radio-group>
      <div class="legend">
        <span class="chip chip--milestone">마일스톤</span>
        <span class="chip chip--meeting">회의</span>
        <span class="chip chip--task">작업 마감</span>
      </div>
    </div>

    <el-card v-if="view === 'calendar'" shadow="never">
      <el-calendar v-model="month">
        <template #date-cell="{ data }">
          <div class="cell">
            <div class="cell__day">{{ Number(data.day.slice(8)) }}</div>
            <div
              v-for="(it, i) in itemsOn(data.day)"
              :key="i"
              :class="['chip', `chip--${it.kind}`]"
            >
              {{ it.text }}
            </div>
          </div>
        </template>
      </el-calendar>
    </el-card>

    <el-card v-else shadow="never">
      <div class="gantt">
        <div class="gantt__row gantt__row--head">
          <div class="gantt__name">작업</div>
          <div class="gantt__track">
            <span
              v-for="(w, i) in weeks"
              :key="w"
              class="gantt__week"
              :style="{ left: `${((i * 7) / DAYS) * 100}%` }"
              >{{ w }}</span
            >
          </div>
        </div>
        <div v-for="t in tasks" :key="t.id" class="gantt__row">
          <div class="gantt__name">
            {{ t.title }}
            <span class="muted">{{ statusLabels[t.status] }}</span>
          </div>
          <div class="gantt__track">
            <div class="gantt__today" :style="{ left: todayLeft }" />
            <div
              :class="['gantt__bar', `gantt__bar--${t.status}`]"
              :style="bar(t.startDate, t.dueDate)"
            >
              <div class="gantt__fill" :style="{ width: `${t.progress}%` }" />
            </div>
          </div>
        </div>
        <div v-for="m in milestones" :key="`m${m.id}`" class="gantt__row">
          <div class="gantt__name">◆ {{ m.name }}</div>
          <div class="gantt__track">
            <div class="gantt__today" :style="{ left: todayLeft }" />
            <div class="gantt__diamond" :style="{ left: bar(m.dueDate, m.dueDate).left }" />
          </div>
        </div>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--tb-space-4);
}
.legend {
  display: flex;
  gap: var(--tb-space-2);
}
.cell {
  height: 100%;
  overflow: hidden;
}
.cell__day {
  margin-bottom: 2px;
}
.chip {
  display: block;
  padding: 0 6px;
  margin-bottom: 2px;
  border-radius: 4px;
  font-size: 11px;
  line-height: 18px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.legend .chip {
  display: inline-block;
  font-size: var(--tb-font-caption);
}
.chip--milestone {
  background: var(--el-color-danger-light-9);
  color: var(--el-color-danger);
}
.chip--meeting {
  background: var(--el-color-success-light-9);
  color: var(--el-color-success-dark-2);
}
.chip--task {
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
}
:deep(.el-calendar-table .el-calendar-day) {
  height: 96px;
}
.gantt__row {
  display: flex;
  align-items: center;
  height: 36px;
  border-bottom: 1px solid var(--el-border-color-lighter);
}
.gantt__row--head {
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
}
.gantt__name {
  width: 220px;
  flex-shrink: 0;
  display: flex;
  justify-content: space-between;
  padding-right: var(--tb-space-3);
}
.gantt__track {
  position: relative;
  flex: 1;
  height: 100%;
}
.gantt__week {
  position: absolute;
  top: 10px;
}
.gantt__today {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 2px;
  background: var(--el-color-danger-light-5);
}
.gantt__bar {
  position: absolute;
  top: 9px;
  height: 18px;
  border-radius: 4px;
  overflow: hidden;
  background: var(--el-color-primary-light-7);
}
.gantt__bar--DONE {
  background: var(--el-color-success-light-5);
}
.gantt__bar--TODO {
  background: var(--el-fill-color-darker);
}
.gantt__fill {
  height: 100%;
  background: var(--el-color-primary);
  opacity: 0.6;
}
.gantt__diamond {
  position: absolute;
  top: 11px;
  width: 12px;
  height: 12px;
  transform: rotate(45deg);
  background: var(--el-color-danger);
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
}
</style>
