<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { errorMessage } from '@/api/http'
import { projectsApi, type ProjectMember } from '@/api/projects'
import { documentApi, type DocumentSummary } from '@/api/documents'
import {
  RESPONSE_LABEL,
  recurrenceLabel,
  formatMeetingTime,
  deleteMeeting,
  getMeeting,
  createMinutes,
  linkMinutes,
  respondMeeting,
  type AttendeeResponse,
  type EditScope,
  type MeetingDetail,
  type MeetingOccurrence,
} from '@/api/meetings'

/** 회의 상세 (기본 틀): 참석 응답, 수정·취소, 회의록 연결 */
const props = defineProps<{ projectId: number; target: MeetingOccurrence | null }>()
const visible = defineModel<boolean>({ required: true })
const emit = defineEmits<{
  changed: []
  edit: [payload: { detail: MeetingDetail; scope?: EditScope; occurrence?: string }]
}>()

const detail = ref<MeetingDetail | null>(null)
const scope = ref<EditScope>('THIS')
const minutesId = ref<number | undefined>()
const members = ref<ProjectMember[]>([])
const docs = ref<DocumentSummary[]>([])
const memberName = computed(() => {
  const map = new Map(members.value.map((m) => [m.userId, m.name ?? m.email]))
  return (userId: number) => map.get(userId) ?? `사용자 ${userId}`
})

async function load() {
  if (!props.target) return
  detail.value = await getMeeting(
    props.projectId,
    props.target.meetingId,
    props.target.originalStartAt,
  )
  minutesId.value = currentMinutes.value ?? undefined
}

const router = useRouter()
/** 반복 회의는 회차별 회의록, 단일 회의는 회의 전체의 회의록 */
const minutesOccurrence = computed(() =>
  detail.value?.recurrence ? props.target?.originalStartAt : undefined,
)
const currentMinutes = computed(
  () => detail.value?.occurrence?.minutesDocumentId ?? detail.value?.minutesDocumentId ?? null,
)
const minutesTitle = computed(
  () =>
    docs.value.find((d) => d.id === currentMinutes.value)?.title ?? `문서 ${currentMinutes.value}`,
)

async function writeMinutes() {
  if (!detail.value) return
  try {
    detail.value = await createMinutes(props.projectId, detail.value.id, minutesOccurrence.value)
    emit('changed')
    const docId = currentMinutes.value
    if (docId) await router.push(`/projects/${props.projectId}/docs/${docId}`)
  } catch (e) {
    ElMessage.error(errorMessage(e, '회의록을 만들지 못했어요.'))
  }
}

watch(visible, (open) => {
  if (open) {
    scope.value = 'THIS'
    load()
    projectsApi
      .members(props.projectId)
      .then((r) => (members.value = r))
      .catch(() => undefined)
    documentApi
      .list(props.projectId)
      .then((r) => (docs.value = r))
      .catch(() => undefined)
  }
})

function scopeArgs(): [EditScope | undefined, string | undefined] {
  if (!detail.value?.recurrence || !props.target) return [undefined, undefined]
  return [scope.value, scope.value === 'ALL' ? undefined : props.target.originalStartAt]
}

async function respond(response: Exclude<AttendeeResponse, 'PENDING'>) {
  if (!props.target) return
  try {
    await respondMeeting(props.projectId, props.target.meetingId, response)
    await load()
    emit('changed')
  } catch (e) {
    ElMessage.error(errorMessage(e, '처리하지 못했어요.'))
  }
}

function edit() {
  if (!detail.value) return
  const [s, occurrence] = scopeArgs()
  emit('edit', { detail: detail.value, scope: s, occurrence })
}

async function remove() {
  if (!detail.value) return
  const [s, occurrence] = scopeArgs()
  try {
    await deleteMeeting(props.projectId, detail.value.id, s, occurrence)
    ElMessage.success('취소했어요.')
    visible.value = false
    emit('changed')
  } catch (e) {
    ElMessage.error(errorMessage(e, '처리하지 못했어요.'))
  }
}

async function saveMinutes() {
  if (!detail.value) return
  try {
    detail.value = await linkMinutes(
      props.projectId,
      detail.value.id,
      minutesId.value ?? null,
      minutesOccurrence.value,
    )
    ElMessage.success('회의록을 연결했어요.')
    emit('changed')
  } catch (e) {
    ElMessage.error(errorMessage(e, '처리하지 못했어요.'))
  }
}
</script>

<template>
  <el-drawer v-model="visible" title="회의 상세" size="420px">
    <template v-if="detail && target">
      <h3 data-test="detail-title">{{ detail.occurrence?.title ?? detail.title }}</h3>
      <el-descriptions :column="1" border>
        <el-descriptions-item label="시간">
          {{ formatMeetingTime(detail.occurrence?.startAt ?? detail.startAt) }} ~
          {{ formatMeetingTime(detail.occurrence?.endAt ?? detail.endAt) }}
        </el-descriptions-item>
        <el-descriptions-item label="장소">{{
          detail.occurrence?.location ?? detail.location
        }}</el-descriptions-item>
        <el-descriptions-item label="링크">{{
          detail.occurrence?.meetingUrl ?? detail.meetingUrl
        }}</el-descriptions-item>
        <el-descriptions-item label="반복">{{
          recurrenceLabel(detail.recurrence)
        }}</el-descriptions-item>
        <el-descriptions-item label="안건">{{
          detail.occurrence?.agenda ?? detail.agenda
        }}</el-descriptions-item>
      </el-descriptions>

      <h4>참석자</h4>
      <ul>
        <li v-for="a in detail.attendees" :key="a.userId">
          {{ memberName(a.userId) }}: {{ RESPONSE_LABEL[a.response] }}
        </li>
      </ul>
      <el-button-group>
        <el-button data-test="respond-accept" @click="respond('ACCEPTED')">참석</el-button>
        <el-button @click="respond('DECLINED')">불참</el-button>
        <el-button @click="respond('TENTATIVE')">미정</el-button>
      </el-button-group>

      <h4>회의록{{ minutesOccurrence ? ' (이 회차)' : '' }}</h4>
      <p v-if="currentMinutes">
        <RouterLink :to="`/projects/${projectId}/docs/${currentMinutes}`" data-test="minutes-link">
          {{ minutesTitle }}
        </RouterLink>
      </p>
      <el-button
        v-else
        type="primary"
        plain
        style="margin-bottom: 8px"
        data-test="write-minutes"
        @click="writeMinutes"
      >
        회의록 작성
      </el-button>
      <div>다른 문서 연결</div>
      <el-select
        v-model="minutesId"
        clearable
        filterable
        placeholder="문서를 고르세요"
        style="width: 260px"
        data-test="minutes-doc"
      >
        <el-option v-for="d in docs" :key="d.id" :label="d.title" :value="d.id" />
      </el-select>
      <el-button style="margin-left: 8px" @click="saveMinutes">연결</el-button>

      <h4>수정·취소</h4>
      <el-radio-group v-if="detail.recurrence" v-model="scope" style="margin-bottom: 8px">
        <el-radio value="THIS">이 회차만</el-radio>
        <el-radio value="FOLLOWING">이후 회차 모두</el-radio>
        <el-radio value="ALL">전체</el-radio>
      </el-radio-group>
      <div>
        <el-button type="primary" @click="edit">수정</el-button>
        <el-button type="danger" @click="remove">취소(삭제)</el-button>
      </div>
    </template>
  </el-drawer>
</template>
