<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import AppHeader from '@/components/layout/AppHeader.vue'
import ProjectPresence from '@/components/realtime/ProjectPresence.vue'
import NotificationPermissionPrompt from '@/components/realtime/NotificationPermissionPrompt.vue'
import { useWorkspaceStore } from '@/stores/workspace'

/**
 * 로그인 후 모든 화면의 틀: 위에 상단바, 아래에 본문.
 * 프로젝트 화면은 본문 안에서 ProjectLayout 이 사이드 메뉴를 한 번 더 그립니다.
 */
const route = useRoute()
const workspace = useWorkspaceStore()

function toId(value: unknown): number | null {
  const n = Number(value)
  return Number.isFinite(n) && n > 0 ? n : null
}

const projectId = computed(() => toId(route.params.projectId))

watch(
  () => [route.params.teamId, route.params.projectId],
  ([teamId, projectId]) =>
    workspace.syncFromRoute({ teamId: toId(teamId), projectId: toId(projectId) }),
  { immediate: true },
)
</script>

<template>
  <div class="app-layout">
    <AppHeader>
      <template v-if="projectId" #presence>
        <ProjectPresence :project-id="projectId" />
      </template>
    </AppHeader>
    <NotificationPermissionPrompt />
    <div class="app-layout__body">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.app-layout {
  height: 100%;
  display: flex;
  flex-direction: column;
}
.app-layout__body {
  flex: 1;
  min-height: 0;
  overflow: auto;
}
</style>
