<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import {
  Calendar,
  ChatDotRound,
  Clock,
  Document,
  Odometer,
  Setting,
  Tickets,
} from '@element-plus/icons-vue'
import { useWorkspaceStore } from '@/stores/workspace'

/** 프로젝트 안 이동 메뉴. 새 메뉴는 items 에 한 줄 추가하면 됩니다. */
const route = useRoute()
const workspace = useWorkspaceStore()

const base = computed(() => `/projects/${route.params.projectId}`)

const items = [
  { path: '', label: '개요', icon: Odometer },
  { path: '/docs', label: '문서', icon: Document },
  { path: '/tasks', label: '작업', icon: Tickets },
  { path: '/schedule', label: '일정', icon: Calendar },
  { path: '/meetings', label: '회의', icon: ChatDotRound },
  { path: '/activity', label: '활동', icon: Clock },
  { path: '/settings', label: '설정', icon: Setting },
]

// 문서 상세(/docs/3)에서도 '문서' 메뉴가 켜지도록 가장 길게 맞는 항목을 고릅니다.
const active = computed(() => {
  const matches = items
    .map((item) => base.value + item.path)
    .filter((path) => route.path === path || route.path.startsWith(path + '/'))
  return matches.sort((a, b) => b.length - a.length)[0] ?? base.value
})
</script>

<template>
  <aside class="project-sidebar">
    <div class="project-sidebar__name">{{ workspace.currentProject?.name ?? '프로젝트' }}</div>
    <el-menu :default-active="active" router class="project-sidebar__menu">
      <el-menu-item v-for="item in items" :key="item.path" :index="base + item.path">
        <el-icon><component :is="item.icon" /></el-icon>
        <span>{{ item.label }}</span>
      </el-menu-item>
    </el-menu>
  </aside>
</template>

<style scoped>
.project-sidebar {
  width: var(--tb-sidebar-width);
  flex-shrink: 0;
  background: var(--tb-bg-surface);
  border-right: 1px solid var(--el-border-color-light);
  display: flex;
  flex-direction: column;
}
.project-sidebar__name {
  padding: var(--tb-space-4) var(--tb-space-6) var(--tb-space-2);
  font-size: var(--tb-font-section-title);
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.project-sidebar__menu {
  border-right: none;
}
</style>
