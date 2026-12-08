<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/common/PageHeader.vue'
import { useWorkspaceStore } from '@/stores/workspace'
import { projectsApi, type TrashedProject } from '@/api/projects'
import { errorMessage } from '@/api/http'

// 동작 확인용 최소 화면입니다. 디자인은 화면 작업 때 다듬습니다.
const route = useRoute()
const router = useRouter()
const workspace = useWorkspaceStore()

const teamId = computed(() => Number(route.params.teamId))
const items = ref<TrashedProject[]>([])
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    items.value = await projectsApi.trash(teamId.value)
  } catch (e) {
    ElMessage.error(errorMessage(e))
  } finally {
    loading.value = false
  }
}

async function restore(p: TrashedProject) {
  try {
    await projectsApi.restore(p.id)
    await workspace.loadProjects(teamId.value)
    ElMessage.success(`'${p.name}' 프로젝트를 복구했어요`)
    await load()
  } catch (e) {
    ElMessage.error(errorMessage(e))
  }
}

async function purge(p: TrashedProject) {
  try {
    const { value } = await ElMessageBox.prompt(
      `영구 삭제하면 문서·작업·회의·첨부가 모두 사라지고 되돌릴 수 없어요. 확인하려면 프로젝트 이름 '${p.name}'을(를) 똑같이 입력해 주세요.`,
      '영구 삭제',
      {
        confirmButtonText: '영구 삭제',
        confirmButtonClass: 'el-button--danger',
        inputPlaceholder: p.name,
        inputValidator: (v: string) => v.trim() === p.name || '프로젝트 이름이 일치하지 않아요',
      },
    )
    await projectsApi.purge(p.id, value)
    ElMessage.success('영구 삭제했어요')
    await load()
  } catch (e) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error(errorMessage(e))
  }
}

function fmt(v: string) {
  return v.slice(0, 16).replace('T', ' ')
}

watch(teamId, load, { immediate: true })
</script>

<template>
  <div class="page-container">
    <PageHeader
      title="휴지통"
      description="삭제한 프로젝트는 30일 동안 여기 있다가 자동으로 영구 삭제돼요. 내가 관리자인 프로젝트만 보여요(팀 OWNER는 전부)."
    >
      <template #actions>
        <el-button @click="router.push(`/teams/${teamId}`)">팀 홈</el-button>
      </template>
    </PageHeader>

    <el-table
      v-loading="loading"
      :data="items"
      empty-text="휴지통이 비어 있어요"
      data-test="trash-table"
    >
      <el-table-column prop="name" label="프로젝트" />
      <el-table-column label="삭제한 사람" width="140">
        <template #default="{ row }">{{ (row as TrashedProject).deletedByName ?? '-' }}</template>
      </el-table-column>
      <el-table-column label="삭제한 때" width="160">
        <template #default="{ row }">{{ fmt((row as TrashedProject).deletedAt) }}</template>
      </el-table-column>
      <el-table-column label="자동 영구 삭제" width="160">
        <template #default="{ row }">{{ fmt((row as TrashedProject).purgeAt) }}</template>
      </el-table-column>
      <el-table-column width="190">
        <template #default="{ row }">
          <el-button size="small" data-test="restore" @click="restore(row as TrashedProject)"
            >복구</el-button
          >
          <el-button
            size="small"
            type="danger"
            plain
            data-test="purge"
            @click="purge(row as TrashedProject)"
          >
            영구 삭제
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>
