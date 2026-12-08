import { describe, it, expect, vi, beforeEach } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import type { TokenResponse } from '@/api/auth'

const { token } = vi.hoisted(() => ({
  token: {
    accessToken: 'access-1',
    tokenType: 'Bearer',
    expiresIn: 1800,
    user: { id: 1, email: 'a@example.com', name: '홍길동', profileImageUrl: null, accountType: 'HUMAN' },
  } satisfies TokenResponse,
}))

vi.mock('@/api/auth', () => ({
  login: vi.fn<() => Promise<TokenResponse>>().mockResolvedValue(token),
  signup: vi.fn<() => Promise<TokenResponse>>(),
  refresh: vi
    .fn<() => Promise<TokenResponse>>()
    .mockResolvedValue({ ...token, accessToken: 'access-2' }),
  logout: vi.fn<() => Promise<void>>().mockResolvedValue(undefined),
  fetchMe: vi.fn<() => Promise<unknown>>(),
}))

import * as authApi from '@/api/auth'
import { useAuthStore } from '@/stores/auth'

describe('auth store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('로그인하면 토큰과 사용자를 저장하고, 로그아웃하면 지운다', async () => {
    const auth = useAuthStore()
    await auth.login({ email: 'a@example.com', password: 'password1' })
    expect(auth.isLoggedIn).toBe(true)
    expect(auth.user?.name).toBe('홍길동')

    await auth.logout()
    expect(auth.isLoggedIn).toBe(false)
    expect(auth.user).toBeNull()
  })

  it('동시에 여러 번 갱신해도 요청은 한 번만 보낸다', async () => {
    const auth = useAuthStore()
    const results = await Promise.all([auth.refresh(), auth.refresh(), auth.refresh()])
    expect(results).toEqual([true, true, true])
    expect(authApi.refresh).toHaveBeenCalledTimes(1)
    expect(auth.accessToken).toBe('access-2')
  })
})
