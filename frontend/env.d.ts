/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** REST API 주소. 비우면 같은 출처(개발 중에는 Vite 프록시)를 씁니다. */
  readonly VITE_API_BASE_URL?: string
  /** collab(Hocuspocus) HTTP 주소. 비우면 /collab 프록시를 씁니다. */
  readonly VITE_COLLAB_HTTP_URL?: string
  /** STOMP WebSocket 주소. 비우면 같은 출처의 /ws 를 씁니다. */
  readonly VITE_WS_URL?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
