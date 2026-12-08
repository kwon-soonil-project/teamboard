<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import ActivityList from '@/components/activity/ActivityList.vue'
import {
  fetchProjectActivities,
  mergeActivity,
  type Activity,
  type ActivityTargetType,
} from '@/api/activities'
import { useProjectSocket } from '@/realtime/useProjectSocket'

const route = useRoute()
const projectId = computed(() => Number(route.params.projectId))

const FILTERS: { label: string; value: ActivityTargetType | '' }[] = [
  { label: '전체', value: '' },
  { label: '작업', value: 'TASK' },
  { label: '문서', value: 'DOCUMENT' },
  { label: '회의', value: 'MEETING' },
  { label: '마일스톤', value: 'MILESTONE' },
  { label: '멤버', value: 'MEMBER' },
  { label: '프로젝트', value: 'PROJECT' },
]
const PAGE_SIZE = 30

const items = ref<Activity[]>([])
const nextCursor = ref<number | null>(null)
const filter = ref<ActivityTargetType | ''>('')
const loading = ref(false)
const loadingMore = ref(false)
const error = ref<string | null>(null)

async function load() {
  if (!Number.isFinite(projectId.value)) return
  loading.value = true
  error.value = null
  try {
    const page = await fetchProjectActivities(projectId.value, {
      size: PAGE_SIZE,
      targetType: filter.value || undefined,
    })
    items.value = page.items
    nextCursor.value = page.nextCursor
  } catch {
    error.value = '활동 기록을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

async function loadMore() {
  if (nextCursor.value == null) return
  loadingMore.value = true
  try {
    const page = await fetchProjectActivities(projectId.value, {
      size: PAGE_SIZE,
      before: nextCursor.value,
      targetType: filter.value || undefined,
    })
    const seen = new Set(items.value.map((a) => a.id))
    items.value = [...items.value, ...page.items.filter((a) => !seen.has(a.id))]
    nextCursor.value = page.nextCursor
  } finally {
    loadingMore.value = false
  }
}

watch([projectId, filter], load, { immediate: true })

const socket = useProjectSocket(projectId)
socket.on<Activity>('ACTIVITY_CREATED', (e) => {
  const a = e.payload
  if (!a || (filter.value && a.targetType !== filter.value)) {
    // 걸러진 종류여도 합쳐진 이전 줄은 빼 둡니다.
    if (a?.replacedId) items.value = items.value.filter((x) => x.id !== a.replacedId)
    return
  }
  items.value = mergeActivity(items.value, a)
})
socket.onReconnect(load)
</script>

<template>
  <div>
    <PageHeader title="활동" description="누가 언제 무엇을 바꿨는지 시간순" />
    <el-card shadow="never">
      <el-radio-group v-model="filter" size="small" class="activity-filter">
        <el-radio-button v-for="f in FILTERS" :key="f.value" :value="f.value">{{ f.label }}</el-radio-button>
      </el-radio-group>

      <div v-loading="loading">
        <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
          <el-button link type="primary" @click="load">다시 시도</el-button>
        </el-alert>
        <el-empty v-else-if="!loading && items.length === 0" description="아직 활동이 없어요" />
        <ActivityList v-else :items="items" />
      </div>

      <div v-if="nextCursor != null" class="activity-more">
        <el-button :loading="loadingMore" @click="loadMore">더 보기</el-button>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.activity-filter {
  margin-bottom: var(--tb-space-4);
}
.activity-more {
  display: flex;
  justify-content: center;
  margin-top: var(--tb-space-4);
}
</style>
