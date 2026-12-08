<script setup lang="ts">
/** 로그인·회원가입·초대 수락 화면의 틀. 가운데 카드 하나만 둡니다. */
</script>

<template>
  <div class="auth-layout">
    <RouterLink to="/" class="auth-layout__logo">TeamBoard</RouterLink>
    <el-card class="auth-layout__card" shadow="never">
      <slot />
    </el-card>
  </div>
</template>

<style scoped>
.auth-layout {
  min-height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--tb-space-6);
  padding: var(--tb-space-6);
  box-sizing: border-box;
}
.auth-layout__logo {
  font-size: 24px;
  font-weight: 700;
  color: var(--el-color-primary);
  text-decoration: none;
}
.auth-layout__card {
  width: 100%;
  max-width: 400px;
  border-radius: var(--tb-radius);
}
</style>
