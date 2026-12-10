<script setup lang="ts">
/**
 * 작업 상세 서랍: 기본 정보, 라벨, 연결 문서, 선행 작업, 하위 작업 체크리스트, 댓글.
 * 저장한 결과는 changed 로 올려 보내고, 409(다른 사람이 먼저 고침)면 reload 를 올려 보냅니다.
 * 기본 정보 편집 중 409가 나면 내 수정과 최신 내용을 나란히 비교하는 창(TaskConflictDialog)을 띄웁니다.
 */
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  isConflict,
  LABEL_COLORS,
  labelApi,
  PRIORITY_LABEL,
  STATUS_LABEL,
  taskApi,
  type Label,
  type Milestone,
  type Task,
  type TaskUpdateInput,
} from '@/api/tasks'
import { documentApi, type DocumentSummary } from '@/api/documents'
import CommentThread from '@/components/comments/CommentThread.vue'
import TaskConflictDialog from '@/components/tasks/TaskConflictDialog.vue'
import type { ProjectMember } from '@/api/projects'
import { changedFields, draftOf, mergeDraft, patchOf, type TaskDraft } from '@/utils/taskConflict'
import { assigneeFull } from '@/utils/taskFormat'
import { blockedPredecessorIds } from '@/utils/ganttLinks'

const props = defineProps<{
  projectId: number
  task: Task | null
  tasks: Task[]
  milestones: Milestone[]
  labels: Label[]
  members?: ProjectMember[]
  canEdit: boolean
  demo: boolean
}>()
const emit = defineEmits<{
  close: []
  changed: [task: Task]
  reload: []
  labelCreated: [label: Label]
}>()

const milestoneName = (id: number | null) => props.milestones.find((m) => m.id === id)?.name ?? ''
const editable = computed(() => props.canEdit && !props.demo)

async function save(input: Omit<TaskUpdateInput, 'version'>) {
  const t = props.task
  if (!t) return
  try {
    emit('changed', await taskApi.update(props.projectId, t.id, { version: t.version, ...input }))
  } catch (e) {
    // 400(예: 선후 관계 순환)은 서버가 보낸 이유를 보여 줍니다.
    const serverMessage = (e as { response?: { status?: number; data?: { message?: string } } })
      ?.response
    ElMessage.error(
      isConflict(e)
        ? '다른 사람이 먼저 수정했습니다. 최신 내용으로 다시 불러옵니다.'
        : serverMessage?.status === 400 && serverMessage.data?.message
          ? serverMessage.data.message
          : '저장하지 못했습니다.',
    )
    emit('reload')
  }
}

// ── 기본 정보 편집. 저장 중 409면 비교 창을 띄웁니다.
const statuses = Object.keys(STATUS_LABEL) as Task['status'][]
const priorities = Object.keys(PRIORITY_LABEL) as Task['priority'][]
const editing = ref(false)
const editSaving = ref(false)
/** 편집을 시작한 시점의 값과 version. 무엇을 내가 바꿨는지 가르는 기준입니다. */
const editBase = ref<{ draft: TaskDraft; version: number } | null>(null)
const draft = ref<TaskDraft | null>(null)
const conflictLatest = ref<Task | null>(null)
const draftRange = computed<[string, string] | null>({
  get: () =>
    draft.value?.startDate && draft.value?.dueDate
      ? ([draft.value.startDate, draft.value.dueDate] as [string, string])
      : null,
  set: (v: [string, string] | null) => {
    if (!draft.value) return
    draft.value.startDate = v?.[0] ?? null
    draft.value.dueDate = v?.[1] ?? null
  },
})
const memberLabel = (m: ProjectMember) => m.name ?? m.email ?? `#${m.userId}`
const memberName = (id: number) => {
  const m = props.members?.find((x) => x.userId === id)
  return m ? memberLabel(m) : `#${id}`
}

function startEdit() {
  if (!props.task) return
  editBase.value = { draft: draftOf(props.task), version: props.task.version }
  draft.value = draftOf(props.task)
  editing.value = true
}
function cancelEdit() {
  editing.value = false
  draft.value = null
  editBase.value = null
  conflictLatest.value = null
}
watch(() => props.task?.id, cancelEdit)

async function saveEdit(version = editBase.value?.version) {
  const t = props.task
  if (!t || !draft.value || !editBase.value || version == null) return
  if (!draft.value.title.trim()) {
    ElMessage.warning('제목을 입력해 주세요.')
    return
  }
  if (changedFields(editBase.value.draft, draft.value).length === 0) {
    cancelEdit()
    return
  }
  editSaving.value = true
  try {
    emit(
      'changed',
      await taskApi.update(
        props.projectId,
        t.id,
        patchOf(editBase.value.draft, draft.value, version),
      ),
    )
    cancelEdit()
    ElMessage.success('저장했습니다.')
  } catch (e) {
    if (!isConflict(e)) {
      ElMessage.error('저장하지 못했습니다.')
      return
    }
    try {
      const latest = await taskApi.get(props.projectId, t.id)
      emit('changed', latest)
      conflictLatest.value = latest
    } catch {
      ElMessage.error('작업이 삭제되었거나 불러오지 못했습니다.')
      cancelEdit()
      emit('reload')
    }
  } finally {
    editSaving.value = false
  }
}
function conflictOverwrite() {
  // 내가 바꾼 항목만 최신 version 으로 다시 보냅니다.
  const latest = conflictLatest.value
  if (!latest) return
  conflictLatest.value = null
  void saveEdit(latest.version)
}
function conflictEdit() {
  const latest = conflictLatest.value
  if (!latest || !editBase.value || !draft.value) return
  const latestDraft = draftOf(latest)
  draft.value = mergeDraft(editBase.value.draft, draft.value, latestDraft)
  editBase.value = { draft: latestDraft, version: latest.version }
  conflictLatest.value = null
}

// ── 라벨: 목록에 없는 이름을 입력하면 새 라벨을 만들어 붙입니다.
async function onLabelsChange(values: (number | string)[]) {
  const ids: number[] = []
  for (const v of values) {
    if (typeof v === 'number') {
      ids.push(v)
      continue
    }
    const name = v.trim()
    if (!name) continue
    try {
      const color = LABEL_COLORS[props.labels.length % LABEL_COLORS.length]!
      const created = await labelApi.create(props.projectId, { name, color })
      emit('labelCreated', created)
      ids.push(created.id)
    } catch {
      ElMessage.error(`'${name}' 라벨을 만들지 못했습니다.`)
    }
  }
  await save({ labelIds: ids })
}

// ── 연결 문서: 서랍을 열 때 프로젝트 문서 목록을 불러옵니다.
const docs = ref<DocumentSummary[]>([])
watch(
  () => props.task?.id,
  async (id) => {
    if (id == null || props.demo || docs.value.length) return
    try {
      docs.value = await documentApi.list(props.projectId)
    } catch {
      docs.value = []
    }
  },
  { immediate: true },
)
const docOptions = computed(() => {
  const linked = props.task?.documents ?? []
  const all = docs.value.map((d) => ({ id: d.id, title: d.title }))
  // 목록에 아직 없는(방금 연결된) 문서도 선택지에 보이게 합니다.
  return [...all, ...linked.filter((l) => !all.some((a) => a.id === l.id))]
})

// ── 하위 작업 체크리스트 (한 단계까지)
// 선행 작업: 자기 자신과 뒤에 오는 작업(고르면 순환)은 목록에서 뺍니다.
const predecessorOptions = computed(() => {
  const t = props.task
  if (!t) return []
  const blocked = blockedPredecessorIds(t.id, props.tasks)
  return props.tasks.filter((x) => !blocked.has(x.id))
})
const predecessors = computed(() =>
  (props.task?.predecessorIds ?? []).map(
    (id) => props.tasks.find((x) => x.id === id) ?? { id, title: `#${id}`, status: null },
  ),
)

const subtasks = computed(() =>
  props.task
    ? props.tasks
        .filter((t) => t.parentId === props.task!.id)
        .sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id)
    : [],
)
const doneCount = computed(() => subtasks.value.filter((t) => t.status === 'DONE').length)
const newSubtask = ref('')

async function toggle(sub: Task, done: boolean) {
  try {
    emit(
      'changed',
      await taskApi.move(props.projectId, sub.id, {
        version: sub.version,
        status: done ? 'DONE' : 'TODO',
      }),
    )
  } catch (e) {
    ElMessage.error(isConflict(e) ? '다른 사람이 먼저 수정했습니다.' : '저장하지 못했습니다.')
    emit('reload')
  }
}

async function addSubtask() {
  const title = newSubtask.value.trim()
  if (!title || !props.task) return
  try {
    emit('changed', await taskApi.create(props.projectId, { title, parentId: props.task.id }))
    newSubtask.value = ''
  } catch {
    ElMessage.error('하위 작업을 만들지 못했습니다.')
  }
}
</script>

<template>
  <el-drawer
    :model-value="task != null"
    :title="task?.title ?? ''"
    size="480px"
    @close="emit('close')"
  >
    <template v-if="task">
      <el-form
        v-if="editing && draft"
        label-width="80px"
        data-test="task-edit-form"
        @submit.prevent="saveEdit()"
      >
        <el-form-item label="제목">
          <el-input v-model="draft.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="상태">
          <el-select v-model="draft.status">
            <el-option v-for="st in statuses" :key="st" :label="STATUS_LABEL[st]" :value="st" />
          </el-select>
        </el-form-item>
        <el-form-item label="우선순위">
          <el-select v-model="draft.priority">
            <el-option v-for="pr in priorities" :key="pr" :label="PRIORITY_LABEL[pr]" :value="pr" />
          </el-select>
        </el-form-item>
        <el-form-item label="담당자">
          <el-select v-model="draft.assigneeIds" multiple placeholder="미배정">
            <el-option
              v-for="m in members ?? []"
              :key="m.userId"
              :label="memberLabel(m)"
              :value="m.userId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="기간">
          <el-date-picker v-model="draftRange" type="daterange" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="마일스톤">
          <el-select v-model="draft.milestoneId" clearable placeholder="없음">
            <el-option v-for="ms in milestones" :key="ms.id" :label="ms.name" :value="ms.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="설명">
          <el-input v-model="draft.description" type="textarea" :rows="5" />
        </el-form-item>
        <el-form-item>
          <el-button @click="cancelEdit">취소</el-button>
          <el-button type="primary" native-type="submit" :loading="editSaving">저장</el-button>
        </el-form-item>
      </el-form>
      <template v-else>
        <div v-if="editable" class="detail__actions">
          <el-button size="small" data-test="task-edit" @click="startEdit">편집</el-button>
        </div>
        <el-descriptions :column="1" size="small" border>
          <el-descriptions-item label="상태">{{ STATUS_LABEL[task.status] }}</el-descriptions-item>
          <el-descriptions-item label="우선순위">{{
            PRIORITY_LABEL[task.priority]
          }}</el-descriptions-item>
          <el-descriptions-item label="담당자">{{
            assigneeFull(task.assignees)
          }}</el-descriptions-item>
          <el-descriptions-item label="기간">
            <template v-if="task.startDate || task.dueDate">
              {{ task.startDate ?? '' }} ~ {{ task.dueDate ?? '' }}
            </template>
            <template v-else>없음</template>
          </el-descriptions-item>
          <el-descriptions-item v-if="task.milestoneId" label="마일스톤">
            {{ milestoneName(task.milestoneId) }}
          </el-descriptions-item>
        </el-descriptions>
        <p v-if="task.description" class="detail__description">{{ task.description }}</p>
      </template>

      <section class="detail__section">
        <h4>라벨</h4>
        <el-select
          v-if="editable"
          :model-value="task.labels.map((l) => l.id)"
          multiple
          filterable
          allow-create
          default-first-option
          placeholder="라벨 고르기 (새 이름을 입력하면 만들어요)"
          data-test="task-labels"
          @update:model-value="onLabelsChange"
        >
          <el-option v-for="l in labels" :key="l.id" :label="l.name" :value="l.id">
            <span class="detail__swatch" :style="{ background: l.color }" />{{ l.name }}
          </el-option>
        </el-select>
        <div v-else class="detail__tags">
          <el-tag
            v-for="l in task.labels"
            :key="l.id"
            size="small"
            :color="l.color"
            effect="dark"
            class="detail__label"
            >{{ l.name }}</el-tag
          >
          <span v-if="!task.labels.length" class="detail__muted">없음</span>
        </div>
      </section>

      <section class="detail__section">
        <h4>연결 문서</h4>
        <el-select
          v-if="editable"
          :model-value="task.documents.map((d) => d.id)"
          multiple
          filterable
          placeholder="기획서·설계서 등 연결하기"
          data-test="task-documents"
          @update:model-value="(ids: number[]) => save({ documentIds: ids })"
        >
          <el-option v-for="d in docOptions" :key="d.id" :label="d.title" :value="d.id" />
        </el-select>
        <ul class="detail__docs">
          <li v-for="d in task.documents" :key="d.id">
            <RouterLink :to="{ name: 'doc-edit', params: { projectId, docId: d.id } }">
              {{ d.title }}
            </RouterLink>
          </li>
        </ul>
        <span v-if="!editable && !task.documents.length" class="detail__muted">없음</span>
      </section>

      <section class="detail__section">
        <h4>선행 작업</h4>
        <el-select
          v-if="editable"
          :model-value="task.predecessorIds ?? []"
          multiple
          filterable
          placeholder="이 작업 전에 끝나야 하는 작업"
          data-test="task-predecessors"
          @update:model-value="(ids: number[]) => save({ predecessorIds: ids })"
        >
          <el-option v-for="o in predecessorOptions" :key="o.id" :label="o.title" :value="o.id" />
        </el-select>
        <ul v-else-if="predecessors.length" class="detail__docs">
          <li v-for="p in predecessors" :key="p.id">
            {{ p.title }}
            <span v-if="p.status" class="detail__muted">({{ STATUS_LABEL[p.status] }})</span>
          </li>
        </ul>
        <span v-else class="detail__muted">없음</span>
      </section>

      <section v-if="task.parentId == null" class="detail__section">
        <h4>
          하위 작업
          <span v-if="subtasks.length" class="detail__muted"
            >{{ doneCount }}/{{ subtasks.length }}</span
          >
        </h4>
        <el-progress
          v-if="subtasks.length"
          :percentage="Math.round((doneCount / subtasks.length) * 100)"
          :stroke-width="6"
          :show-text="false"
        />
        <ul class="detail__checklist" data-test="subtasks">
          <li v-for="s in subtasks" :key="s.id">
            <el-checkbox
              :model-value="s.status === 'DONE'"
              :disabled="!editable"
              @update:model-value="(v: boolean | string | number) => toggle(s, Boolean(v))"
            >
              <span :class="{ detail__done: s.status === 'DONE' }">{{ s.title }}</span>
            </el-checkbox>
          </li>
        </ul>
        <el-input
          v-if="editable"
          v-model="newSubtask"
          size="small"
          placeholder="하위 작업 추가 후 Enter"
          maxlength="200"
          data-test="subtask-input"
          @keyup.enter="addSubtask"
        />
      </section>

      <CommentThread
        v-if="!demo"
        class="detail__thread"
        :project-id="projectId"
        target-type="TASK"
        :target-id="task.id"
      />
    </template>
    <TaskConflictDialog
      :model-value="conflictLatest != null"
      :base="editBase?.draft ?? null"
      :mine="draft"
      :latest="conflictLatest ? draftOf(conflictLatest) : null"
      :member-name="memberName"
      :milestones="milestones"
      :saving="editSaving"
      @update:model-value="(v: boolean) => !v && (conflictLatest = null)"
      @use-latest="cancelEdit"
      @overwrite="conflictOverwrite"
      @edit="conflictEdit"
    />
  </el-drawer>
</template>

<style scoped>
.detail__actions {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 12px;
}
.detail__description {
  white-space: pre-wrap;
  color: var(--el-text-color-regular);
}
.detail__section {
  margin-top: var(--tb-space-4);
}
.detail__section h4 {
  margin: 0 0 var(--tb-space-2);
  font-size: var(--tb-font-body, 14px);
}
.detail__section :deep(.el-select) {
  width: 100%;
}
.detail__muted {
  color: var(--el-text-color-secondary);
  font-weight: 400;
  font-size: var(--tb-font-caption);
}
.detail__swatch {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 2px;
  margin-right: 6px;
}
.detail__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}
.detail__label {
  border: none;
}
.detail__docs {
  margin: var(--tb-space-2) 0 0;
  padding-left: 18px;
}
.detail__checklist {
  list-style: none;
  padding: 0;
  margin: var(--tb-space-2) 0;
}
.detail__done {
  text-decoration: line-through;
  color: var(--el-text-color-secondary);
}
.detail__thread {
  margin-top: var(--tb-space-5, 24px);
}
</style>
