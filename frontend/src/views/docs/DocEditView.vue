<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import { docs } from '@/mocks/projectData'

/** 지금은 예시 문서를 읽기 전용으로 보여 줍니다. 공동 편집기는 문서 기능에서 붙입니다. */
const route = useRoute()
const projectId = computed(() => Number(route.params.projectId))
const doc = computed(() => docs.find((d) => d.id === Number(route.params.docId)))
</script>

<template>
  <div>
    <template v-if="doc">
      <PageHeader
        :title="doc.title"
        :description="`${doc.author} · ${doc.updatedAt} 수정 · v${doc.version}`"
      >
        <template #actions>
          <el-button @click="$router.push(`/projects/${projectId}/docs`)">목록</el-button>
          <el-button disabled>버전 기록</el-button>
          <el-button type="primary" disabled>편집</el-button>
        </template>
      </PageHeader>
      <el-card shadow="never">
        <pre class="doc-view__body">{{ doc.content }}</pre>
      </el-card>
    </template>
    <el-empty v-else description="문서를 찾을 수 없습니다" />
  </div>
</template>

<style scoped>
.doc-view__body {
  margin: 0;
  white-space: pre-wrap;
  font-family: inherit;
  line-height: 1.8;
}
</style>
