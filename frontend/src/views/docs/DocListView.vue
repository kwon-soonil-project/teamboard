<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import { byProject, docs } from '@/mocks/projectData'

const route = useRoute()
const projectId = computed(() => Number(route.params.projectId))

const keyword = ref('')
const category = ref('전체')
const categories = ['전체', '기획', '설계', '개발', '회의록']

const list = computed(() =>
  byProject(docs, projectId.value).filter(
    (d) =>
      (category.value === '전체' || d.category === category.value) &&
      d.title.includes(keyword.value.trim()),
  ),
)
</script>

<template>
  <div>
    <PageHeader title="문서" description="기획·설계·개발 문서와 회의록">
      <template #actions>
        <el-button type="primary" disabled>새 문서</el-button>
      </template>
    </PageHeader>

    <div class="doc-list__filters">
      <el-radio-group v-model="category">
        <el-radio-button v-for="c in categories" :key="c" :value="c">{{ c }}</el-radio-button>
      </el-radio-group>
      <el-input v-model="keyword" placeholder="제목 검색" clearable style="width: 240px" />
    </div>

    <el-card shadow="never">
      <el-table :data="list" empty-text="문서가 없습니다">
        <el-table-column label="제목">
          <template #default="{ row }">
            <RouterLink :to="`/projects/${projectId}/docs/${row.id}`">{{ row.title }}</RouterLink>
          </template>
        </el-table-column>
        <el-table-column label="분류" width="100">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.category }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="author" label="작성자" width="100" />
        <el-table-column label="버전" width="80">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column prop="updatedAt" label="마지막 수정" width="160" />
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.doc-list__filters {
  display: flex;
  justify-content: space-between;
  margin-bottom: var(--tb-space-4);
}
</style>
