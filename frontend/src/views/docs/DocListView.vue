<script setup lang="ts">
import { computed, ref } from 'vue'
import { Plus, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/common/PageHeader.vue'
import MemberAvatars from '@/components/common/MemberAvatars.vue'
import { docs, type DocCategory } from '@/mocks/sample'

// 예시 데이터로 채운 화면입니다. 문서 기능에서 실제 API로 바꿉니다.
const categories: (DocCategory | '전체')[] = ['전체', '기획', '설계', '개발', '회의', '기타']
const category = ref<DocCategory | '전체'>('전체')
const keyword = ref('')

const rows = computed(() => {
  const filtered = docs.filter(
    (d) =>
      (category.value === '전체' || d.category === category.value) &&
      d.title.includes(keyword.value.trim()),
  )
  const ids = new Set(filtered.map((d) => d.id))
  // 하위 문서는 부모 아래에 접어서 보여 줍니다.
  return filtered
    .filter((d) => d.parentId === null || !ids.has(d.parentId))
    .map((d) => ({ ...d, children: filtered.filter((c) => c.parentId === d.id) }))
})

const tagType: Record<DocCategory, 'primary' | 'success' | 'warning' | 'info' | 'danger'> = {
  기획: 'primary',
  설계: 'success',
  개발: 'warning',
  회의: 'info',
  기타: 'info',
}
</script>

<template>
  <div>
    <PageHeader title="문서" description="기획·설계·개발 문서를 함께 쓰고 고칩니다.">
      <template #actions>
        <el-button type="primary" :icon="Plus">새 문서</el-button>
      </template>
    </PageHeader>

    <div class="toolbar">
      <el-radio-group v-model="category">
        <el-radio-button v-for="c in categories" :key="c" :value="c">{{ c }}</el-radio-button>
      </el-radio-group>
      <el-input
        v-model="keyword"
        :prefix-icon="Search"
        placeholder="제목 검색"
        clearable
        class="toolbar__search"
      />
    </div>

    <el-card shadow="never" body-style="padding: 0">
      <el-table :data="rows" row-key="id" default-expand-all>
        <el-table-column label="제목" min-width="280">
          <template #default="{ row }">
            <RouterLink :to="`/projects/${$route.params.projectId}/docs/${row.id}`">{{
              row.title
            }}</RouterLink>
          </template>
        </el-table-column>
        <el-table-column label="분류" width="100">
          <template #default="{ row }">
            <el-tag :type="tagType[row.category as DocCategory]" size="small" effect="light">{{
              row.category
            }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="작성자" width="100">
          <template #default="{ row }"><MemberAvatars :ids="[row.authorId]" /></template>
        </el-table-column>
        <el-table-column prop="updatedAt" label="마지막 수정" width="160" />
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  justify-content: space-between;
  gap: var(--tb-space-4);
  margin-bottom: var(--tb-space-4);
}
.toolbar__search {
  width: 240px;
}
</style>
