<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import ko from 'element-plus/es/locale/lang/ko'
import AppLayout from '@/layouts/AppLayout.vue'
import AuthLayout from '@/layouts/AuthLayout.vue'

const route = useRoute()

// 라우트의 meta.layout 으로 바깥 틀을 고릅니다. 지정하지 않으면 'app'.
const layout = computed(() => (route.meta.layout === 'auth' ? AuthLayout : AppLayout))
</script>

<template>
  <el-config-provider :locale="ko">
    <component :is="layout">
      <RouterView />
    </component>
  </el-config-provider>
</template>
