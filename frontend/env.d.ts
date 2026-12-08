/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** REST API 주소. 비우면 같은 출처(개발 중에는 Vite 프록시)를 씁니다. */
  readonly VITE_API_BASE_URL?: string
  /** collab(Hocuspocus) HTTP 주소. 비우면 /collab 프록시를 씁니다. */
  readonly VITE_COLLAB_HTTP_URL?: string
  /** STOMP WebSocket 주소. 비우면 같은 출처의 /ws 를 씁니다. */
  readonly VITE_WS_URL?: string
  /** 개발 전용: 로그인 연결 전 STOMP 접속 토큰 (예: dev-1, 백엔드 REALTIME_DEV_AUTH=true 필요) */
  readonly VITE_REALTIME_DEV_TOKEN?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
