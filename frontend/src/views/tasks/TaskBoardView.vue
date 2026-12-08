<script setup lang="ts">
import { computed, ref } from 'vue'
import { Calendar, Plus } from '@element-plus/icons-vue'
import PageHeader from '@/components/common/PageHeader.vue'
import MemberAvatars from '@/components/common/MemberAvatars.vue'
import {
  members,
  milestones,
  priorityLabels,
  statusLabels,
  tasks,
  type TaskStatus,
} from '@/mocks/sample'

// 예시 데이터로 채운 화면입니다. 작업 기능에서 실제 API·드래그 이동으로 바꿉니다.
const view = ref<'board' | 'list'>('board')
const assignee = ref<number | null>(null)
const milestone = ref<number | null>(null)

const filtered = computed(() =>
  tasks.filter(
    (t) =>
      (assignee.value == null || t.assigneeIds.includes(assignee.value)) &&
      (milestone.value == null || t.milestoneId === milestone.value),
  ),
)

const columns: TaskStatus[] = ['TODO', 'IN_PROGRESS', 'REVIEW', 'DONE']
const byStatus = (s: TaskStatus) => filtered.value.filter((t) => t.status === s)
const milestoneName = (id: number) => milestones.find((m) => m.id === id)?.name
</script>

<template>
  <div>
    <PageHeader title="작업">
      <template #actions>
        <el-button type="primary" :icon="Plus">새 작업</el-button>
      </template>
    </PageHeader>

    <div class="toolbar">
      <el-radio-group v-model="view">
        <el-radio-button value="board">보드</el-radio-button>
        <el-radio-button value="list">목록</el-radio-button>
      </el-radio-group>
      <el-select v-model="assignee" placeholder="담당자" clearable class="toolbar__select">
        <el-option v-for="m in members" :key="m.id" :label="m.name" :value="m.id" />
      </el-select>
      <el-select v-model="milestone" placeholder="마일스톤" clearable class="toolbar__select">
        <el-option v-for="m in milestones" :key="m.id" :label="m.name" :value="m.id" />
      </el-select>
    </div>

    <div v-if="view === 'board'" class="board">
      <section v-for="col in columns" :key="col" class="board__col">
        <header class="board__col-head">
          {{ statusLabels[col] }} <span class="muted">{{ byStatus(col).length }}</span>
        </header>
        <el-card v-for="t in byStatus(col)" :key="t.id" shadow="hover" class="task">
          <div class="task__top">
            <el-tag :type="priorityLabels[t.priority].type" size="small" effect="light">
              {{ priorityLabels[t.priority].label }}
            </el-tag>
            <span class="muted">{{ milestoneName(t.milestoneId) }}</span>
          </div>
          <div class="task__title">{{ t.title }}</div>
          <el-progress
            v-if="t.progress > 0 && t.progress < 100"
            :percentage="t.progress"
            :stroke-width="4"
          />
          <div class="task__bottom">
            <span class="muted"
              ><el-icon><Calendar /></el-icon> {{ t.dueDate.slice(5) }}</span
            >
            <MemberAvatars :ids="t.assigneeIds" :size="22" />
          </div>
        </el-card>
      </section>
    </div>

    <el-card v-else shadow="never" body-style="padding: 0">
      <el-table :data="filtered">
        <el-table-column prop="title" label="작업" min-width="220" />
        <el-table-column label="상태" width="100">
          <template #default="{ row }">{{ statusLabels[row.status as TaskStatus] }}</template>
        </el-table-column>
        <el-table-column label="우선순위" width="100">
          <template #default="{ row }">
            <el-tag
              :type="priorityLabels[row.priority as keyof typeof priorityLabels].type"
              size="small"
            >
              {{ priorityLabels[row.priority as keyof typeof priorityLabels].label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="담당자" width="120">
          <template #default="{ row }"><MemberAvatars :ids="row.assigneeIds" /></template>
        </el-table-column>
        <el-table-column prop="dueDate" label="마감일" width="120" />
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  gap: var(--tb-space-3);
  margin-bottom: var(--tb-space-4);
}
.toolbar__select {
  width: 160px;
}
.board {
  display: grid;
  grid-template-columns: repeat(4, minmax(220px, 1fr));
  gap: var(--tb-space-4);
  align-items: start;
}
.board__col {
  background: var(--el-fill-color);
  border-radius: var(--tb-radius);
  padding: var(--tb-space-3);
}
.board__col-head {
  font-weight: 600;
  margin-bottom: var(--tb-space-3);
}
.task {
  margin-bottom: var(--tb-space-2);
  border-radius: var(--tb-radius);
}
.task :deep(.el-card__body) {
  padding: var(--tb-space-3);
}
.task__top,
.task__bottom {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.task__title {
  margin: var(--tb-space-2) 0;
  font-weight: 500;
}
.task__bottom {
  margin-top: var(--tb-space-2);
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
  display: inline-flex;
  align-items: center;
  gap: 2px;
}
</style>
