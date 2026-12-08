<script setup lang="ts">
/** 모든 화면 맨 위에 쓰는 제목 줄. 오른쪽 버튼은 #actions 슬롯에 넣습니다. */
defineProps<{ title: string; description?: string }>()
</script>

<template>
  <header class="page-header">
    <div>
      <h1 class="page-header__title">{{ title }}</h1>
      <p v-if="description" class="page-header__desc">{{ description }}</p>
    </div>
    <div class="page-header__actions">
      <slot name="actions" />
    </div>
  </header>
</template>

<style scoped>
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--tb-space-4);
  margin-bottom: var(--tb-space-6);
}
.page-header__title {
  font-size: var(--tb-font-page-title);
  font-weight: 700;
}
.page-header__desc {
  margin: var(--tb-space-1) 0 0;
  color: var(--el-text-color-secondary);
}
.page-header__actions {
  display: flex;
  gap: var(--tb-space-2);
}
</style>
