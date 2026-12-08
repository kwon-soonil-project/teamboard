<script setup lang="ts">
import { useNotificationStore } from '@/stores/notifications'

/** 로그인 후 브라우저 알림을 아직 허용·거절하지 않았을 때 한 번 보이는 안내 (최소 모양). */
const store = useNotificationStore()

async function allow() {
  await store.requestBrowserPermission()
  store.dismissPermissionPrompt()
}
</script>

<template>
  <el-alert
    v-if="store.showPermissionPrompt"
    type="info"
    :closable="false"
    show-icon
    class="permission-prompt"
    data-test="notification-permission-prompt"
  >
    <template #title>
      브라우저 알림을 켜면 탭을 닫아 두어도 작업 배정, 회의 30분 전, 마감 하루 전 알림을 받을 수
      있어요.
    </template>
    <el-button size="small" type="primary" data-test="allow" @click="allow">알림 켜기</el-button>
    <el-button size="small" text data-test="later" @click="store.dismissPermissionPrompt()">
      나중에
    </el-button>
  </el-alert>
</template>

<style scoped>
.permission-prompt {
  border-radius: 0;
}
</style>
