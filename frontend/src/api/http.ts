import axios from 'axios'

/**
 * 백엔드 REST API 클라이언트.
 * 개발 중에는 Vite 프록시가 /api 를 Spring(8080)으로 넘겨 줍니다. (vite.config.ts)
 * JWT 헤더 주입·401 처리는 로그인 기능을 만들 때 인터셉터로 추가합니다.
 */
export const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '',
  timeout: 10_000,
})
