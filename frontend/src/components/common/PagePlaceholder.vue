<script setup lang="ts">
import PageHeader from './PageHeader.vue'

/** 아직 만들지 않은 화면 자리. 기능을 만들면 이 컴포넌트를 지우고 실제 화면으로 바꿔 주세요. */
defineProps<{ title: string; description?: string; owner?: string }>()
</script>

<template>
  <div>
    <PageHeader :title="title" :description="description" />
    <el-empty :description="owner ? `${owner}에서 만들 화면입니다` : '준비 중인 화면입니다'" />
  </div>
</template>
