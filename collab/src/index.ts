import { loadConfig } from './config.ts'
import { createCollabServer } from './server.ts'

const config = loadConfig()
const server = createCollabServer(config)

await server.listen()
console.log(`[collab] ws://localhost:${config.port} 에서 대기 중 (헬스 체크: http://localhost:${config.port}/health)`)
if (config.devAllowAll) {
  console.warn('[collab] COLLAB_DEV_ALLOW_ALL=true: 인증 없이 모든 접속을 허용합니다. 로컬에서만 쓰세요.')
}
