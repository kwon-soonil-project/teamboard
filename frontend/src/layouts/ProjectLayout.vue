<script setup lang="ts">
import { ElMessage } from 'element-plus'
import ProjectSidebar from '@/components/layout/ProjectSidebar.vue'
import { useWorkspaceStore } from '@/stores/workspace'
import { projectsApi } from '@/api/projects'
import { errorMessage } from '@/api/http'

/** 프로젝트 작업공간 틀: 왼쪽 사이드 메뉴 + 오른쪽 본문. 멤버가 아니면 본문 대신 안내를 보여 줍니다. */
const workspace = useWorkspaceStore()

async function unarchive() {
  const p = workspace.currentProject
  if (!p) return
  try {
    await projectsApi.unarchive(p.id)
    await workspace.loadProject(p.id)
    await workspace.loadProjects(p.teamId)
  } catch (e) {
    ElMessage.error(errorMessage(e))
  }
}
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
        <template v-else-if="workspace.currentProject">
          <el-alert
            v-if="workspace.currentProject.archived"
            type="info"
            :closable="false"
            show-icon
            class="project-layout__archived"
            data-test="archived-banner"
            title="보관된 프로젝트예요. 읽기만 할 수 있어요."
          >
            <el-button
              v-if="workspace.currentProject.memberRole === 'MANAGER'"
              size="small"
              @click="unarchive"
            >
              보관 해제
            </el-button>
          </el-alert>
          <RouterView />
        </template>
      </div>
    </main>
  </div>
</template>

<style scoped>
.project-layout {
  display: flex;
  height: 100%;
}
.project-layout__archived {
  margin-bottom: var(--tb-space-4);
}
.project-layout__main {
  flex: 1;
  min-width: 0;
  overflow: auto;
}
</style>
