<script setup lang="ts">
/**
 * 간트 차트 (기본 틀). Frappe Gantt로 작업·마일스톤을 그리고, 막대를 끌어 날짜를 바꾸면 저장합니다.
 * 작업 사이 선후 관계 화살표는 v0.2에서 추가합니다. 모양은 사용자와 함께 다듬습니다.
 */
import { computed, onBeforeUnmount, onMounted, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import Gantt from 'frappe-gantt'
import 'frappe-gantt/style.css'
import { calendarApi, isConflict, milestoneApi, taskApi, type CalendarData } from '@/api/tasks'
import { parseGanttId, toGanttItems, toIsoDate } from '@/utils/gantt'

const route = useRoute()
const projectId = computed(() => Number(route.params.projectId))

const viewMode = ref<'Day' | 'Week' | 'Month'>('Week')
const container = ref<HTMLElement | null>(null)
const chart = shallowRef<Gantt | null>(null)
const data = ref<CalendarData | null>(null)
const loading = ref(false)
const empty = computed(
  () => !!data.value && toGanttItems(data.value.tasks, data.value.milestones).length === 0,
)

/** 오늘 기준 앞 3개월 ~ 뒤 6개월을 불러옵니다. (서버 최대 400일) */
function range() {
  const now = new Date()
  const from = new Date(now.getFullYear(), now.getMonth() - 3, 1)
  const to = new Date(now.getFullYear(), now.getMonth() + 7, 0)
  return { from: toIsoDate(from), to: toIsoDate(to) }
}

async function load() {
  loading.value = true
  try {
    const { from, to } = range()
    data.value = await calendarApi.get(projectId.value, from, to)
    render()
  } catch {
    ElMessage.error('일정을 불러오지 못했습니다.')
  } finally {
    loading.value = false
  }
}

function render() {
  if (!container.value || !data.value) return
  const items = toGanttItems(data.value.tasks, data.value.milestones)
  if (items.length === 0) return
  if (chart.value) {
    chart.value.refresh(items)
    return
  }
  container.value.innerHTML = ''
  chart.value = new Gantt(container.value, items, {
    view_mode: viewMode.value,
    language: 'ko',
    readonly_progress: true,
    today_button: false,
    on_date_change: (item, start, end) => void saveDates(item.id, toIsoDate(start), toIsoDate(end)),
  })
}

async function saveDates(ganttId: string, start: string, end: string) {
  if (!data.value) return
  const { kind, id } = parseGanttId(ganttId)
  try {
    if (kind === 'task') {
      const task = data.value.tasks.find((t) => t.id === id)
      if (!task) return
      Object.assign(
        task,
        await taskApi.update(projectId.value, id, {
          version: task.version,
          startDate: start,
          dueDate: end,
        }),
      )
    } else {
      const m = data.value.milestones.find((x) => x.id === id)
      if (!m) return
      Object.assign(
        m,
        await milestoneApi.update(projectId.value, id, { version: m.version, dueDate: end }),
      )
    }
  } catch (e) {
    ElMessage.error(
      isConflict(e)
        ? '다른 사람이 먼저 수정했습니다. 최신 일정으로 다시 그립니다.'
        : '날짜를 저장하지 못했습니다.',
    )
    await load()
  }
}

watch(viewMode, (mode) => chart.value?.change_view_mode(mode))
onMounted(load)
onBeforeUnmount(() => {
  chart.value = null
})
</script>

<template>
  <div class="gantt-view">
    <div class="gantt-view__toolbar">
      <h2>간트 차트</h2>
      <el-radio-group v-model="viewMode" size="small">
        <el-radio-button value="Day">일</el-radio-button>
        <el-radio-button value="Week">주</el-radio-button>
        <el-radio-button value="Month">월</el-radio-button>
      </el-radio-group>
      <RouterLink :to="{ name: 'project-tasks', params: { projectId } }">작업 목록</RouterLink>
    </div>
    <div v-loading="loading">
      <el-empty v-if="empty" description="날짜가 있는 작업·마일스톤이 없습니다." />
      <div v-show="!empty" ref="container" class="gantt-view__chart" />
    </div>
  </div>
</template>

<style scoped>
.gantt-view {
  min-width: 0;
}
/* 간트가 화면보다 넓어도 페이지 대신 차트 안에서 가로 스크롤 */
.gantt-view__chart {
  width: 100%;
  overflow: hidden;
}
.gantt-view__toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}
.gantt-view__toolbar h2 {
  margin: 0 auto 0 0;
}
.gantt-view__chart :deep(.gantt-milestone .bar) {
  fill: var(--el-color-warning);
}
.gantt-view__chart :deep(.gantt-done .bar-progress) {
  fill: var(--el-color-success);
}
</style>
