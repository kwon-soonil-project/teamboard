<script setup lang="ts">
import { computed } from 'vue'
import type { Milestone } from '@/api/tasks'
import { conflictRows, displayValue, type TaskDraft } from '@/utils/taskConflict'

/**
 * 작업 저장이 409(다른 사람이 먼저 고침)로 막혔을 때, 내가 고친 값과 최신 값을 나란히 보여 주고 고르게 합니다.
 * - use-latest: 내 수정을 버리고 최신 내용으로
 * - overwrite: 내가 고친 항목을 최신 내용 위에 그대로 저장
 * - edit: 최신 내용에 내 수정을 얹은 채로 다시 편집
 */
const props = defineProps<{
  modelValue: boolean
  base: TaskDraft | null
  mine: TaskDraft | null
  latest: TaskDraft | null
  memberName: (id: number) => string
  milestones: Milestone[]
  saving?: boolean
}>()
const emit = defineEmits<{
  'update:modelValue': [boolean]
  'use-latest': []
  overwrite: []
  edit: []
}>()

const rows = computed(() =>
  props.base && props.mine && props.latest ? conflictRows(props.base, props.mine, props.latest) : [],
)
const conflicts = computed(() => rows.value.filter((r) => r.conflict).length)
const ctx = computed(() => ({ memberName: props.memberName, milestones: props.milestones }))
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="다른 사람이 먼저 수정했어요"
    width="640px"
    append-to-body
    @update:model-value="emit('update:modelValue', $event)"
  >
    <p class="conflict__lead">
      편집하는 사이 이 작업이 바뀌었어요.
      <template v-if="conflicts > 0">
        <strong>{{ conflicts }}개 항목</strong>은 나와 다른 사람이 서로 다르게 고쳤어요.
      </template>
      <template v-else>서로 겹치게 고친 항목은 없어요.</template>
    </p>
    <table class="conflict__table" data-test="conflict-table">
      <thead>
        <tr>
          <th>항목</th>
          <th>내가 고친 내용</th>
          <th>지금 저장된 최신 내용</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in rows" :key="row.field" :class="{ 'conflict__row--conflict': row.conflict }">
          <th scope="row">{{ row.label }}</th>
          <td>
            <span :class="{ conflict__mine: row.changedByMe }">{{ displayValue(row.field, row.mine, ctx) }}</span>
            <el-tag v-if="row.changedByMe" size="small" type="primary" class="conflict__tag">내 수정</el-tag>
          </td>
          <td>
            <span :class="{ conflict__other: row.changedByOther }">
              {{ displayValue(row.field, row.latest, ctx) }}
            </span>
            <el-tag v-if="row.conflict" size="small" type="danger" class="conflict__tag">충돌</el-tag>
            <el-tag v-else-if="row.changedByOther" size="small" type="warning" class="conflict__tag">
              다른 사람 수정
            </el-tag>
          </td>
        </tr>
      </tbody>
    </table>
    <template #footer>
      <el-button data-test="conflict-use-latest" @click="emit('use-latest')">최신 내용 사용</el-button>
      <el-button data-test="conflict-edit" @click="emit('edit')">합쳐서 다시 편집</el-button>
      <el-button type="primary" data-test="conflict-overwrite" :loading="saving" @click="emit('overwrite')">
        내 수정으로 저장
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.conflict__lead {
  margin: 0 0 var(--tb-space-3);
}
.conflict__mine {
  font-weight: 600;
  color: var(--el-color-primary);
}
.conflict__other {
  font-weight: 600;
}
.conflict__table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}
.conflict__table th,
.conflict__table td {
  border: 1px solid var(--el-border-color-lighter);
  padding: 6px 8px;
  text-align: left;
  vertical-align: top;
  white-space: pre-wrap;
  word-break: break-word;
}
.conflict__table thead th {
  background: var(--el-fill-color-light);
}
.conflict__table tbody th {
  width: 80px;
  font-weight: 500;
}
.conflict__row--conflict td {
  background: var(--el-color-danger-light-9);
}
.conflict__tag {
  margin-left: 6px;
}
</style>
