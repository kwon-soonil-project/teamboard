<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import { activities, byProject } from '@/mocks/projectData'

const route = useRoute()
const list = computed(() => byProject(activities, Number(route.params.projectId)))
</script>

<template>
  <div>
    <PageHeader title="활동" description="누가 언제 무엇을 바꿨는지 시간순" />
    <el-card shadow="never">
      <el-empty v-if="!list.length" description="활동이 없습니다" />
      <el-timeline v-else>
        <el-timeline-item v-for="a in list" :key="a.id" :timestamp="a.at" placement="top">
          <el-avatar :size="22" class="activity__avatar">{{ a.actor.slice(0, 1) }}</el-avatar>
          <b>{{ a.actor }}</b> 님이 <b>{{ a.target }}</b> {{ a.action }}
        </el-timeline-item>
      </el-timeline>
    </el-card>
  </div>
</template>

<style scoped>
.activity__avatar {
  margin-right: var(--tb-space-2);
  font-size: 11px;
  vertical-align: middle;
}
</style>
