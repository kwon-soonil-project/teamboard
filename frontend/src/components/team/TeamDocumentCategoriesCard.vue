<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { categoryApi, type CategoryOption } from '@/api/documents'
import { errorMessage } from '@/api/http'

// 팀 설정 > 문서 카테고리. 팀의 모든 프로젝트 문서에 쓰입니다. 동작 확인용 최소 화면입니다.
const props = defineProps<{ teamId: number; canEdit: boolean }>()

const categories = ref<CategoryOption[]>([])
const newName = ref('')

async function load() {
  categories.value = await categoryApi.listForTeam(props.teamId).catch(() => [])
}
watch(() => props.teamId, load, { immediate: true })

async function add() {
  const name = newName.value.trim()
  if (!name) return
  try {
    await categoryApi.create(props.teamId, name)
    newName.value = ''
    await load()
  } catch (e) {
    ElMessage.error(errorMessage(e))
  }
}

async function rename(c: CategoryOption) {
  const name = await ElMessageBox.prompt('새 이름', '카테고리 이름 바꾸기', {
    inputValue: c.name,
    confirmButtonText: '바꾸기',
    cancelButtonText: '취소',
  })
    .then((r) => r.value?.trim())
    .catch(() => null)
  if (!name || name === c.name) return
  try {
    await categoryApi.rename(props.teamId, c.code, name)
    await load()
  } catch (e) {
    ElMessage.error(errorMessage(e))
  }
}
</script>

<template>
  <el-card shadow="never" data-test="team-document-categories">
    <template #header>문서 카테고리</template>
    <p class="hint">팀의 모든 프로젝트 문서에 쓰는 카테고리예요. 이름을 바꿔도 문서는 그대로 그 카테고리에 남아요.</p>
    <div class="categories">
      <el-tag
        v-for="c in categories"
        :key="c.code"
        :type="c.builtIn ? 'info' : 'primary'"
        effect="plain"
        :class="{ clickable: canEdit }"
        @click="canEdit && rename(c)"
      >
        {{ c.name }}
      </el-tag>
    </div>
    <el-form v-if="canEdit" inline class="add" @submit.prevent="add">
      <el-form-item>
        <el-input v-model="newName" placeholder="새 카테고리 이름" maxlength="30" style="width: 220px" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="add">추가</el-button>
      </el-form-item>
    </el-form>
    <p v-if="canEdit" class="hint">카테고리를 누르면 이름을 바꿀 수 있어요.</p>
  </el-card>
</template>

<style scoped>
.hint {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.categories {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.clickable {
  cursor: pointer;
}
.add {
  margin-top: 12px;
}
</style>
