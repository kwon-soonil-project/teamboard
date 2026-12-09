<script setup lang="ts">
import { computed } from 'vue'

/**
 * 소셜 로그인 버튼 자리. 1차는 이메일 로그인만이라 기본은 '준비 중'으로 막혀 있습니다.
 * 백엔드에 OAuth2 로그인(spring-security oauth2-client, /oauth2/authorization/{id})을 붙이면
 * VITE_SOCIAL_PROVIDERS 에 켠 것만 적으면 버튼이 살아납니다.
 */
const props = defineProps<{ enabled?: string }>()

interface Provider {
  id: 'google' | 'kakao' | 'naver' | 'github'
  label: string
  mark: string
}
const PROVIDERS: Provider[] = [
  { id: 'google', label: 'Google로 계속하기', mark: 'G' },
  { id: 'kakao', label: '카카오로 계속하기', mark: 'K' },
  { id: 'naver', label: '네이버로 계속하기', mark: 'N' },
  { id: 'github', label: 'GitHub로 계속하기', mark: 'GH' },
]

const enabledIds = computed(
  () =>
    new Set(
      (props.enabled ?? import.meta.env.VITE_SOCIAL_PROVIDERS ?? '')
        .split(',')
        .map((s) => s.trim().toLowerCase())
        .filter(Boolean),
    ),
)

function href(p: Provider) {
  return `${import.meta.env.VITE_API_BASE_URL ?? ''}/oauth2/authorization/${p.id}`
}
</script>

<template>
  <div class="social">
    <el-divider>또는</el-divider>
    <div class="social__buttons">
      <template v-for="p in PROVIDERS" :key="p.id">
        <a
          v-if="enabledIds.has(p.id)"
          :href="href(p)"
          class="social__btn"
          :class="`social__btn--${p.id}`"
          :data-test="`social-${p.id}`"
        >
          <span class="social__mark">{{ p.mark }}</span>{{ p.label }}
        </a>
        <el-tooltip v-else content="준비 중이에요" placement="top">
          <span
            class="social__btn social__btn--disabled"
            :class="`social__btn--${p.id}`"
            aria-disabled="true"
            :data-test="`social-${p.id}`"
          >
            <span class="social__mark">{{ p.mark }}</span>{{ p.label }}
          </span>
        </el-tooltip>
      </template>
    </div>
  </div>
</template>

<style scoped>
.social__buttons {
  display: grid;
  gap: 8px;
}
.social__btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 40px;
  border-radius: 6px;
  border: 1px solid var(--el-border-color);
  color: var(--el-text-color-primary);
  background: #fff;
  text-decoration: none;
  font-size: 14px;
}
.social__btn--kakao {
  background: #fee500;
  border-color: #fee500;
  color: #191919;
}
.social__btn--naver {
  background: #03c75a;
  border-color: #03c75a;
  color: #fff;
}
.social__btn--github {
  background: #24292f;
  border-color: #24292f;
  color: #fff;
}
.social__btn--disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
.social__mark {
  font-weight: 700;
  min-width: 20px;
  text-align: center;
}
</style>
