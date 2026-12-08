#!/usr/bin/env node
import { StdioServerTransport } from '@modelcontextprotocol/sdk/server/stdio.js'

import { TeamBoardClient } from './api.ts'
import { loadConfig } from './config.ts'
import { createServer } from './server.ts'

// stdout 은 MCP 프로토콜 전용이라 로그는 stderr 로만 씁니다.
try {
  const config = loadConfig()
  const server = createServer(new TeamBoardClient(config))
  await server.connect(new StdioServerTransport())
  console.error(`teamboard-mcp: ${config.baseUrl} 에 연결할 준비가 됐습니다.`)
} catch (e) {
  console.error(`teamboard-mcp: ${(e as Error).message}`)
  process.exit(1)
}
