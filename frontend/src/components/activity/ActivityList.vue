<script setup lang="ts">
import { computed } from 'vue'
import { activityLink, type Activity } from '@/api/activities'
import { actorName, groupByDay, relativeTime } from '@/utils/activityFormat'

/**
 * 활동 목록(날짜별 묶음). 프로젝트 활동 화면과 대시보드 "최근 활동"에서 같이 씁니다.
 * showProject 를 켜면 여러 프로젝트가 섞인 목록에서 프로젝트 이름을 함께 보여 줍니다.
 */
const props = defineProps<{ items: Activity[]; showProject?: boolean; grouped?: boolean }>()

const groups = computed(() =>
  props.grouped === false ? [{ label: '', items: props.items }] : groupByDay(props.items),
)
</script>

<template>
  <div class="activity-list">
    <section v-for="g in groups" :key="g.label" class="activity-list__group">
      <h3 v-if="g.label" class="activity-list__day">{{ g.label }}</h3>
      <ul>
        <li v-for="a in g.items" :key="a.id" class="activity-item" data-test="activity-item">
          <el-avatar :size="28" class="activity-item__avatar">
            {{ actorName(a).slice(0, 1) }}
          </el-avatar>
          <div class="activity-item__body">
            <p class="activity-item__line">
              <strong>{{ actorName(a) }}</strong>
              <el-tag
                v-if="a.actor?.accountType === 'AGENT'"
                size="small"
                type="info"
                class="ai-badge"
                data-test="ai-badge"
                >AI</el-tag
              >
              님이 {{ a.summary }}
            </p>
            <p class="activity-item__target">
              <span v-if="showProject && a.projectName" class="activity-item__project">
                {{ a.projectName }} ·
              </span>
              <router-link v-if="a.targetTitle && activityLink(a)" :to="activityLink(a)!">
                {{ a.targetTitle }}
              </router-link>
              <!-- 지워진 대상만 취소선. 멤버처럼 열 화면이 없는 대상은 글자만 -->
              <span
                v-else-if="a.targetTitle"
                :class="{ 'activity-item__gone': a.action.endsWith('_DELETED') }"
                >{{ a.targetTitle }}</span
              >
            </p>
          </div>
          <time class="activity-item__time" :datetime="a.occurredAt" :title="a.occurredAt">
            {{ relativeTime(a.occurredAt) }}
          </time>
        </li>
      </ul>
    </section>
  </div>
</template>

<style scoped>
.activity-list__group + .activity-list__group {
  margin-top: var(--tb-space-4);
}
.activity-list__day {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  margin-bottom: var(--tb-space-2);
}
.activity-item {
  display: flex;
  align-items: flex-start;
  gap: var(--tb-space-3);
  padding: var(--tb-space-2) 0;
}
.activity-item + .activity-item {
  border-top: 1px solid var(--el-border-color-lighter);
}
.activity-item__avatar {
  flex: none;
}
.activity-item__body {
  flex: 1;
  min-width: 0;
}
.activity-item__line {
  margin: 0;
}
.activity-item__target {
  margin: 2px 0 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.activity-item__gone {
  text-decoration: line-through;
}
.activity-item__time {
  flex: none;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.ai-badge {
  margin: 0 2px;
}
</style>
