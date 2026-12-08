<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import axios from 'axios'
import { useAuthStore } from '@/stores/auth'
import { errorMessage, type ApiErrorBody } from '@/api/http'

// 동작 확인용 최소 화면입니다. 디자인은 화면 작업 때 다듬습니다.
const auth = useAuthStore()
const router = useRouter()

const form = reactive({ email: '', password: '', name: '' })
const loading = ref(false)
const error = ref('')
const fieldErrors = ref<Record<string, string>>({})

async function submit() {
  loading.value = true
  error.value = ''
  fieldErrors.value = {}
  try {
    await auth.signup(form)
    await router.replace('/')
  } catch (e) {
    if (axios.isAxiosError<ApiErrorBody>(e)) {
      fieldErrors.value = (e.response?.data?.details?.fields as Record<string, string>) ?? {}
    }
    error.value = errorMessage(e, '가입하지 못했습니다.')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth">
    <h2>회원가입</h2>
    <el-form label-position="top" @submit.prevent="submit">
      <el-form-item label="이름" :error="fieldErrors.name">
        <el-input v-model="form.name" autocomplete="name" />
      </el-form-item>
      <el-form-item label="이메일" :error="fieldErrors.email">
        <el-input v-model="form.email" type="email" autocomplete="email" />
      </el-form-item>
      <el-form-item label="비밀번호 (영문·숫자 포함 8자 이상)" :error="fieldErrors.password">
        <el-input
          v-model="form.password"
          type="password"
          autocomplete="new-password"
          show-password
        />
      </el-form-item>
      <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon />
      <el-button type="primary" native-type="submit" :loading="loading" class="auth__submit">
        가입하기
      </el-button>
    </el-form>
    <p>이미 계정이 있나요? <RouterLink :to="{ name: 'login' }">로그인</RouterLink></p>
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
