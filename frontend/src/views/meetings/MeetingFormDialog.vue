<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  createMeeting,
  updateMeeting,
  type DayOfWeek,
  type EditScope,
  type Frequency,
  type MeetingDetail,
  type MeetingUpdateRequest,
} from '@/api/meetings'

/**
 * 회의 등록·수정 폼 (기본 틀). 디자인은 나중에 다듬습니다.
 * edit 가 있으면 수정, 없으면 등록입니다.
 */
const props = defineProps<{
  projectId: number
  edit?: { detail: MeetingDetail; scope?: EditScope; occurrence?: string } | null
}>()
const visible = defineModel<boolean>({ required: true })
const emit = defineEmits<{ saved: [] }>()

const DAYS: { value: DayOfWeek; label: string }[] = [
  { value: 'MONDAY', label: '월' },
  { value: 'TUESDAY', label: '화' },
  { value: 'WEDNESDAY', label: '수' },
  { value: 'THURSDAY', label: '목' },
  { value: 'FRIDAY', label: '금' },
  { value: 'SATURDAY', label: '토' },
  { value: 'SUNDAY', label: '일' },
]

const form = reactive({
  title: '',
  agenda: '',
  location: '',
  meetingUrl: '',
  startAt: '',
  endAt: '',
  repeat: false,
  frequency: 'WEEKLY' as Frequency,
  interval: 1,
  daysOfWeek: [] as DayOfWeek[],
  until: '',
  /** 쉼표로 구분한 사용자 id (멤버 선택 UI 는 팀·프로젝트 기능이 합쳐진 뒤 바꿉니다) */
  attendeeIds: '',
})
const saving = ref(false)

const scope = computed(() => props.edit?.scope)
/** 한 회차만 바꿀 때는 반복·참석자를 고칠 수 없습니다. */
const onlyThis = computed(() => scope.value === 'THIS')

watch(visible, (open) => {
  if (!open) return
  const d = props.edit?.detail
  const occ = d?.occurrence
  form.title = occ?.title ?? d?.title ?? ''
  form.agenda = occ?.agenda ?? d?.agenda ?? ''
  form.location = occ?.location ?? d?.location ?? ''
  form.meetingUrl = occ?.meetingUrl ?? d?.meetingUrl ?? ''
  form.startAt = scope.value && scope.value !== 'ALL' && occ ? occ.startAt : (d?.startAt ?? '')
  form.endAt = scope.value && scope.value !== 'ALL' && occ ? occ.endAt : (d?.endAt ?? '')
  form.repeat = !!d?.recurrence
  form.frequency = d?.recurrence?.frequency ?? 'WEEKLY'
  form.interval = d?.recurrence?.interval ?? 1
  form.daysOfWeek = d?.recurrence?.daysOfWeek ?? []
  form.until = d?.recurrence?.until ?? ''
  form.attendeeIds = d?.attendees.map((a) => a.userId).join(', ') ?? ''
})

function parseIds(text: string): number[] {
  return text
    .split(',')
    .map((s) => Number(s.trim()))
    .filter((n) => Number.isInteger(n) && n > 0)
}

function recurrence() {
  return form.repeat
    ? {
        frequency: form.frequency,
        interval: form.interval,
        daysOfWeek: form.frequency === 'WEEKLY' ? form.daysOfWeek : [],
        until: form.until,
      }
    : null
}

async function submit() {
  saving.value = true
  try {
    const edit = props.edit
    if (!edit) {
      await createMeeting(props.projectId, {
        title: form.title,
        agenda: form.agenda || null,
        location: form.location || null,
        meetingUrl: form.meetingUrl || null,
        startAt: form.startAt,
        endAt: form.endAt,
        recurrence: recurrence(),
        attendeeIds: parseIds(form.attendeeIds),
      })
    } else {
      const req: MeetingUpdateRequest = {
        version: edit.detail.version,
        title: form.title,
        agenda: form.agenda,
        location: form.location,
        meetingUrl: form.meetingUrl,
        startAt: form.startAt,
        endAt: form.endAt,
      }
      if (!onlyThis.value) {
        req.attendeeIds = parseIds(form.attendeeIds)
        if (form.repeat) req.recurrence = recurrence()
        else if (edit.detail.recurrence) req.removeRecurrence = true
      }
      await updateMeeting(props.projectId, edit.detail.id, req, edit.scope, edit.occurrence)
    }
    ElMessage.success('저장했어요.')
    visible.value = false
    emit('saved')
  } catch (e) {
    ElMessage.error(errorMessage(e))
  } finally {
    saving.value = false
  }
}

function errorMessage(e: unknown): string {
  const data = (e as { response?: { data?: { message?: string } } }).response?.data
  return data?.message ?? '저장하지 못했어요.'
}
</script>

<template>
  <el-dialog v-model="visible" :title="edit ? '회의 수정' : '회의 등록'" width="560px">
    <el-form label-width="90px" data-test="meeting-form" @submit.prevent="submit">
      <el-form-item label="제목" required>
        <el-input v-model="form.title" maxlength="200" data-test="title" />
      </el-form-item>
      <el-form-item label="시작" required>
        <el-date-picker
          v-model="form.startAt"
          type="datetime"
          value-format="YYYY-MM-DDTHH:mm:ss"
          format="YYYY-MM-DD HH:mm"
        />
      </el-form-item>
      <el-form-item label="끝" required>
        <el-date-picker
          v-model="form.endAt"
          type="datetime"
          value-format="YYYY-MM-DDTHH:mm:ss"
          format="YYYY-MM-DD HH:mm"
        />
      </el-form-item>
      <el-form-item label="장소">
        <el-input v-model="form.location" />
      </el-form-item>
      <el-form-item label="온라인 링크">
        <el-input v-model="form.meetingUrl" />
      </el-form-item>
      <el-form-item label="안건">
        <el-input v-model="form.agenda" type="textarea" :rows="3" />
      </el-form-item>
      <template v-if="!onlyThis">
        <el-form-item label="참석자 id">
          <el-input v-model="form.attendeeIds" placeholder="예) 1, 2, 3" />
        </el-form-item>
        <el-form-item label="반복">
          <el-switch v-model="form.repeat" />
        </el-form-item>
        <template v-if="form.repeat">
          <el-form-item label="주기">
            <el-select v-model="form.frequency" style="width: 120px">
              <el-option label="매일" value="DAILY" />
              <el-option label="매주" value="WEEKLY" />
              <el-option label="매월" value="MONTHLY" />
            </el-select>
            <el-input-number v-model="form.interval" :min="1" :max="99" style="margin-left: 8px" />
            <span style="margin-left: 4px">마다</span>
          </el-form-item>
          <el-form-item v-if="form.frequency === 'WEEKLY'" label="요일">
            <el-checkbox-group v-model="form.daysOfWeek">
              <el-checkbox v-for="d in DAYS" :key="d.value" :value="d.value" :label="d.label" />
            </el-checkbox-group>
          </el-form-item>
          <el-form-item label="끝날" required>
            <el-date-picker v-model="form.until" type="date" value-format="YYYY-MM-DD" />
          </el-form-item>
        </template>
      </template>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">취소</el-button>
      <el-button type="primary" :loading="saving" data-test="submit" @click="submit"
        >저장</el-button
      >
    </template>
  </el-dialog>
</template>
