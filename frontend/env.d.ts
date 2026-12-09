/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** REST API 주소. 비우면 같은 출처(개발 중에는 Vite 프록시)를 씁니다. */
  readonly VITE_API_BASE_URL?: string
  /** collab(Hocuspocus) HTTP 주소. 비우면 /collab 프록시를 씁니다. */
  readonly VITE_COLLAB_HTTP_URL?: string
  /** STOMP WebSocket 주소. 비우면 같은 출처의 /ws 를 씁니다. */
  readonly VITE_WS_URL?: string
  /** 'true' 면 개발 서버에서 로그인 확인을 건너뜁니다. (백엔드 없이 화면 다듬기용) */
  readonly VITE_DEV_SKIP_AUTH?: string
  /** 켜 둔 소셜 로그인. 쉼표로 구분 (예: 'google,kakao'). 비우면 버튼은 '준비 중'으로 막혀 있습니다. */
  readonly VITE_SOCIAL_PROVIDERS?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
