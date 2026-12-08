<script setup lang="ts">
/** 문서 버전 기록: 목록, 내용 보기(Markdown), 복원. 두 버전 비교(diff)는 UI 다듬기 때 추가합니다. */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { documentApi, type DocumentDetail, type RevisionDetail, type RevisionSummary } from '@/api/documents'
import { apiMessage } from './docErrors'

const route = useRoute()
const router = useRouter()
const projectId = computed(() => Number(route.params.projectId))
const docId = computed(() => Number(route.params.docId))

const doc = ref<DocumentDetail | null>(null)
const revisions = ref<RevisionSummary[]>([])
const selected = ref<RevisionDetail | null>(null)

async function load() {
  try {
    ;[doc.value, revisions.value] = await Promise.all([
      documentApi.get(projectId.value, docId.value),
      documentApi.revisions(projectId.value, docId.value),
    ])
  } catch (e) {
    ElMessage.error(apiMessage(e, '버전 기록을 불러오지 못했습니다.'))
  }
}
onMounted(load)

async function select(rev: RevisionSummary) {
  selected.value = await documentApi.revision(projectId.value, docId.value, rev.revisionNo)
}

async function restore(rev: RevisionSummary) {
  const ok = await ElMessageBox.confirm(
    `버전 ${rev.revisionNo} 내용으로 되돌릴까요? 지금 편집 중인 사람 화면에도 바로 반영됩니다.`,
    '버전 복원',
    { type: 'warning' },
  )
    .then(() => true)
    .catch(() => false)
  if (!ok) return
  try {
    await documentApi.restoreRevision(projectId.value, docId.value, rev.revisionNo)
    ElMessage.success('복원했습니다.')
    router.push({ name: 'doc-edit', params: { projectId: projectId.value, docId: docId.value } })
  } catch (e) {
    ElMessage.error(apiMessage(e, '복원하지 못했습니다.'))
  }
}

function formatTime(iso: string) {
  return new Date(iso).toLocaleString('ko-KR')
}
</script>

<template>
  <div class="doc-history">
    <div class="doc-history__header">
      <h1>{{ doc?.title }} · 버전 기록</h1>
      <el-button @click="router.push({ name: 'doc-edit', params: { projectId, docId } })">문서로 돌아가기</el-button>
    </div>
    <div class="doc-history__body">
      <el-table :data="revisions" highlight-current-row empty-text="아직 저장된 버전이 없습니다" @row-click="select">
        <el-table-column label="버전" prop="revisionNo" width="70" />
        <el-table-column label="메모" min-width="160">
          <template #default="{ row }">{{ row.changeNote ?? (row.autoSaved ? '자동 저장' : '') }}</template>
        </el-table-column>
        <el-table-column label="시각" width="190">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column v-if="doc?.canEdit" width="80">
          <template #default="{ row }">
            <el-button link size="small" type="primary" @click.stop="restore(row as RevisionSummary)">복원</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-card v-if="selected" class="doc-history__preview" shadow="never">
        <template #header>버전 {{ selected.revisionNo }} · {{ selected.title }}</template>
        <pre>{{ selected.content }}</pre>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.doc-history__header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.doc-history__body {
  display: grid;
  grid-template-columns: minmax(380px, 1fr) 1.2fr;
  gap: 16px;
}
.doc-history__preview pre {
  white-space: pre-wrap;
  margin: 0;
  font-family: inherit;
}
</style>
