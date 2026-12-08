import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { useAuthStore } from '@/stores/auth'
import router from '@/router'

/**
 * 백엔드 REST API 클라이언트.
 * 개발 중에는 Vite 프록시가 /api 를 Spring(8080)으로 넘겨 줍니다. (vite.config.ts)
 *
 * - 요청마다 Authorization: Bearer <accessToken> 을 붙입니다.
 * - 401 이 오면 리프레시 토큰(HttpOnly 쿠키)으로 한 번 갱신하고 원래 요청을 다시 보냅니다.
 *   갱신도 실패하면 로그아웃 상태로 바꾸고 로그인 화면으로 보냅니다.
 */
export const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '',
  timeout: 10_000,
  withCredentials: true,
})

/** 공통 에러 응답 형식 { code, message, details } */
export interface ApiErrorBody {
  code: string
  message: string
  details?: Record<string, unknown>
}

/** 에러에서 사용자에게 보여 줄 메시지를 꺼냅니다. */
export function errorMessage(err: unknown, fallback = '요청을 처리하지 못했습니다.'): string {
  if (axios.isAxiosError<ApiErrorBody>(err)) {
    return err.response?.data?.message ?? fallback
  }
  return fallback
}

type RetryConfig = InternalAxiosRequestConfig & { _retried?: boolean }

/** 인증 API 자체는 401 재시도 대상에서 뺍니다. */
const NO_RETRY = [
  '/api/v1/auth/login',
  '/api/v1/auth/signup',
  '/api/v1/auth/refresh',
  '/api/v1/auth/logout',
]

http.interceptors.request.use((config) => {
  const token = useAuthStore().accessToken
  if (token && !config.headers.Authorization) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (res) => res,
  async (error: AxiosError) => {
    const config = error.config as RetryConfig | undefined
    if (
      error.response?.status !== 401 ||
      !config ||
      config._retried ||
      NO_RETRY.some((p) => config.url?.startsWith(p))
    ) {
      throw error
    }
    config._retried = true
    const auth = useAuthStore()
    const ok = await auth.refresh()
    if (!ok) {
      auth.clear()
      const current = router.currentRoute.value
      if (!current.meta.public) {
        await router.push({ name: 'login', query: { redirect: current.fullPath } })
      }
      throw error
    }
    config.headers.Authorization = `Bearer ${auth.accessToken}`
    return http(config)
  },
)
