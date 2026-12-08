<script setup lang="ts">
/**
 * 작업 목록 (기본 틀). 동작 확인용 최소 화면이고, 디자인·칸반 보드는 사용자와 함께 다듬습니다.
 * 실시간 반영(STOMP)은 실시간 기능이 합쳐진 뒤 load()를 다시 부르거나 목록을 갱신하는 식으로 붙입니다.
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  isConflict,
  milestoneApi,
  PRIORITY_LABEL,
  STATUS_LABEL,
  taskApi,
  type Milestone,
  type Task,
  type TaskPriority,
  type TaskStatus,
} from '@/api/tasks'

const route = useRoute()
const projectId = computed(() => Number(route.params.projectId))

const tasks = ref<Task[]>([])
const milestones = ref<Milestone[]>([])
const loading = ref(false)
const statusFilter = ref<TaskStatus | ''>('')

const statuses = Object.keys(STATUS_LABEL) as TaskStatus[]
const priorities = Object.keys(PRIORITY_LABEL) as TaskPriority[]

async function load() {
  loading.value = true
  try {
    const [t, m] = await Promise.all([
      taskApi.list(projectId.value, statusFilter.value ? { status: statusFilter.value } : {}),
      milestoneApi.list(projectId.value),
    ])
    tasks.value = t
    milestones.value = m
  } catch {
    ElMessage.error('작업을 불러오지 못했습니다.')
  } finally {
    loading.value = false
  }
}

function milestoneName(id: number | null) {
  return milestones.value.find((m) => m.id === id)?.name ?? '-'
}

async function changeStatus(task: Task, status: TaskStatus) {
  try {
    const updated = await taskApi.move(projectId.value, task.id, { version: task.version, status })
    Object.assign(task, updated)
  } catch (e) {
    ElMessage.error(
      isConflict(e)
        ? '다른 사람이 먼저 수정했습니다. 최신 내용으로 다시 불러옵니다.'
        : '상태를 바꾸지 못했습니다.',
    )
    await load()
  }
}

async function remove(task: Task) {
  try {
    await ElMessageBox.confirm(`'${task.title}' 작업을 삭제할까요?`, '작업 삭제', {
      type: 'warning',
    })
  } catch {
    return
  }
  try {
    await taskApi.remove(projectId.value, task.id)
    await load()
  } catch {
    ElMessage.error('삭제하지 못했습니다.')
  }
}

// 작업 만들기
const dialogOpen = ref(false)
const form = reactive({
  title: '',
  priority: 'MEDIUM' as TaskPriority,
  milestoneId: null as number | null,
  range: null as [string, string] | null,
})

async function create() {
  if (!form.title.trim()) {
    ElMessage.warning('제목을 입력해 주세요.')
    return
  }
  try {
    await taskApi.create(projectId.value, {
      title: form.title,
      priority: form.priority,
      milestoneId: form.milestoneId,
      startDate: form.range?.[0] ?? null,
      dueDate: form.range?.[1] ?? null,
    })
    dialogOpen.value = false
    Object.assign(form, { title: '', priority: 'MEDIUM', milestoneId: null, range: null })
    await load()
  } catch {
    ElMessage.error('작업을 만들지 못했습니다.')
  }
}

onMounted(load)
</script>

<template>
  <div class="tasks">
    <div class="tasks__toolbar">
      <h2>작업</h2>
      <el-select
        v-model="statusFilter"
        placeholder="전체 상태"
        clearable
        style="width: 140px"
        @change="load"
      >
        <el-option v-for="s in statuses" :key="s" :label="STATUS_LABEL[s]" :value="s" />
      </el-select>
      <RouterLink :to="{ name: 'project-gantt', params: { projectId } }">간트 차트</RouterLink>
      <el-button type="primary" @click="dialogOpen = true">작업 추가</el-button>
    </div>

    <el-table v-loading="loading" :data="tasks" row-key="id" empty-text="작업이 없습니다.">
      <el-table-column prop="title" label="제목" min-width="200" />
      <el-table-column label="상태" width="140">
        <template #default="{ row }">
          <el-select
            :model-value="row.status"
            size="small"
            @update:model-value="(v: TaskStatus) => changeStatus(row as Task, v)"
          >
            <el-option v-for="s in statuses" :key="s" :label="STATUS_LABEL[s]" :value="s" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="우선순위" width="90">
        <template #default="{ row }">{{ PRIORITY_LABEL[row.priority as TaskPriority] }}</template>
      </el-table-column>
      <el-table-column label="마일스톤" width="140">
        <template #default="{ row }">{{ milestoneName(row.milestoneId) }}</template>
      </el-table-column>
      <el-table-column prop="startDate" label="시작" width="110" />
      <el-table-column prop="dueDate" label="마감" width="110" />
      <el-table-column label="진행률" width="80">
        <template #default="{ row }">{{ row.progress }}%</template>
      </el-table-column>
      <el-table-column label="담당자" width="180">
        <template #default="{ row }">
          <el-tag
            v-for="a in (row as Task).assignees"
            :key="a.userId"
            size="small"
            class="tasks__assignee"
          >
            {{ a.name ?? `#${a.userId}` }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column width="80">
        <template #default="{ row }">
          <el-button link type="danger" size="small" @click="remove(row as Task)">삭제</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogOpen" title="작업 추가" width="480px">
      <el-form label-width="80px" @submit.prevent="create">
        <el-form-item label="제목">
          <el-input v-model="form.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="기간">
          <el-date-picker v-model="form.range" type="daterange" value-format="YYYY-MM-DD" />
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
        <el-button type="primary" @click="create">추가</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.tasks__toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}
.tasks__assignee {
  margin: 0 4px 2px 0;
}
.tasks__toolbar h2 {
  margin: 0 auto 0 0;
}
</style>
