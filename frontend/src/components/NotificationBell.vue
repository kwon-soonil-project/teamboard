<script setup lang="ts">
import { Bell } from '@element-plus/icons-vue'
import { useNotificationStore } from '@/stores/notifications'

const store = useNotificationStore()
</script>

<template>
  <RouterLink to="/notifications" class="bell" aria-label="알림함" data-test="notification-bell">
    <el-badge :value="store.unreadCount" :hidden="!store.hasUnread" :max="99">
      <el-icon :size="20"><Bell /></el-icon>
    </el-badge>
  </RouterLink>
</template>

<style scoped>
.bell {
  display: inline-flex;
  color: var(--el-text-color-regular);
}
</style>
