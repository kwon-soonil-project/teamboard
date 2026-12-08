<script setup lang="ts">
import { onMounted } from 'vue'
import { useSystemStore, type ServiceState } from '@/stores/system'

const system = useSystemStore()

const label: Record<ServiceState, string> = { checking: '확인 중', up: '정상', down: '연결 안 됨' }
const tagType: Record<ServiceState, 'info' | 'success' | 'danger'> = {
  checking: 'info',
  up: 'success',
  down: 'danger',
}

onMounted(() => system.check())
</script>

<template>
  <div class="home">
    <h1>TeamBoard</h1>
    <p class="home__desc">팀 프로젝트의 문서와 일정을 함께 관리하는 공간입니다.</p>

    <el-card class="home__status" shadow="never">
      <template #header>
        <div class="home__status-header">
          <span>서버 연결 상태</span>
          <el-button size="small" @click="system.check()">다시 확인</el-button>
        </div>
      </template>
      <el-descriptions :column="1" border>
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
.home {
  max-width: 720px;
  margin: 40px auto;
}
.home__desc {
  color: var(--el-text-color-secondary);
}
.home__status {
  margin-top: 24px;
}
.home__status-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
