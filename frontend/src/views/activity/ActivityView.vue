<script setup lang="ts">
import PageHeader from '@/components/common/PageHeader.vue'

// 활동 기록(누가 언제 무엇을 바꿨는지)은 백엔드에 저장하는 기능이 아직 없습니다.
// 예시 데이터를 실제 기록처럼 보여 주지 않도록, 기능이 붙기 전까지는 안내만 띄웁니다.
</script>

<template>
  <div>
    <PageHeader title="활동" description="누가 언제 무엇을 바꿨는지 시간순" />
    <el-card shadow="never">
      <el-empty description="활동 기록은 아직 준비 중이에요" />
    </el-card>
  </div>
</template>
