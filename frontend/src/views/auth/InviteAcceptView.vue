<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useWorkspaceStore } from '@/stores/workspace'
import { invitationsApi, type InvitationPreview } from '@/api/teams'
import { errorMessage } from '@/api/http'

// 동작 확인용 최소 화면입니다. 디자인은 화면 작업 때 다듬습니다.
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const workspace = useWorkspaceStore()

const token = String(route.params.token)
const preview = ref<InvitationPreview | null>(null)
const error = ref('')
const loading = ref(false)

onMounted(async () => {
  if (!auth.isLoggedIn) return
  try {
    preview.value = await invitationsApi.preview(token)
  } catch (e) {
    error.value = errorMessage(e, '초대를 찾을 수 없습니다.')
  }
})

async function accept() {
  loading.value = true
  error.value = ''
  try {
    const res = await invitationsApi.accept(token)
    await workspace.loadTeams()
    await router.replace(`/teams/${res.teamId}`)
  } catch (e) {
    error.value = errorMessage(e, '초대를 수락하지 못했습니다.')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <h2 class="auth-title">팀 초대</h2>

  <template v-if="!auth.isLoggedIn">
    <p class="invite__text">초대를 수락하려면 먼저 로그인해 주세요.</p>
    <el-button type="primary" class="invite__btn" @click="router.push({ name: 'login', query: { redirect: route.fullPath } })">
      로그인
    </el-button>
    <el-button class="invite__btn" @click="router.push({ name: 'signup', query: { redirect: route.fullPath } })">
      회원가입
    </el-button>
  </template>

  <template v-else-if="preview">
    <p class="invite__text">
      <strong>{{ preview.teamName }}</strong> 팀에
      <span v-if="preview.inviterName">{{ preview.inviterName }}님이 </span>초대했어요. ({{ preview.role }})
    </p>
    <el-button v-if="preview.alreadyMember" type="primary" class="invite__btn" @click="router.push(`/teams/${preview.teamId}`)">
      이미 팀원이에요. 팀으로 가기
    </el-button>
    <el-button v-else-if="preview.usable" type="primary" class="invite__btn" :loading="loading" data-test="accept" @click="accept">
      수락
    </el-button>
    <el-alert v-else type="warning" :closable="false" title="만료되었거나 더 이상 쓸 수 없는 초대예요." />
  </template>

  <el-alert v-if="error" type="error" :closable="false" :title="error" class="invite__error" />
</template>

<style scoped>
.auth-title {
  font-size: var(--tb-font-page-title);
  text-align: center;
}
.invite__text {
  text-align: center;
  margin: var(--tb-space-4) 0;
}
.invite__btn {
  width: 100%;
  margin: 0 0 8px;
}
.invite__error {
  margin-top: var(--tb-space-4);
}
</style>
