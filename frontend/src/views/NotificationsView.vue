<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { notificationLink, useNotificationStore } from '@/stores/notifications'
import type { AppNotification } from '@/api/notifications'

/** 알림함 (동작 확인용 최소 화면. 디자인은 따로 다듬습니다.) */
const store = useNotificationStore()
const router = useRouter()
const unreadOnly = ref(false)

onMounted(() => store.load(unreadOnly.value))
watch(unreadOnly, (v) => store.load(v))

async function open(n: AppNotification) {
  await store.markRead(n)
  const link = notificationLink(n)
  if (link) router.push(link)
}
</script>

<template>
  <div class="notifications">
    <div class="notifications__bar">
      <h2>알림</h2>
      <el-switch v-model="unreadOnly" active-text="안 읽은 것만" />
      <el-button size="small" :disabled="!store.hasUnread" @click="store.markAllRead()">
        모두 읽음
      </el-button>
      <el-button
        v-if="store.browserPermission === 'default'"
        size="small"
        @click="store.requestBrowserPermission()"
      >
        브라우저 알림 켜기
      </el-button>
    </div>

    <el-empty v-if="!store.loading && store.items.length === 0" description="알림이 없습니다" />
    <ul v-else v-loading="store.loading" class="notifications__list">
      <li
        v-for="n in store.items"
        :key="n.id"
        :class="{ unread: !n.read }"
        data-test="notification-item"
        @click="open(n)"
      >
        <span>{{ n.message }}</span>
        <small>{{ new Date(n.createdAt).toLocaleString('ko-KR') }}</small>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.notifications {
  max-width: 720px;
  margin: 24px auto;
}
.notifications__bar {
  display: flex;
  align-items: center;
  gap: 12px;
}
.notifications__bar h2 {
  margin-right: auto;
}
.notifications__list {
  list-style: none;
  padding: 0;
}
.notifications__list li {
  display: flex;
  justify-content: space-between;
  padding: 12px 8px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  cursor: pointer;
}
.notifications__list li.unread {
  font-weight: 600;
}
.notifications__list small {
  color: var(--el-text-color-secondary);
}
</style>
