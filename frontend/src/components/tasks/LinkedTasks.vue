<script setup lang="ts">
/** 문서 화면 아래의 "연결된 작업" 목록. 작업 상세에서 문서를 연결하면 여기에 보입니다. */
import { ref, watch } from 'vue'
import { STATUS_LABEL, taskApi, type Task } from '@/api/tasks'
import { useProjectEvents } from '@/realtime/useProjectEvents'
import { assigneeShort } from '@/utils/taskFormat'

const props = defineProps<{ projectId: number; documentId: number }>()
const tasks = ref<Task[]>([])

function load() {
  taskApi
    .list(props.projectId, { documentId: props.documentId })
    .then((t) => (tasks.value = t))
    .catch(() => (tasks.value = []))
}
watch(() => [props.projectId, props.documentId], load, { immediate: true })

useProjectEvents(
  () => props.projectId,
  ['TASK_CREATED', 'TASK_UPDATED', 'TASK_MOVED', 'TASK_DELETED'],
  () => load(),
)
</script>

<template>
  <section class="linked-tasks" data-test="linked-tasks">
    <h3>연결된 작업</h3>
    <ul>
      <li v-for="t in tasks" :key="t.id">
        <RouterLink :to="{ name: 'task-board', params: { projectId }, query: { taskId: t.id } }">
          {{ t.title }}
        </RouterLink>
        <el-tag size="small" class="linked-tasks__status">{{ STATUS_LABEL[t.status] }}</el-tag>
        <span class="linked-tasks__muted">{{ assigneeShort(t.assignees) }}</span>
      </li>
      <li v-if="!tasks.length" class="linked-tasks__muted">
        연결된 작업이 없습니다. 작업 상세의 "연결 문서"에서 이 문서를 고르면 여기에 보여요.
      </li>
    </ul>
  </section>
</template>

<style scoped>
.linked-tasks {
  margin-top: var(--tb-space-5, 24px);
}
.linked-tasks ul {
  padding-left: 18px;
}
.linked-tasks li {
  margin-bottom: 4px;
}
.linked-tasks__status {
  margin: 0 6px;
}
.linked-tasks__muted {
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
}
</style>
