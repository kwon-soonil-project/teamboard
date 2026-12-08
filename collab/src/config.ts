/** 환경변수 설정. 로컬 기본값은 docker-compose / backend 기본값과 맞춰 두었습니다. */
export interface CollabConfig {
  port: number
  /** 권한 확인·문서 저장을 맡는 Spring 백엔드 주소 */
  backendUrl: string
  /** Spring 내부 API(/internal/collab/**) 호출 때 쓰는 공유 비밀값 */
  internalSecret: string
  /**
   * true 이면 토큰 검사 없이 모든 접속을 허용합니다. 로컬 실험용으로만 쓰세요.
   * 로그인·권한 API가 생기면 Spring에 확인하는 방식으로 바뀝니다.
   */
  devAllowAll: boolean
}

export function loadConfig(env: NodeJS.ProcessEnv = process.env): CollabConfig {
  return {
    port: Number(env.COLLAB_PORT ?? 1234),
    backendUrl: env.BACKEND_URL ?? 'http://localhost:8080',
    internalSecret: env.COLLAB_INTERNAL_SECRET ?? 'local-dev-secret',
    devAllowAll: env.COLLAB_DEV_ALLOW_ALL === 'true',
  }
}
