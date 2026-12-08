<script setup lang="ts">
import ProjectSidebar from '@/components/layout/ProjectSidebar.vue'
import { useWorkspaceStore } from '@/stores/workspace'

/** 프로젝트 작업공간 틀: 왼쪽 사이드 메뉴 + 오른쪽 본문. 멤버가 아니면 본문 대신 안내를 보여 줍니다. */
const workspace = useWorkspaceStore()
</script>

<template>
  <div class="project-layout">
    <ProjectSidebar v-if="workspace.currentProject" />
    <main class="project-layout__main">
      <div class="page-container">
        <el-result
          v-if="workspace.projectError"
          icon="warning"
          title="프로젝트를 찾을 수 없어요"
          sub-title="없는 프로젝트이거나 이 프로젝트의 멤버가 아니에요."
        >
          <template #extra>
            <el-button type="primary" @click="$router.push('/')">홈으로</el-button>
          </template>
        </el-result>
        <RouterView v-else-if="workspace.currentProject" />
      </div>
    </main>
  </div>
</template>

<style scoped>
.project-layout {
  display: flex;
  height: 100%;
}
.project-layout__main {
  flex: 1;
  min-width: 0;
  overflow: auto;
}
</style>
