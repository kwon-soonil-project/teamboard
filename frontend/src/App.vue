<script setup lang="ts">
import ko from 'element-plus/es/locale/lang/ko'
import DefaultLayout from '@/layouts/DefaultLayout.vue'
</script>

<template>
  <el-config-provider :locale="ko">
    <DefaultLayout>
      <RouterView />
    </DefaultLayout>
  </el-config-provider>
</template>

<style>
html,
body,
#app {
  margin: 0;
  height: 100%;
  font-family:
    'Pretendard',
    -apple-system,
    BlinkMacSystemFont,
    'Apple SD Gothic Neo',
    'Malgun Gothic',
    sans-serif;
}
</style>
