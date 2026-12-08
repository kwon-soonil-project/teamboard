<script setup lang="ts">
// 로그인 기능에서 실제 폼으로 바꿀 자리입니다.
</script>

<template>
  <h2 class="auth-title">로그인</h2>
  <el-empty description="로그인 기능에서 만들 화면입니다" :image-size="80" />
  <p class="auth-foot">계정이 없나요? <RouterLink to="/signup">회원가입</RouterLink></p>
</template>

<style scoped>
.auth-title {
  font-size: var(--tb-font-page-title);
  text-align: center;
}
.auth-foot {
  text-align: center;
  color: var(--el-text-color-secondary);
}
</style>
