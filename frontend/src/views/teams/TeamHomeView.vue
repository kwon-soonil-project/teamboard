<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/common/PageHeader.vue'
import { useWorkspaceStore } from '@/stores/workspace'
import { projectsApi, projectRoleLabel, projectStatusLabel } from '@/api/projects'
import { errorMessage } from '@/api/http'

// 동작 확인용 최소 화면입니다. 디자인은 화면 작업 때 다듬습니다.
const route = useRoute()
const router = useRouter()
const workspace = useWorkspaceStore()

const teamId = computed(() => Number(route.params.teamId))
const team = computed(() => workspace.teams.find((t) => t.id === teamId.value) ?? null)
const canCreate = computed(() => team.value?.myRole === 'OWNER' || team.value?.myRole === 'ADMIN')
const loadError = ref('')

const dialog = ref(false)
const form = reactive({ name: '', description: '', period: null as [string, string] | null })

async function load() {
  loadError.value = ''
  try {
    if (!workspace.teams.length) await workspace.loadTeams()
    await workspace.loadProjects(teamId.value)
  } catch (e) {
    loadError.value = errorMessage(e, '팀을 불러오지 못했습니다.')
  }
}

async function createProject() {
  try {
    const p = await projectsApi.create(teamId.value, {
      name: form.name,
      description: form.description || undefined,
      startDate: form.period?.[0] ?? null,
      endDate: form.period?.[1] ?? null,
    })
    dialog.value = false
    await workspace.loadProjects(teamId.value)
    await router.push(`/projects/${p.id}`)
  } catch (e) {
    ElMessage.error(errorMessage(e))
  }
}

watch(teamId, load, { immediate: true })
</script>

<template>
  <div class="page-container">
    <el-result v-if="loadError" icon="warning" :title="loadError" />
    <template v-else>
      <PageHeader :title="team?.name ?? '팀'" :description="team?.description ?? undefined">
        <template #actions>
          <el-button @click="router.push(`/teams/${teamId}/settings`)">팀 설정</el-button>
          <el-button v-if="canCreate" type="primary" data-test="new-project" @click="dialog = true">
            새 프로젝트
          </el-button>
        </template>
      </PageHeader>

      <div v-if="workspace.projectsOfCurrentTeam.length" class="team-home__grid">
        <el-card
          v-for="p in workspace.projectsOfCurrentTeam"
          :key="p.id"
          shadow="hover"
          class="team-home__card"
          @click="router.push(`/projects/${p.id}`)"
        >
          <div class="team-home__name">{{ p.name }}</div>
          <el-tag size="small">{{ projectStatusLabel[p.status] }}</el-tag>
          <el-tag size="small" type="info">{{ projectRoleLabel[p.myRole] }}</el-tag>
          <div v-if="p.startDate || p.endDate" class="team-home__period">
            {{ p.startDate ?? '' }} ~ {{ p.endDate ?? '' }}
          </div>
        </el-card>
      </div>
      <el-empty v-else description="내가 멤버인 프로젝트가 없어요" />
    </template>

    <el-dialog v-model="dialog" title="새 프로젝트" width="480px">
      <el-form label-position="top" @submit.prevent="createProject">
        <el-form-item label="이름" required>
          <el-input v-model="form.name" maxlength="100" />
        </el-form-item>
        <el-form-item label="설명">
          <el-input v-model="form.description" type="textarea" maxlength="2000" />
        </el-form-item>
        <el-form-item label="기간">
          <el-date-picker v-model="form.period" type="daterange" value-format="YYYY-MM-DD" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">취소</el-button>
        <el-button type="primary" :disabled="!form.name.trim()" @click="createProject">만들기</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.team-home__grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: var(--tb-space-4);
}
.team-home__card {
  cursor: pointer;
}
.team-home__card :deep(.el-tag) {
  margin-right: 4px;
}
.team-home__name {
  font-weight: 600;
  margin-bottom: 8px;
}
.team-home__period {
  margin-top: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
