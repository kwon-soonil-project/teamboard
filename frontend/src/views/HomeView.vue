<script setup lang="ts">
import { onMounted } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import { useSystemStore, type ServiceState } from '@/stores/system'
import { useWorkspaceStore } from '@/stores/workspace'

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
        <el-empty description="작업 기능에서 채울 자리입니다" :image-size="60" />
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
.home__status {
  margin-top: var(--tb-space-6);
}
.home__status-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
