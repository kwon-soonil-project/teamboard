/** 환경변수 설정. 로컬 기본값은 docker-compose / backend 기본값과 맞춰 두었습니다. */
export interface CollabConfig {
  port: number
  /** 권한 확인·문서 저장을 맡는 Spring 백엔드 주소 */
  backendUrl: string
  /** Spring 내부 API(/internal/**) 호출과 Spring → collab 요청 확인에 쓰는 공유 비밀값 */
  internalSecret: string
  /** 백엔드 요청 제한 시간(ms) */
  requestTimeoutMs: number
  /**
   * true 이면 토큰 검사 없이 모든 접속을 허용하고, doc-{id} 가 아닌 이름의 문서는 저장하지 않습니다.
   * 백엔드 없이 편집기만 실험할 때 쓰세요. 운영에서는 절대 켜지 마세요.
   */
  devAllowAll: boolean
}

export function loadConfig(env: NodeJS.ProcessEnv = process.env): CollabConfig {
  return {
    port: Number(env.COLLAB_PORT ?? 1234),
    backendUrl: env.BACKEND_URL ?? 'http://localhost:8080',
    internalSecret: env.COLLAB_INTERNAL_SECRET ?? 'local-dev-secret',
    requestTimeoutMs: Number(env.COLLAB_BACKEND_TIMEOUT_MS ?? 5_000),
    devAllowAll: env.COLLAB_DEV_ALLOW_ALL === 'true',
  }
}
