<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { errorMessage } from '@/api/http'
import SocialLoginButtons from '@/components/auth/SocialLoginButtons.vue'

// 동작 확인용 최소 화면입니다. 디자인은 화면 작업 때 다듬습니다.
const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const form = reactive({ email: '', password: '' })
const loading = ref(false)
const error = ref('')

async function submit() {
  loading.value = true
  error.value = ''
  try {
    await auth.login(form)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    await router.replace(redirect)
  } catch (e) {
    error.value = errorMessage(e, '로그인하지 못했습니다.')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth">
    <h2>로그인</h2>
    <el-form label-position="top" @submit.prevent="submit">
      <el-form-item label="이메일">
        <el-input v-model="form.email" type="email" autocomplete="email" data-test="email" />
      </el-form-item>
      <el-form-item label="비밀번호">
        <el-input
          v-model="form.password"
          type="password"
          autocomplete="current-password"
          show-password
          data-test="password"
        />
      </el-form-item>
      <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon />
      <el-button type="primary" native-type="submit" :loading="loading" class="auth__submit">
        로그인
      </el-button>
    </el-form>
    <SocialLoginButtons />
    <p>계정이 없나요? <RouterLink :to="{ name: 'signup' }">회원가입</RouterLink></p>
  </div>
</template>

<style scoped>
.auth h2 {
  margin: 0 0 var(--tb-space-4);
  text-align: center;
}
.auth__submit {
  width: 100%;
  margin-top: 16px;
}
</style>
