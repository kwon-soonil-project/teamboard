<script setup lang="ts">
/**
 * 문서 버전 기록: 목록, 내용 보기(Markdown), 두 버전 비교(줄 단위), 복원.
 * 비교는 "이전 버전 → 이후 버전" 으로 보여 주고, 이후 버전에 "현재 문서" 를 고를 수 있습니다.
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  documentApi,
  type DocumentDetail,
  type RevisionDetail,
  type RevisionSummary,
} from '@/api/documents'
import { diffStats, lineDiff } from '@/utils/textDiff'
import { apiMessage } from './docErrors'

const route = useRoute()
const router = useRouter()
const projectId = computed(() => Number(route.params.projectId))
const docId = computed(() => Number(route.params.docId))

const doc = ref<DocumentDetail | null>(null)
const revisions = ref<RevisionSummary[]>([])
const selected = ref<RevisionDetail | null>(null)
const mode = ref<'view' | 'compare'>('view')

/** 비교할 두 쪽. 0 은 "현재 문서" */
const CURRENT = 0
const from = ref<number | null>(null)
const to = ref<number>(CURRENT)
const contents = new Map<number, string>()
const diffLines = ref<ReturnType<typeof lineDiff>>([])
const stats = computed(() => diffStats(diffLines.value))
const onlyChanges = ref(false)
const shownLines = computed(() =>
  onlyChanges.value ? diffLines.value.filter((l) => l.type !== 'same') : diffLines.value,
)

async function load() {
  try {
    ;[doc.value, revisions.value] = await Promise.all([
      documentApi.get(projectId.value, docId.value),
      documentApi.revisions(projectId.value, docId.value),
    ])
    contents.clear()
    contents.set(CURRENT, doc.value.content ?? '')
    // 기본 비교: 가장 최근 버전 → 현재 문서
    from.value = revisions.value[0]?.revisionNo ?? null
    to.value = CURRENT
  } catch (e) {
    ElMessage.error(apiMessage(e, '버전 기록을 불러오지 못했습니다.'))
  }
}
onMounted(load)

async function contentOf(revisionNo: number): Promise<string> {
  if (!contents.has(revisionNo)) {
    const rev = await documentApi.revision(projectId.value, docId.value, revisionNo)
    contents.set(revisionNo, rev.content ?? '')
  }
  return contents.get(revisionNo)!
}

async function compare() {
  if (from.value == null) {
    diffLines.value = []
    return
  }
  try {
    const [before, after] = await Promise.all([contentOf(from.value), contentOf(to.value)])
    diffLines.value = lineDiff(before, after)
  } catch (e) {
    ElMessage.error(apiMessage(e, '버전을 불러오지 못했습니다.'))
  }
}
watch([from, to, mode], () => {
  if (mode.value === 'compare') void compare()
})

function label(no: number) {
  return no === CURRENT ? '현재 문서' : `버전 ${no}`
}

async function select(rev: RevisionSummary) {
  selected.value = await documentApi.revision(projectId.value, docId.value, rev.revisionNo)
  contents.set(rev.revisionNo, selected.value.content ?? '')
}

/** 목록에서 고른 버전을 바로 현재 문서와 비교 */
function compareWithCurrent(rev: RevisionSummary) {
  from.value = rev.revisionNo
  to.value = CURRENT
  mode.value = 'compare'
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
  // 표가 좁아도 잘리지 않게 짧게: 12. 9. 14:05
  return new Date(iso).toLocaleString('ko-KR', {
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  })
}
</script>

<template>
  <div class="doc-history">
    <div class="doc-history__header">
      <h1>{{ doc?.title }} · 버전 기록</h1>
      <div>
        <el-radio-group v-model="mode" size="small">
          <el-radio-button value="view">내용 보기</el-radio-button>
          <el-radio-button value="compare">비교</el-radio-button>
        </el-radio-group>
        <el-button
          class="doc-history__back"
          @click="router.push({ name: 'doc-edit', params: { projectId, docId } })"
        >
          문서로 돌아가기
        </el-button>
      </div>
    </div>
    <div class="doc-history__body">
      <el-table
        :data="revisions"
        highlight-current-row
        empty-text="아직 저장된 버전이 없습니다"
        @row-click="select"
      >
        <el-table-column label="버전" prop="revisionNo" width="60" />
        <el-table-column label="메모" min-width="100" show-overflow-tooltip>
          <template #default="{ row }">{{
            row.changeNote ?? (row.autoSaved ? '자동 저장' : '')
          }}</template>
        </el-table-column>
        <el-table-column label="시각" width="110">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column width="100" fixed="right">
          <template #default="{ row }">
            <el-button link size="small" @click.stop="compareWithCurrent(row as RevisionSummary)"
              >비교</el-button
            >
            <el-button
              v-if="doc?.canEdit"
              link
              size="small"
              type="primary"
              @click.stop="restore(row as RevisionSummary)"
            >
              복원
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-card v-if="mode === 'view' && selected" class="doc-history__preview" shadow="never">
        <template #header>버전 {{ selected.revisionNo }} · {{ selected.title }}</template>
        <pre>{{ selected.content }}</pre>
      </el-card>

      <el-card
        v-if="mode === 'compare'"
        class="doc-history__preview"
        shadow="never"
        data-test="revision-diff"
      >
        <template #header>
          <div class="doc-history__compare">
            <el-select v-model="from" size="small" placeholder="이전" style="width: 130px">
              <el-option
                v-for="r in revisions"
                :key="r.revisionNo"
                :label="label(r.revisionNo)"
                :value="r.revisionNo"
              />
            </el-select>
            <span>→</span>
            <el-select v-model="to" size="small" style="width: 130px">
              <el-option :label="label(CURRENT)" :value="CURRENT" />
              <el-option
                v-for="r in revisions"
                :key="r.revisionNo"
                :label="label(r.revisionNo)"
                :value="r.revisionNo"
              />
            </el-select>
            <span class="doc-history__stats">
              <span class="add">+{{ stats.added }}</span>
              <span class="del">-{{ stats.removed }}</span>
            </span>
            <el-checkbox v-model="onlyChanges" size="small">바뀐 줄만</el-checkbox>
          </div>
        </template>
        <div v-if="from == null" class="doc-history__empty">비교할 버전이 없습니다</div>
        <div v-else-if="!stats.added && !stats.removed" class="doc-history__empty">
          두 쪽 내용이 같습니다
        </div>
        <div v-else class="diff">
          <div
            v-for="(line, i) in shownLines"
            :key="i"
            :class="['diff__line', `diff__line--${line.type}`]"
          >
            <span class="diff__mark">{{
              line.type === 'added' ? '+' : line.type === 'removed' ? '-' : ' '
            }}</span>
            <span>{{ line.text || ' ' }}</span>
          </div>
        </div>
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
.doc-history__back {
  margin-left: 8px;
}
.doc-history__body {
  display: grid;
  grid-template-columns: minmax(380px, 1fr) 1.2fr;
  gap: 16px;
}
/* 좁은 화면에서는 표와 미리 보기를 위아래로 */
@media (max-width: 1280px) {
  .doc-history__body {
    grid-template-columns: 1fr;
  }
}
.doc-history__preview pre {
  white-space: pre-wrap;
  margin: 0;
  font-family: inherit;
}
.doc-history__compare {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}
.doc-history__stats .add {
  color: var(--el-color-success);
}
.doc-history__stats .del {
  color: var(--el-color-danger);
}
.doc-history__empty {
  color: var(--el-text-color-secondary);
}
.diff {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 13px;
  line-height: 1.6;
}
.diff__line {
  display: flex;
  white-space: pre-wrap;
  word-break: break-word;
}
.diff__mark {
  width: 1.5em;
  flex: none;
  color: var(--el-text-color-secondary);
}
.diff__line--added {
  background: var(--el-color-success-light-9);
}
.diff__line--removed {
  background: var(--el-color-danger-light-9);
  text-decoration: line-through;
  text-decoration-color: var(--el-color-danger-light-5);
}
</style>
