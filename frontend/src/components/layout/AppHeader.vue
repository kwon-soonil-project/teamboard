<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ArrowDown, Bell } from '@element-plus/icons-vue'
import { computed } from 'vue'
import { useWorkspaceStore } from '@/stores/workspace'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'

/**
 * 상단바: 로고 · 팀 이동 · 프로젝트 이동 | 알림 · 내 메뉴.
 * 지금 프로젝트를 보는 팀원 아바타는 #presence 자리(AppLayout 의 ProjectPresence)에 들어갑니다.
 */
const router = useRouter()
const workspace = useWorkspaceStore()

const auth = useAuthStore()
// 로그인 확인을 건너뛴 개발 화면에서는 이름이 없으니 '게스트'로 보여 줍니다.
const me = computed(() => ({ name: auth.user?.name ?? '게스트' }))
const notifications = useNotificationStore()
const unread = computed(() => notifications.unreadCount)

async function onUserCommand(command: string) {
  if (command === 'logout') {
    await auth.logout()
    await router.push('/login')
  }
}
</script>

<template>
  <header class="app-header">
    <div class="app-header__left">
      <RouterLink to="/" class="app-header__logo">TeamBoard</RouterLink>

      <el-dropdown trigger="click" @command="(id: number) => router.push(`/teams/${id}`)">
        <button class="app-header__switcher" data-test="team-switcher">
          {{ workspace.currentTeam?.name ?? '팀 선택' }}
          <el-icon><ArrowDown /></el-icon>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item v-for="team in workspace.teams" :key="team.id" :command="team.id">
              {{ team.name }}
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>

      <template v-if="workspace.currentTeam">
        <span class="app-header__sep">/</span>
        <el-dropdown trigger="click" @command="(id: number) => router.push(`/projects/${id}`)">
          <button class="app-header__switcher" data-test="project-switcher">
            {{ workspace.currentProject?.name ?? '프로젝트 선택' }}
            <el-icon><ArrowDown /></el-icon>
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item
                v-for="project in workspace.projectsOfCurrentTeam"
                :key="project.id"
                :command="project.id"
              >
                {{ project.name }}
              </el-dropdown-item>
              <el-dropdown-item v-if="!workspace.projectsOfCurrentTeam.length" disabled>
                프로젝트가 없습니다
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </template>
    </div>

    <div class="app-header__right">
      <slot name="presence" />
      <el-badge :value="unread" :hidden="!unread" :max="99">
        <el-button text circle aria-label="알림" @click="router.push('/notifications')">
          <el-icon :size="18"><Bell /></el-icon>
        </el-button>
      </el-badge>
      <el-dropdown trigger="click" @command="onUserCommand">
        <button class="app-header__user">
          <el-avatar :size="28">{{ me.name.slice(0, 1) }}</el-avatar>
          <span>{{ me.name }}</span>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="profile">내 정보</el-dropdown-item>
            <el-dropdown-item command="logout" divided>로그아웃</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </header>
</template>

<style scoped>
.app-header {
  height: var(--tb-header-height);
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 var(--tb-space-6);
  background: var(--tb-bg-surface);
  border-bottom: 1px solid var(--el-border-color-light);
}
.app-header__left,
.app-header__right {
  display: flex;
  align-items: center;
  gap: var(--tb-space-3);
}
.app-header__logo {
  font-size: 18px;
  font-weight: 700;
  color: var(--el-color-primary);
  text-decoration: none;
  margin-right: var(--tb-space-3);
}
.app-header__sep {
  color: var(--el-text-color-placeholder);
}
.app-header__switcher,
.app-header__user {
  display: flex;
  align-items: center;
  gap: var(--tb-space-1);
  padding: var(--tb-space-1) var(--tb-space-2);
  border: none;
  border-radius: var(--tb-radius);
  background: none;
  font: inherit;
  color: var(--el-text-color-primary);
  cursor: pointer;
}
.app-header__switcher:hover,
.app-header__user:hover {
  background: var(--el-fill-color-light);
}
.app-header__user {
  gap: var(--tb-space-2);
}
</style>
