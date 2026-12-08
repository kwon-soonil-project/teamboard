<script setup lang="ts">
/**
 * 문서·작업 아래에 붙는 댓글 영역: 목록, 답글(한 단계), @멘션, 고치기·삭제, 실시간 반영.
 * UI 는 기본 틀만 둡니다(사용자와 따로 다듬기).
 */
import { computed, onScopeDispose, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  MAX_COMMENT_LENGTH,
  commentApi,
  findMentionIds,
  splitMentions,
  type Comment,
  type CommentTargetType,
} from '@/api/comments'
import { projectsApi, type ProjectMember } from '@/api/projects'
import { subscribe } from '@/realtime/client'
import type { ProjectEvent } from '@/realtime/types'
import { useAuthStore } from '@/stores/auth'
import { useWorkspaceStore } from '@/stores/workspace'

const props = defineProps<{
  projectId: number
  targetType: CommentTargetType
  targetId: number
}>()
const emit = defineEmits<{ count: [number] }>()

const auth = useAuthStore()
const workspace = useWorkspaceStore()
const comments = ref<Comment[]>([])
const members = ref<ProjectMember[]>([])
const loading = ref(false)

const me = computed(() => auth.user?.id ?? null)
const isManager = computed(() => workspace.can('MANAGER'))
const mentionOptions = computed(() =>
  members.value
    .filter((m) => m.name && m.userId !== me.value)
    .map((m) => ({
      value: m.name!,
      label: m.accountType === 'AGENT' ? `${m.name} (AI)` : m.name!,
    })),
)
const total = computed(() =>
  comments.value.reduce(
    (n, c) => n + (c.deleted ? 0 : 1) + c.replies.filter((r) => !r.deleted).length,
    0,
  ),
)
watch(total, (n) => emit('count', n))

async function load() {
  loading.value = true
  try {
    comments.value = await commentApi.list(props.projectId, props.targetType, props.targetId)
  } catch {
    ElMessage.error('댓글을 불러오지 못했습니다.')
  } finally {
    loading.value = false
  }
}
async function loadMembers() {
  members.value = await projectsApi.members(props.projectId).catch(() => [])
}

// 실시간: 같은 대상의 댓글이 바뀌면 다시 불러옵니다. (목록이 작아 통째로 읽는 편이 단순합니다)
let unsubscribe: (() => void) | null = null
function listen() {
  unsubscribe?.()
  unsubscribe = subscribe<ProjectEvent<{ targetType: string; targetId: number }>>(
    `/topic/projects/${props.projectId}`,
    (e) => {
      if (!e.type.startsWith('COMMENT_')) return
      if (e.payload?.targetType === props.targetType && e.payload?.targetId === props.targetId) {
        void load()
      }
    },
  )
}
onScopeDispose(() => unsubscribe?.())

// ── 쓰기·답글
const draft = ref('')
const replyDraft = ref('')
const replyTo = ref<number | null>(null)
const sending = ref(false)

async function send(text: string, parentId: number | null) {
  const content = text.trim()
  if (!content) return false
  sending.value = true
  try {
    await commentApi.create(props.projectId, {
      targetType: props.targetType,
      targetId: props.targetId,
      parentId,
      content,
      mentionIds: findMentionIds(content, members.value),
    })
    await load()
    return true
  } catch (e) {
    ElMessage.error(errorMessage(e, '댓글을 남기지 못했습니다.'))
    return false
  } finally {
    sending.value = false
  }
}
async function submit() {
  if (await send(draft.value, null)) draft.value = ''
}
async function submitReply(parentId: number) {
  if (await send(replyDraft.value, parentId)) {
    replyDraft.value = ''
    replyTo.value = null
  }
}
function startReply(c: Comment) {
  replyTo.value = c.id
  replyDraft.value = ''
}

// ── 고치기·삭제
const editing = ref<number | null>(null)
const editDraft = ref('')
function startEdit(c: Comment) {
  editing.value = c.id
  editDraft.value = c.content ?? ''
}
async function saveEdit(c: Comment) {
  const content = editDraft.value.trim()
  if (!content) return
  try {
    await commentApi.update(props.projectId, c.id, {
      content,
      mentionIds: findMentionIds(content, members.value),
    })
    editing.value = null
    await load()
  } catch (e) {
    ElMessage.error(errorMessage(e, '댓글을 고치지 못했습니다.'))
  }
}
async function remove(c: Comment) {
  const ok = await ElMessageBox.confirm('이 댓글을 삭제할까요?', '댓글 삭제', { type: 'warning' })
    .then(() => true)
    .catch(() => false)
  if (!ok) return
  try {
    await commentApi.remove(props.projectId, c.id)
    await load()
  } catch (e) {
    ElMessage.error(errorMessage(e, '댓글을 삭제하지 못했습니다.'))
  }
}

const canEdit = (c: Comment) => !c.deleted && c.author.userId === me.value
const canDelete = (c: Comment) => !c.deleted && (c.author.userId === me.value || isManager.value)

function errorMessage(e: unknown, fallback: string) {
  const data = (e as { response?: { data?: { message?: string } } })?.response?.data
  return data?.message ?? fallback
}
function formatTime(iso: string) {
  const d = new Date(iso)
  return `${d.getMonth() + 1}/${d.getDate()} ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}
const authorName = (c: Comment) => c.author.name ?? `#${c.author.userId}`

// 대상이 바뀌면 다시 불러오고 구독합니다. (위 상태를 모두 선언한 뒤에 둡니다)
watch(
  () => [props.projectId, props.targetType, props.targetId] as const,
  () => {
    replyTo.value = null
    editing.value = null
    void load()
    listen()
  },
  { immediate: true },
)
watch(() => props.projectId, loadMembers, { immediate: true })
</script>

<template>
  <section v-loading="loading" class="comments">
    <h3 class="comments__title">댓글 {{ total || '' }}</h3>

    <ul class="comments__list">
      <li v-for="c in comments" :key="c.id" class="comments__item">
        <template v-for="item in [c, ...c.replies]" :key="item.id">
          <div
            :class="['comment', { 'comment--reply': item.parentId != null }]"
            :data-test="`comment-${item.id}`"
          >
            <el-avatar :size="24" :src="item.author.profileImageUrl ?? undefined">
              {{ authorName(item).slice(0, 1) }}
            </el-avatar>
            <div class="comment__body">
              <div class="comment__head">
                <strong>{{ authorName(item) }}</strong>
                <el-tag v-if="item.author.accountType === 'AGENT'" size="small" type="info"
                  >AI</el-tag
                >
                <span class="comment__time">{{ formatTime(item.createdAt) }}</span>
                <span v-if="item.edited" class="comment__time">(수정됨)</span>
              </div>

              <p v-if="item.deleted" class="comment__deleted">삭제된 댓글입니다.</p>
              <div v-else-if="editing === item.id" class="comment__edit">
                <el-mention
                  v-model="editDraft"
                  type="textarea"
                  :autosize="{ minRows: 2 }"
                  :options="mentionOptions"
                  :maxlength="MAX_COMMENT_LENGTH"
                />
                <div class="comment__actions">
                  <el-button size="small" @click="editing = null">취소</el-button>
                  <el-button size="small" type="primary" @click="saveEdit(item)">저장</el-button>
                </div>
              </div>
              <p v-else class="comment__text">
                <template
                  v-for="(seg, i) in splitMentions(item.content ?? '', item.mentions)"
                  :key="i"
                >
                  <span v-if="seg.mention" class="comment__mention">{{ seg.text }}</span>
                  <template v-else>{{ seg.text }}</template>
                </template>
              </p>

              <div v-if="!item.deleted && editing !== item.id" class="comment__links">
                <el-button v-if="item.parentId == null" link size="small" @click="startReply(item)"
                  >답글</el-button
                >
                <el-button v-if="canEdit(item)" link size="small" @click="startEdit(item)"
                  >수정</el-button
                >
                <el-button
                  v-if="canDelete(item)"
                  link
                  size="small"
                  type="danger"
                  @click="remove(item)"
                  >삭제</el-button
                >
              </div>
            </div>
          </div>
        </template>

        <div v-if="replyTo === c.id" class="comment--reply comments__reply-form">
          <el-mention
            v-model="replyDraft"
            type="textarea"
            :autosize="{ minRows: 2 }"
            :options="mentionOptions"
            :maxlength="MAX_COMMENT_LENGTH"
            placeholder="답글 (@로 멤버 부르기)"
          />
          <div class="comment__actions">
            <el-button size="small" @click="replyTo = null">취소</el-button>
            <el-button size="small" type="primary" :loading="sending" @click="submitReply(c.id)"
              >답글</el-button
            >
          </div>
        </div>
      </li>
      <li v-if="!comments.length && !loading" class="comments__empty">아직 댓글이 없습니다</li>
    </ul>

    <div class="comments__form">
      <el-mention
        v-model="draft"
        type="textarea"
        :autosize="{ minRows: 2, maxRows: 8 }"
        :options="mentionOptions"
        :maxlength="MAX_COMMENT_LENGTH"
        placeholder="댓글 남기기 (@로 멤버 부르기)"
        data-test="comment-input"
        @keydown.ctrl.enter="submit"
        @keydown.meta.enter="submit"
      />
      <div class="comment__actions">
        <span class="comments__hint">Ctrl+Enter 로 보내기</span>
        <el-button
          type="primary"
          size="small"
          :loading="sending"
          :disabled="!draft.trim()"
          @click="submit"
        >
          댓글
        </el-button>
      </div>
    </div>
  </section>
</template>

<style scoped>
.comments__title {
  margin: 0 0 12px;
  font-size: 15px;
}
.comments__list {
  list-style: none;
  margin: 0;
  padding: 0;
}
.comments__item {
  border-bottom: 1px solid var(--el-border-color-lighter);
  padding: 8px 0;
}
.comment {
  display: flex;
  gap: 8px;
  padding: 4px 0;
}
.comment--reply {
  margin-left: 32px;
}
.comment__body {
  flex: 1;
  min-width: 0;
}
.comment__head {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
}
.comment__time,
.comments__hint,
.comments__empty,
.comment__deleted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.comment__text {
  margin: 4px 0;
  white-space: pre-wrap;
  word-break: break-word;
}
.comment__mention {
  color: var(--el-color-primary);
  font-weight: 600;
}
.comment__actions {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 8px;
  margin-top: 6px;
}
.comments__hint {
  margin-right: auto;
}
.comments__reply-form {
  margin-top: 6px;
}
.comments__form {
  margin-top: 12px;
}
.comments__empty {
  padding: 12px 0;
}
</style>
