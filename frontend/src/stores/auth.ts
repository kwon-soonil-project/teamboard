import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'
import type { LoginPayload, SignupPayload, TokenResponse, User } from '@/api/auth'
import { startRealtime, stopRealtime } from '@/realtime/session'

/**
 * 로그인 상태.
 * 액세스 토큰은 메모리에만 두고(새로고침하면 사라짐), 리프레시 토큰은 서버가 HttpOnly 쿠키로 관리합니다.
 * 새로고침 후에는 restore() 가 쿠키로 액세스 토큰을 다시 받아 옵니다. (라우터 가드에서 호출)
 *
 * 다른 화면에서는 `const auth = useAuthStore()` 후 auth.user, auth.isLoggedIn 을 쓰면 됩니다.
 */
export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref<string | null>(null)
  const user = ref<User | null>(null)
  const isLoggedIn = computed(() => accessToken.value !== null)

  let restored = false
  let refreshing: Promise<boolean> | null = null

  function apply(res: TokenResponse) {
    accessToken.value = res.accessToken
    user.value = res.user
    startRealtime() // 이미 연결돼 있으면 아무것도 하지 않습니다.
  }

  function clear() {
    accessToken.value = null
    user.value = null
    void stopRealtime()
  }

  async function login(payload: LoginPayload) {
    apply(await authApi.login(payload))
  }

  async function signup(payload: SignupPayload) {
    apply(await authApi.signup(payload))
  }

  async function logout() {
    try {
      await authApi.logout()
    } finally {
      clear()
    }
  }

  /** 리프레시 토큰으로 액세스 토큰 갱신. 동시에 여러 번 불려도 요청은 한 번만 보냅니다. */
  function refresh(): Promise<boolean> {
    refreshing ??= authApi
      .refresh()
      .then((res) => {
        apply(res)
        return true
      })
      .catch(() => false)
      .finally(() => {
        refreshing = null
      })
    return refreshing
  }

  /** 앱 첫 진입 때 한 번만 쿠키로 로그인 상태를 되살립니다. */
  async function restore() {
    if (restored || isLoggedIn.value) return
    restored = true
    await refresh()
  }

  return { accessToken, user, isLoggedIn, login, signup, logout, refresh, restore, clear }
})
