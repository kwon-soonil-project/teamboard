<script setup lang="ts">
/**
 * 공동 편집기 (최소 구성). Tiptap + Yjs, Hocuspocus 로 동기화합니다.
 * - 접속할 때마다 Spring 에서 새 접속권을 받아 씁니다(5분 만료, 재접속 대비).
 * - 다른 사람의 커서와 이름이 보입니다(CollaborationCaret).
 * - 저장은 collab 서버가 자동으로 합니다. 이 화면에는 저장 버튼이 없습니다.
 * 툴바·스타일은 UI 다듬기 때 정합니다.
 */
import { onBeforeUnmount, ref, shallowRef } from 'vue'
import { EditorContent, useEditor } from '@tiptap/vue-3'
import StarterKit from '@tiptap/starter-kit'
import Collaboration from '@tiptap/extension-collaboration'
import CollaborationCaret from '@tiptap/extension-collaboration-caret'
import { HocuspocusProvider } from '@hocuspocus/provider'
import * as Y from 'yjs'
import { collabUrl, documentApi } from '@/api/documents'

const props = defineProps<{
  projectId: number
  docId: number
  userName: string
}>()

export interface CollabUser {
  clientId: number
  name: string
  color: string
}

const emit = defineEmits<{
  /** 접속 상태: connecting / connected / disconnected / denied */
  status: [status: 'connecting' | 'connected' | 'disconnected' | 'denied']
  /** 지금 이 문서를 보고 있는 사람들 (isSelf: 나) */
  users: [users: (CollabUser & { isSelf: boolean })[]]
  readOnly: [readOnly: boolean]
}>()

const COLORS = ['#e8590c', '#2f9e44', '#1971c2', '#9c36b5', '#c2255c', '#0c8599', '#f08c00', '#5c940d']
const color = COLORS[Math.floor(Math.random() * COLORS.length)]!

const ydoc = new Y.Doc()
const readOnly = ref(true)
const synced = ref(false)

const provider = shallowRef(
  new HocuspocusProvider({
    url: collabUrl(),
    name: `doc-${props.docId}`,
    document: ydoc,
    // 함수로 주면 재접속할 때마다 새 접속권을 받습니다.
    token: async () => {
      const ticket = await documentApi.collabTicket(props.projectId, props.docId)
      readOnly.value = ticket.readOnly
      editor.value?.setEditable(!ticket.readOnly)
      emit('readOnly', ticket.readOnly)
      return ticket.token
    },
    onStatus: ({ status }) => emit('status', status as 'connecting' | 'connected' | 'disconnected'),
    onAuthenticationFailed: () => emit('status', 'denied'),
    onSynced: () => {
      synced.value = true
    },
    onAwarenessUpdate: ({ states }) => {
      emit(
        'users',
        states
          .filter((s) => s.user)
          .map((s) => ({
            clientId: s.clientId,
            name: s.user.name as string,
            color: s.user.color as string,
            isSelf: s.clientId === ydoc.clientID,
          })),
      )
    },
  }),
)

const editor = useEditor({
  editable: false,
  extensions: [
    // 되돌리기는 Collaboration 이 내 변경만 되돌리도록 따로 처리합니다.
    StarterKit.configure({ undoRedo: false }),
    Collaboration.configure({ document: ydoc }),
    CollaborationCaret.configure({ provider: provider.value, user: { name: props.userName, color } }),
  ],
})

onBeforeUnmount(() => {
  provider.value.destroy()
  ydoc.destroy()
})

defineExpose({ synced, readOnly })
</script>

<template>
  <div class="collab-editor" :class="{ 'collab-editor--readonly': readOnly }">
    <EditorContent :editor="editor" />
  </div>
</template>

<style>
/* 다른 사람 커서 (CollaborationCaret 기본 클래스) */
.collaboration-carets__caret {
  border-left: 1px solid;
  border-right: 1px solid;
  margin-left: -1px;
  margin-right: -1px;
  pointer-events: none;
  position: relative;
  word-break: normal;
}
.collaboration-carets__label {
  border-radius: 3px 3px 3px 0;
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  left: -1px;
  line-height: normal;
  padding: 0.1rem 0.3rem;
  position: absolute;
  top: -1.4em;
  user-select: none;
  white-space: nowrap;
}
</style>

<style scoped>
.collab-editor :deep(.tiptap) {
  min-height: 400px;
  outline: none;
  padding: 16px;
  border: 1px solid var(--el-border-color);
  border-radius: 4px;
  line-height: 1.6;
}
.collab-editor--readonly :deep(.tiptap) {
  background: var(--el-fill-color-lighter);
}
</style>
