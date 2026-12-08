<script setup lang="ts">
/** 프로젝트 라벨 관리: 이름·색 바꾸기, 지우기, 새로 만들기. */
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { LABEL_COLORS, labelApi, type Label } from '@/api/tasks'

const props = defineProps<{ projectId: number; labels: Label[]; canEdit: boolean }>()
const emit = defineEmits<{ changed: [] }>()
const open = defineModel<boolean>({ required: true })

const newName = ref('')

async function create() {
  const name = newName.value.trim()
  if (!name) return
  try {
    await labelApi.create(props.projectId, {
      name,
      color: LABEL_COLORS[props.labels.length % LABEL_COLORS.length]!,
    })
    newName.value = ''
    emit('changed')
  } catch {
    ElMessage.error('라벨을 만들지 못했습니다. 같은 이름이 있는지 확인해 주세요.')
  }
}

async function update(label: Label, input: { name?: string; color?: string }) {
  if (input.name !== undefined && !input.name.trim()) return
  try {
    await labelApi.update(props.projectId, label.id, input)
    emit('changed')
  } catch {
    ElMessage.error('라벨을 바꾸지 못했습니다.')
  }
}

async function remove(label: Label) {
  try {
    await ElMessageBox.confirm(
      `'${label.name}' 라벨을 지울까요? 작업에서도 떨어집니다.`,
      '라벨 삭제',
      {
        type: 'warning',
      },
    )
  } catch {
    return
  }
  try {
    await labelApi.remove(props.projectId, label.id)
    emit('changed')
  } catch {
    ElMessage.error('라벨을 지우지 못했습니다.')
  }
}
</script>

<template>
  <el-dialog v-model="open" title="라벨" width="420px">
    <ul class="labels">
      <li v-for="l in labels" :key="l.id" class="labels__row">
        <el-color-picker
          :model-value="l.color"
          size="small"
          :disabled="!canEdit"
          @change="(c: string | null) => c && update(l, { color: c })"
        />
        <el-input
          :model-value="l.name"
          size="small"
          maxlength="30"
          :disabled="!canEdit"
          @change="(v: string) => update(l, { name: v })"
        />
        <el-button v-if="canEdit" link type="danger" size="small" @click="remove(l)"
          >삭제</el-button
        >
      </li>
      <li v-if="!labels.length" class="labels__empty">아직 라벨이 없습니다.</li>
    </ul>
    <div v-if="canEdit" class="labels__new">
      <el-input
        v-model="newName"
        size="small"
        maxlength="30"
        placeholder="새 라벨 이름"
        @keyup.enter="create"
      />
      <el-button size="small" type="primary" @click="create">추가</el-button>
    </div>
  </el-dialog>
</template>

<style scoped>
.labels {
  list-style: none;
  padding: 0;
  margin: 0 0 var(--tb-space-3);
}
.labels__row,
.labels__new {
  display: flex;
  align-items: center;
  gap: var(--tb-space-2);
  margin-bottom: var(--tb-space-2);
}
.labels__empty {
  color: var(--el-text-color-secondary);
}
</style>
