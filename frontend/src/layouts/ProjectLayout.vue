<script setup lang="ts">
import ProjectSidebar from '@/components/layout/ProjectSidebar.vue'

/** 프로젝트 작업공간 틀: 왼쪽 사이드 메뉴 + 오른쪽 본문. */
</script>

<template>
  <div class="project-layout">
    <ProjectSidebar />
    <main class="project-layout__main">
      <div class="page-container">
        <RouterView />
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
