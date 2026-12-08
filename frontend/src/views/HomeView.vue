<script setup lang="ts">
import { computed, onMounted } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import { useSystemStore, type ServiceState } from '@/stores/system'
import { useWorkspaceStore } from '@/stores/workspace'
import { ME, TODAY, statusLabel, tasks } from '@/mocks/projectData'

// 예시 데이터: 작업 기능에서 GET /me/tasks 로 바꿔 주세요.
const myTasks = computed(() => tasks.filter((t) => t.assignees.includes(ME) && t.status !== 'DONE'))

const system = useSystemStore()
const workspace = useWorkspaceStore()

const label: Record<ServiceState, string> = { checking: '확인 중', up: '정상', down: '연결 안 됨' }
const tagType: Record<ServiceState, 'info' | 'success' | 'danger'> = {
  checking: 'info',
  up: 'success',
  down: 'danger',
}

onMounted(() => system.check())
</script>

<template>
  <div class="page-container">
    <PageHeader title="홈" description="내 팀과 내게 배정된 작업을 한눈에 봅니다." />

    <div class="home__grid">
      <el-card shadow="never">
        <template #header>내 팀</template>
        <ul class="home__list">
          <li v-for="team in workspace.teams" :key="team.id">
            <RouterLink :to="`/teams/${team.id}`">{{ team.name }}</RouterLink>
          </li>
        </ul>
      </el-card>

      <el-card shadow="never">
        <template #header>내게 배정된 작업</template>
        <el-empty v-if="!myTasks.length" description="배정된 작업이 없습니다" :image-size="60" />
        <ul v-else class="home__list">
          <li v-for="t in myTasks" :key="t.id">
            <RouterLink :to="`/projects/${t.projectId}/tasks`">{{ t.title }}</RouterLink>
            <el-tag size="small" class="home__tag">{{ statusLabel[t.status] }}</el-tag>
            <span :class="['home__due', { 'home__due--late': t.dueDate <= TODAY }]">
              ~{{ t.dueDate.slice(5) }}
            </span>
          </li>
        </ul>
      </el-card>
    </div>

    <!-- 개발용: 서버 연결 상태. 기능이 자리 잡으면 지웁니다. -->
    <el-card class="home__status" shadow="never">
      <template #header>
        <div class="home__status-header">
          <span>서버 연결 상태 (개발용)</span>
          <el-button size="small" @click="system.check()">다시 확인</el-button>
        </div>
      </template>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="백엔드 (Spring)">
          <el-tag :type="tagType[system.backend]" data-test="backend-status">
            {{ label[system.backend] }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="문서 동기화 (Hocuspocus)">
          <el-tag :type="tagType[system.collab]" data-test="collab-status">
            {{ label[system.collab] }}
          </el-tag>
        </el-descriptions-item>
      </el-descriptions>
    </el-card>
  </div>
</template>

<style scoped>
.home__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: var(--tb-space-4);
}
.home__list {
  margin: 0;
  padding-left: var(--tb-space-4);
  line-height: 2;
}
.home__tag {
  margin-left: var(--tb-space-2);
}
.home__due {
  margin-left: var(--tb-space-2);
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
}
.home__due--late {
  color: var(--el-color-danger);
}
.home__status {
  margin-top: var(--tb-space-6);
}
.home__status-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
