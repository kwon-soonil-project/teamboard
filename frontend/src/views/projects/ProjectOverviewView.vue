<script setup lang="ts">
import { computed } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import MemberAvatars from '@/components/common/MemberAvatars.vue'
import { activities, memberById, milestones, statusLabels, tasks, TODAY } from '@/mocks/sample'

// 예시 데이터로 채운 화면입니다. 팀·프로젝트 기능에서 실제 API(/dashboard)로 바꿉니다.
const stats = computed(() => [
  { label: '전체 작업', value: tasks.length },
  { label: '진행 중', value: tasks.filter((t) => t.status === 'IN_PROGRESS').length },
  { label: '검토', value: tasks.filter((t) => t.status === 'REVIEW').length },
  { label: '완료', value: tasks.filter((t) => t.status === 'DONE').length },
])

const milestoneProgress = computed(() =>
  milestones.map((m) => {
    const mine = tasks.filter((t) => t.milestoneId === m.id)
    const done = mine.filter((t) => t.status === 'DONE').length
    return {
      ...m,
      done,
      total: mine.length,
      percent: mine.length ? Math.round((done / mine.length) * 100) : 0,
    }
  }),
)

const upcoming = computed(() =>
  tasks
    .filter((t) => t.status !== 'DONE' && t.dueDate >= TODAY)
    .sort((a, b) => a.dueDate.localeCompare(b.dueDate))
    .slice(0, 5),
)

const daysLeft = (date: string) => Math.round((Date.parse(date) - Date.parse(TODAY)) / 86_400_000)
const dday = (date: string) => (daysLeft(date) === 0 ? 'D-DAY' : `D-${daysLeft(date)}`)
</script>

<template>
  <div>
    <PageHeader title="개요" description="스마트 출석 앱 · 2026-11-24 ~ 2027-01-23" />

    <div class="stats">
      <el-card v-for="s in stats" :key="s.label" shadow="never" class="stats__item">
        <div class="stats__label">{{ s.label }}</div>
        <div class="stats__value">{{ s.value }}</div>
      </el-card>
    </div>

    <div class="grid">
      <el-card shadow="never">
        <template #header>마일스톤 진행률</template>
        <div v-for="m in milestoneProgress" :key="m.id" class="milestone">
          <div class="milestone__head">
            <span>{{ m.name }}</span>
            <span class="muted">{{ m.done }}/{{ m.total }} · {{ m.dueDate.slice(5) }} 마감</span>
          </div>
          <el-progress :percentage="m.percent" :stroke-width="8" />
        </div>
      </el-card>

      <el-card shadow="never">
        <template #header>다가오는 마감</template>
        <ul class="list">
          <li v-for="t in upcoming" :key="t.id" class="list__row">
            <el-tag
              size="small"
              :type="daysLeft(t.dueDate) <= 3 ? 'danger' : 'info'"
              effect="plain"
            >
              {{ dday(t.dueDate) }}
            </el-tag>
            <span class="list__title">{{ t.title }}</span>
            <span class="muted">{{ statusLabels[t.status] }}</span>
            <MemberAvatars :ids="t.assigneeIds" :size="22" />
          </li>
        </ul>
      </el-card>
    </div>

    <el-card shadow="never" class="activity">
      <template #header>최근 활동</template>
      <ul class="list">
        <li v-for="a in activities" :key="a.id" class="list__row">
          <MemberAvatars :ids="[a.actorId]" :size="22" />
          <span class="list__title"
            ><b>{{ memberById(a.actorId)?.name }}</b> 님이 {{ a.text }}</span
          >
          <span class="muted">{{ a.at.slice(5) }}</span>
        </li>
      </ul>
    </el-card>
  </div>
</template>

<style scoped>
.stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: var(--tb-space-4);
  margin-bottom: var(--tb-space-4);
}
.stats__label {
  color: var(--el-text-color-secondary);
}
.stats__value {
  margin-top: var(--tb-space-2);
  font-size: 28px;
  font-weight: 700;
}
.grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--tb-space-4);
}
.milestone + .milestone {
  margin-top: var(--tb-space-4);
}
.milestone__head {
  display: flex;
  justify-content: space-between;
  margin-bottom: var(--tb-space-1);
}
.list {
  margin: 0;
  padding: 0;
  list-style: none;
}
.list__row {
  display: flex;
  align-items: center;
  gap: var(--tb-space-3);
  padding: var(--tb-space-2) 0;
}
.list__row + .list__row {
  border-top: 1px solid var(--el-border-color-lighter);
}
.list__title {
  flex: 1;
  min-width: 0;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: var(--tb-font-caption);
}
.activity {
  margin-top: var(--tb-space-4);
}
</style>
