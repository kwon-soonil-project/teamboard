<script setup lang="ts">
/** 문서 목록: 한 단계 트리, 카테고리 필터, 검색, 새 문서(템플릿 선택). UI 는 기본 틀만 둡니다. */
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  buildTree,
  documentApi,
  type DocumentCategory,
  type DocumentListItem,
  type DocumentSummary,
  type DocumentTemplate,
} from '@/api/documents'
import { useDocumentCategories } from '@/composables/useDocumentCategories'
import { useProjectEvents } from '@/realtime/useProjectEvents'
import { useAuthStore } from '@/stores/auth'
import { usePresenceStore } from '@/stores/presence'
import { apiMessage } from './docErrors'

const route = useRoute()
const router = useRouter()
const projectId = computed(() => Number(route.params.projectId))

const docs = ref<DocumentListItem[]>([])
const loading = ref(false)
const category = ref<DocumentCategory | ''>('')
const q = ref('')
const tree = computed(() => buildTree(docs.value))
const { categories, label: categoryLabel } = useDocumentCategories(projectId)

// "OOO 님이 편집 중": 그 문서를 열어 둔 다른 사람 (상단바 접속자 정보 공유)
const auth = useAuthStore()
const presence = usePresenceStore()
function editingText(docId: number) {
  const others = (presence.editorsByDocument.get(docId) ?? []).filter((id) => id !== auth.user?.id)
  if (!others.length) return ''
  const names = others.slice(0, 2).map((id) => presence.nameOf(id))
  return `${names.join(', ')}${others.length > 2 ? ` 외 ${others.length - 2}명` : ''} 님이 편집 중`
}

// 다른 사람이 문서를 만들거나 지우거나 댓글을 달면 목록을 다시 불러옵니다.
useProjectEvents(
  projectId,
  ['DOCUMENT_CREATED', 'DOCUMENT_MOVED', 'DOCUMENT_DELETED', 'COMMENT_CREATED', 'COMMENT_DELETED'],
  () => void load(),
)

async function load() {
  loading.value = true
  try {
    docs.value = await documentApi.list(projectId.value, {
      category: category.value || undefined,
      q: q.value.trim() || undefined,
    })
  } catch (e) {
    ElMessage.error(apiMessage(e, '문서 목록을 불러오지 못했습니다.'))
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch([projectId, category], load)

// 새 문서
const createOpen = ref(false)
const templates = ref<DocumentTemplate[]>([])
const form = reactive({
  title: '',
  category: 'PLAN' as DocumentCategory,
  parentId: null as number | null,
  templateId: null as number | null,
})
const parentOptions = computed(() => docs.value.filter((d) => d.parentId === null))

async function openCreate(parentId: number | null = null) {
  Object.assign(form, { title: '', category: 'PLAN', parentId, templateId: null })
  createOpen.value = true
  if (!templates.value.length) {
    templates.value = await documentApi.templates(projectId.value).catch(() => [])
  }
}

watch(
  () => form.templateId,
  (id) => {
    const t = templates.value.find((x) => x.id === id)
    if (t) form.category = t.category
  },
)

async function create() {
  if (!form.title.trim()) {
    ElMessage.warning('제목을 입력해 주세요.')
    return
  }
  try {
    const doc = await documentApi.create(projectId.value, { ...form, title: form.title.trim() })
    createOpen.value = false
    router.push({ name: 'doc-edit', params: { projectId: projectId.value, docId: doc.id } })
  } catch (e) {
    ElMessage.error(apiMessage(e, '문서를 만들지 못했습니다.'))
  }
}

function open(doc: DocumentSummary) {
  router.push({ name: 'doc-edit', params: { projectId: projectId.value, docId: doc.id } })
}

function formatTime(iso: string | null) {
  return iso ? new Date(iso).toLocaleString('ko-KR') : ''
}
</script>

<template>
  <div class="doc-list">
    <div class="doc-list__header">
      <h1>문서</h1>
      <el-button type="primary" @click="openCreate()">새 문서</el-button>
    </div>

    <div class="doc-list__filters">
      <el-select v-model="category" placeholder="카테고리" clearable style="width: 140px">
        <el-option v-for="c in categories" :key="c.code" :label="c.name" :value="c.code" />
      </el-select>
      <el-input v-model="q" placeholder="제목·내용 검색" clearable style="width: 260px" @keyup.enter="load" @clear="load" />
      <el-button @click="load">검색</el-button>
    </div>

    <el-table
      v-loading="loading"
      :data="tree"
      row-key="id"
      :tree-props="{ children: 'children' }"
      default-expand-all
      empty-text="문서가 없습니다"
      @row-click="open"
    >
      <el-table-column label="제목" min-width="280">
        <template #default="{ row }">
          <span>{{ row.title }}</span>
          <el-tag v-if="editingText(row.id)" class="doc-list__editing" size="small" type="success" effect="plain">
            {{ editingText(row.id) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="카테고리" width="110">
        <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
      </el-table-column>
      <el-table-column label="댓글" width="70" align="center">
        <template #default="{ row }">{{ row.commentCount || '' }}</template>
      </el-table-column>
      <el-table-column label="수정" width="200">
        <template #default="{ row }">{{ formatTime(row.contentUpdatedAt ?? row.updatedAt) }}</template>
      </el-table-column>
      <el-table-column width="120">
        <template #default="{ row }">
          <el-button v-if="row.parentId === null" link size="small" @click.stop="openCreate(row.id)">
            하위 문서
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="createOpen" title="새 문서" width="480px">
      <el-form label-width="80px" @submit.prevent="create">
        <el-form-item label="제목">
          <el-input v-model="form.title" maxlength="200" autofocus />
        </el-form-item>
        <el-form-item label="템플릿">
          <el-select v-model="form.templateId" placeholder="빈 문서" clearable>
            <el-option v-for="t in templates" :key="t.id" :label="t.name" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="카테고리">
          <el-select v-model="form.category">
            <el-option v-for="c in categories" :key="c.code" :label="c.name" :value="c.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="상위 문서">
          <el-select v-model="form.parentId" placeholder="없음 (최상위)" clearable>
            <el-option v-for="d in parentOptions" :key="d.id" :label="d.title" :value="d.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createOpen = false">취소</el-button>
        <el-button type="primary" @click="create">만들기</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.doc-list__header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.doc-list__filters {
  display: flex;
  gap: 8px;
  margin: 12px 0;
}
.doc-list__editing {
  margin-left: 8px;
}
.doc-list :deep(.el-table__row) {
  cursor: pointer;
}
</style>
