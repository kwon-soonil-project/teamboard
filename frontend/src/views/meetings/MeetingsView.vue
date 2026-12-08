<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  RESPONSE_LABEL,
  formatMeetingTime,
  listMeetings,
  type AttendeeResponse,
  type EditScope,
  type MeetingDetail,
  type MeetingOccurrence,
} from '@/api/meetings'
import PageHeader from '@/components/common/PageHeader.vue'
import { errorMessage } from '@/api/http'
import MeetingFormDialog from './MeetingFormDialog.vue'
import MeetingDetailDrawer from './MeetingDetailDrawer.vue'

/**
 * 회의 목록 (기본 틀). 월을 고르면 그 달의 회차를 표로 보여 줍니다.
 * 캘린더 화면·디자인은 사용자와 함께 다듬습니다.
 */
const route = useRoute()
const projectId = computed(() => Number(route.params.projectId))

const month = ref(new Date().toISOString().slice(0, 7)) // 'YYYY-MM'
const items = ref<MeetingOccurrence[]>([])
const loading = ref(false)

const formOpen = ref(false)
const editTarget = ref<{ detail: MeetingDetail; scope?: EditScope; occurrence?: string } | null>(
  null,
)
const drawerOpen = ref(false)
const selected = ref<MeetingOccurrence | null>(null)

function range(m: string): [string, string] {
  const [y, mo] = m.split('-').map(Number) as [number, number]
  const next = mo === 12 ? `${y + 1}-01` : `${y}-${String(mo + 1).padStart(2, '0')}`
  return [`${m}-01T00:00:00`, `${next}-01T00:00:00`]
}

async function load() {
  loading.value = true
  try {
    items.value = await listMeetings(projectId.value, ...range(month.value))
  } catch (e) {
    ElMessage.error(errorMessage(e, '회의 목록을 불러오지 못했어요.'))
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editTarget.value = null
  formOpen.value = true
}

function openDetail(row: MeetingOccurrence) {
  selected.value = row
  drawerOpen.value = true
}

function openEdit(payload: { detail: MeetingDetail; scope?: EditScope; occurrence?: string }) {
  editTarget.value = payload
  drawerOpen.value = false
  formOpen.value = true
}

watch([month, projectId], load)
onMounted(load)
</script>

<template>
  <div class="meetings">
    <PageHeader title="회의" description="회의 일정, 참석 응답, 회의록">
      <template #actions>
        <el-date-picker v-model="month" type="month" value-format="YYYY-MM" :clearable="false" />
        <el-button type="primary" data-test="create" @click="openCreate">회의 등록</el-button>
      </template>
    </PageHeader>

    <el-table v-loading="loading" :data="items" data-test="meeting-table" @row-click="openDetail">
      <el-table-column label="시작" width="160">
        <template #default="{ row }">{{ formatMeetingTime(row.startAt) }}</template>
      </el-table-column>
      <el-table-column label="끝" width="160">
        <template #default="{ row }">{{ formatMeetingTime(row.endAt) }}</template>
      </el-table-column>
      <el-table-column label="제목" prop="title" />
      <el-table-column label="장소" prop="location" width="140" />
      <el-table-column label="반복" width="80">
        <template #default="{ row }">{{
          row.recurring ? (row.modified ? '반복*' : '반복') : ''
        }}</template>
      </el-table-column>
      <el-table-column label="내 응답" width="110">
        <template #default="{ row }">{{
          row.myResponse ? RESPONSE_LABEL[row.myResponse as AttendeeResponse] : '-'
        }}</template>
      </el-table-column>
    </el-table>

    <MeetingFormDialog
      v-model="formOpen"
      :project-id="projectId"
      :edit="editTarget"
      @saved="load"
    />
    <MeetingDetailDrawer
      v-model="drawerOpen"
      :project-id="projectId"
      :target="selected"
      @changed="load"
      @edit="openEdit"
    />
  </div>
</template>
