<script setup lang="ts">
import NotificationBell from '@/components/NotificationBell.vue'
</script>

<template>
  <el-container class="layout">
    <el-header class="layout__header">
      <RouterLink to="/" class="layout__logo">TeamBoard</RouterLink>
      <NotificationBell class="layout__bell" />
    </el-header>
    <el-main>
      <slot />
    </el-main>
  </el-container>
</template>

<style scoped>
.layout {
  min-height: 100%;
}
.layout__header {
  display: flex;
  align-items: center;
  border-bottom: 1px solid var(--el-border-color-light);
}
.layout__bell {
  margin-left: auto;
}
.layout__logo {
  font-size: 20px;
  font-weight: 700;
  color: var(--el-color-primary);
  text-decoration: none;
}
</style>
