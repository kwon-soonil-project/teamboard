import { Server } from '@hocuspocus/server'
import type { CollabConfig } from './config.ts'

/**
 * 문서 공동 편집 동기화 서버.
 *
 * 역할 분담 (설계 문서 기준)
 * - 이 서버: Yjs 문서 동기화와 접속자 표시(awareness)만 맡습니다.
 * - Spring: 접속 권한 확인과 문서 저장(Yjs 상태 + Markdown 스냅샷)을 맡습니다.
 *
 * 문서 이름 규칙(예정): `document:{documentId}`
 */
export function createCollabServer(config: CollabConfig) {
  const server = new Server({
    name: 'teamboard-collab',
    port: config.port,
    quiet: true,
    // 마지막 편집 후 2초, 최대 10초마다 저장 훅을 부릅니다.
    debounce: 2_000,
    maxDebounce: 10_000,

    async onRequest({ request, response, instance }) {
      const url = new URL(request.url ?? '/', 'http://localhost')
      if (url.pathname === '/health') {
        response.writeHead(200, { 'Content-Type': 'application/json' })
        response.end(
          JSON.stringify({
            status: 'UP',
            service: 'teamboard-collab',
            documents: instance.getDocumentsCount(),
            connections: instance.getConnectionsCount(),
          }),
        )
        // 응답을 직접 보냈으니 기본 처리를 멈춥니다.
        return Promise.reject()
      }
    },

    async onAuthenticate({ token, documentName }) {
      if (config.devAllowAll) {
        return { userId: 'dev', documentName }
      }
      // TODO(로그인 기능): JWT(token)와 documentName 으로 Spring 에 권한을 물어봅니다.
      //   POST {backendUrl}/internal/collab/authorize  (X-Internal-Secret 헤더)
      //   → 읽기 전용(VIEWER)이면 connectionConfig.readOnly = true
      void token
      throw new Error('인증이 아직 구현되지 않았습니다.')
    },

    async onLoadDocument() {
      // TODO(문서 기능): Spring 에서 저장된 Yjs 상태를 불러와 document 에 적용합니다.
    },

    async onStoreDocument() {
      // TODO(문서 기능): Yjs 상태와 Markdown 스냅샷을 Spring 내부 API로 저장합니다.
    },
  })

  return server
}
