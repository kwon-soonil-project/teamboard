<script setup lang="ts">
/**
 * 문서 보기·편집: 제목·카테고리, 공동 편집기, 접속자, 버전 저장, 첨부파일, 내보내기, 삭제.
 * UI 는 기본 틀만 둡니다(사용자와 따로 다듬기).
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  MAX_ATTACHMENT_SIZE,
  documentApi,
  type Attachment,
  type DocumentCategory,
  type DocumentDetail,
} from '@/api/documents'
import CollabEditor, { type CollabUser } from '@/components/docs/CollabEditor.vue'
import { useDocumentCategories } from '@/composables/useDocumentCategories'
import { useViewingDocument } from '@/realtime/useProjectEvents'
import CommentThread from '@/components/comments/CommentThread.vue'
import LinkedTasks from '@/components/tasks/LinkedTasks.vue'
import { apiCode, apiMessage } from './docErrors'

const route = useRoute()
const auth = useAuthStore()
const router = useRouter()
const projectId = computed(() => Number(route.params.projectId))
const docId = computed(() => Number(route.params.docId))

const doc = ref<DocumentDetail | null>(null)
const title = ref('')
const userName = ref('')
const status = ref<'connecting' | 'connected' | 'disconnected' | 'denied'>('connecting')
const users = ref<(CollabUser & { isSelf: boolean })[]>([])
/** 나를 뺀, 지금 같이 보고 있는 사람 */
const others = computed(() => users.value.filter((u) => !u.isSelf))
const editingText = computed(() =>
  others.value.length ? `${others.value.map((u) => u.name).join(', ')} 님이 편집 중` : '',
)
const readOnly = ref(true)
const { categories } = useDocumentCategories(projectId)
// 문서 목록에 "OOO 님이 편집 중" 으로 보이도록 접속자 정보에 이 문서를 알립니다.
useViewingDocument(projectId, docId)

const STATUS_LABEL = { connecting: '연결 중', connected: '실시간 연결됨', disconnected: '연결 끊김', denied: '접근 권한 없음' }

async function load() {
  try {
    doc.value = await documentApi.get(projectId.value, docId.value)
    title.value = doc.value.title
  } catch (e) {
    ElMessage.error(apiMessage(e, '문서를 불러오지 못했습니다.'))
    router.replace({ name: 'doc-list', params: { projectId: projectId.value } })
  }
}

onMounted(async () => {
  // 커서 옆에 보일 내 이름
  userName.value = auth.user?.name ?? '익명'
  await Promise.all([load(), loadAttachments()])
})
watch(docId, () => Promise.all([load(), loadAttachments()]))

async function saveMeta(patch: { title?: string; category?: DocumentCategory }) {
  if (!doc.value) return
  if (patch.title !== undefined && (!patch.title.trim() || patch.title.trim() === doc.value.title)) {
    title.value = doc.value.title
    return
  }
  try {
    doc.value = await documentApi.update(projectId.value, docId.value, { ...patch, version: doc.value.version })
    title.value = doc.value.title
  } catch (e) {
    ElMessage.error(apiMessage(e, '저장하지 못했습니다.'))
    if (apiCode(e) === 'DOCUMENT_CONFLICT') await load()
  }
}

async function saveRevision() {
  const note = await ElMessageBox.prompt('이 버전에 남길 메모 (선택)', '버전 저장', {
    confirmButtonText: '저장',
    cancelButtonText: '취소',
    inputValue: '',
  })
    .then((r) => r.value)
    .catch(() => null)
  if (note === null) return
  try {
    const rev = await documentApi.saveRevision(projectId.value, docId.value, note || undefined)
    ElMessage.success(`버전 ${rev.revisionNo} 을(를) 저장했습니다.`)
  } catch (e) {
    ElMessage.error(apiMessage(e, '버전을 저장하지 못했습니다.'))
  }
}

async function exportMarkdown() {
  const res = await http.get<Blob>(documentApi.exportUrl(projectId.value, docId.value), { responseType: 'blob' })
  const url = URL.createObjectURL(res.data)
  const a = document.createElement('a')
  a.href = url
  a.download = `${doc.value?.title ?? 'document'}.md`
  a.click()
  URL.revokeObjectURL(url)
}

async function saveAsTemplate() {
  if (!doc.value) return
  const name = await ElMessageBox.prompt('템플릿 이름', '템플릿으로 저장', { inputValue: doc.value.title })
    .then((r) => r.value)
    .catch(() => null)
  if (!name) return
  try {
    await documentApi.saveAsTemplate(projectId.value, {
      name,
      category: doc.value.category,
      sourceDocumentId: docId.value,
    })
    ElMessage.success('템플릿으로 저장했습니다.')
  } catch (e) {
    ElMessage.error(apiMessage(e))
  }
}

async function removeDoc() {
  const ok = await ElMessageBox.confirm('이 문서(와 하위 문서)를 삭제할까요?', '문서 삭제', { type: 'warning' })
    .then(() => true)
    .catch(() => false)
  if (!ok) return
  try {
    await documentApi.remove(projectId.value, docId.value)
    router.replace({ name: 'doc-list', params: { projectId: projectId.value } })
  } catch (e) {
    ElMessage.error(apiMessage(e, '삭제하지 못했습니다.'))
  }
}

// 첨부파일
const attachments = ref<Attachment[]>([])
const uploading = ref(false)
const fileInput = ref<HTMLInputElement | null>(null)

async function loadAttachments() {
  attachments.value = await documentApi.attachments(projectId.value, docId.value).catch(() => [])
}

async function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (file.size > MAX_ATTACHMENT_SIZE) {
    ElMessage.warning('첨부파일은 1개당 20MB까지 올릴 수 있습니다.')
    return
  }
  uploading.value = true
  try {
    await documentApi.upload(projectId.value, docId.value, file)
    await loadAttachments()
  } catch (e) {
    ElMessage.error(apiMessage(e, '파일을 올리지 못했습니다.'))
  } finally {
    uploading.value = false
  }
}

async function removeAttachment(a: Attachment) {
  try {
    await documentApi.removeAttachment(projectId.value, a.id)
    await loadAttachments()
  } catch (e) {
    ElMessage.error(apiMessage(e, '삭제하지 못했습니다.'))
  }
}

function formatSize(bytes: number) {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}
</script>

<template>
  <div v-if="doc" class="doc-edit">
    <div class="doc-edit__header">
      <el-input
        v-model="title"
        class="doc-edit__title"
        :disabled="!doc.canEdit"
        maxlength="200"
        @blur="saveMeta({ title })"
        @keyup.enter="($event.target as HTMLInputElement).blur()"
      />
      <el-select
        :model-value="doc.category"
        :disabled="!doc.canEdit"
        style="width: 110px"
        @update:model-value="(v: DocumentCategory) => saveMeta({ category: v })"
      >
        <el-option v-for="c in categories" :key="c.code" :label="c.name" :value="c.code" />
      </el-select>
    </div>

    <div class="doc-edit__toolbar">
      <el-tag :type="status === 'connected' ? 'success' : status === 'denied' ? 'danger' : 'info'" size="small">
        {{ STATUS_LABEL[status] }}
      </el-tag>
      <el-tag v-if="readOnly" type="warning" size="small">읽기 전용</el-tag>
      <span class="doc-edit__users">
        <el-tag v-for="u in others" :key="u.clientId" :color="u.color" effect="dark" size="small" round>
          {{ u.name }}
        </el-tag>
        <span v-if="editingText" class="doc-edit__editing">{{ editingText }}</span>
      </span>
      <span class="doc-edit__spacer" />
      <el-button v-if="doc.canEdit" size="small" @click="saveRevision">버전 저장</el-button>
      <el-button size="small" @click="router.push({ name: 'doc-history', params: { projectId, docId } })">
        버전 기록
      </el-button>
      <el-button size="small" @click="exportMarkdown">Markdown 내보내기</el-button>
      <el-button v-if="doc.canEdit" size="small" @click="saveAsTemplate">템플릿으로 저장</el-button>
      <el-button v-if="doc.canDelete" size="small" type="danger" plain @click="removeDoc">삭제</el-button>
    </div>

    <CollabEditor
      v-if="userName"
      :key="docId"
      :project-id="projectId"
      :doc-id="docId"
      :user-name="userName"
      @status="status = $event"
      @users="users = $event"
      @read-only="readOnly = $event"
    />

    <section class="doc-edit__attachments">
      <h3>첨부파일</h3>
      <ul>
        <li v-for="a in attachments" :key="a.id">
          <el-link @click="documentApi.download(projectId, a)">{{ a.fileName }}</el-link>
          <span class="doc-edit__size">{{ formatSize(a.size) }}</span>
          <el-button v-if="doc.canEdit" link size="small" type="danger" @click="removeAttachment(a)">삭제</el-button>
        </li>
        <li v-if="!attachments.length" class="doc-edit__empty">첨부파일이 없습니다</li>
      </ul>
      <template v-if="doc.canEdit">
        <input ref="fileInput" type="file" hidden @change="onFileChange" />
        <el-button size="small" :loading="uploading" @click="fileInput?.click()">파일 올리기 (20MB까지)</el-button>
      </template>
    </section>

    <LinkedTasks :project-id="projectId" :document-id="docId" />

    <CommentThread class="doc-edit__comments" :project-id="projectId" target-type="DOCUMENT" :target-id="docId" />
  </div>
</template>

<style scoped>
.doc-edit__header,
.doc-edit__toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}
.doc-edit__title :deep(input) {
  font-size: 20px;
  font-weight: 700;
}
.doc-edit__users {
  display: flex;
  gap: 4px;
}
.doc-edit__editing {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.doc-edit__spacer {
  flex: 1;
}
.doc-edit__attachments,
.doc-edit__comments {
  margin-top: 24px;
}
.doc-edit__size,
.doc-edit__empty {
  color: var(--el-text-color-secondary);
  margin: 0 8px;
}
</style>
