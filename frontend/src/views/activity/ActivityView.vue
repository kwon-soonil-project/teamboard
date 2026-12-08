<script setup lang="ts">
import PageHeader from '@/components/common/PageHeader.vue'
import MemberAvatars from '@/components/common/MemberAvatars.vue'
import { activities, memberById } from '@/mocks/sample'

// 예시 데이터로 채운 화면입니다. 실시간·알림 기능에서 실제 API로 바꿉니다.
</script>

<template>
  <div>
    <PageHeader title="활동" description="누가 언제 무엇을 바꿨는지 시간순으로 봅니다." />
    <el-card shadow="never">
      <el-timeline>
        <el-timeline-item v-for="a in activities" :key="a.id" :timestamp="a.at" placement="top">
          <div class="row">
            <MemberAvatars :ids="[a.actorId]" />
            <span
              ><b>{{ memberById(a.actorId)?.name }}</b> 님이 {{ a.text }}</span
            >
          </div>
        </el-timeline-item>
      </el-timeline>
    </el-card>
  </div>
</template>

<style scoped>
.row {
  display: flex;
  align-items: center;
  gap: var(--tb-space-2);
}
</style>
