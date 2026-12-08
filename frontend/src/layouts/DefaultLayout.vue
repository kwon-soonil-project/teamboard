<script setup lang="ts"></script>

<template>
  <el-container class="layout">
    <el-header class="layout__header">
      <RouterLink to="/" class="layout__logo">TeamBoard</RouterLink>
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
.layout__logo {
  font-size: 20px;
  font-weight: 700;
  color: var(--el-color-primary);
  text-decoration: none;
}
</style>
