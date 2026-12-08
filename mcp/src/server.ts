import { McpServer } from '@modelcontextprotocol/sdk/server/mcp.js'

import type { TeamBoardClient } from './api.ts'
import { registerTools } from './tools.ts'

export function createServer(api: TeamBoardClient): McpServer {
  const server = new McpServer(
    { name: 'teamboard', version: '0.1.0' },
    {
      instructions:
        'TeamBoard 는 팀 프로젝트의 작업·일정·회의·문서를 관리하는 사이트입니다. 당신은 이 팀의 AI 팀원입니다. '
        + '먼저 list_projects 로 들어가 있는 프로젝트를 확인하세요. 수정은 사람 팀원 화면에 실시간으로 보이고 활동 기록에 남습니다. '
        + '다른 사람이 먼저 고쳐서 실패(409)하면 다시 읽고 반영한 뒤 시도하세요.',
    },
  )
  registerTools(server, api)
  return server
}
