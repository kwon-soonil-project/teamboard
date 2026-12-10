# teamboard-mcp

AI 에이전트(Claude 등)가 TeamBoard 를 팀원처럼 쓰게 해 주는 MCP 서버입니다.
TeamBoard REST API(`/api/v1`)를 에이전트 API 키로 부르고, 작업·일정·회의·문서를 도구로 내놓습니다.

> 설계: https://claude.ai/artifact/MgzA3GJrcaoUZApBYqdm1d

## 준비

1. TeamBoard 팀 설정 > AI 에이전트 에서 에이전트를 추가하고 API 키(`tb_agent_...`)를 발급합니다(팀 OWNER·ADMIN). 발급 창에서 Claude Code 연결 명령을 바로 복사할 수 있습니다.
2. 에이전트를 쓸 프로젝트에 EDITOR 또는 VIEWER 로 넣습니다.
3. `npm ci` (Node 22.18 이상, TypeScript 를 빌드 없이 바로 실행)

## Claude Code 에 붙이기

```bash
claude mcp add teamboard \
  -e TEAMBOARD_URL=http://localhost:8080 \
  -e TEAMBOARD_API_KEY=tb_agent_xxx \
  -- node /경로/teamboard/mcp/src/index.ts
```

## Claude Desktop 에 붙이기 (`claude_desktop_config.json`)

```json
{
  "mcpServers": {
    "teamboard": {
      "command": "node",
      "args": ["C:\\경로\\teamboard\\mcp\\src\\index.ts"],
      "env": { "TEAMBOARD_URL": "http://localhost:8080", "TEAMBOARD_API_KEY": "tb_agent_xxx" }
    }
  }
}
```

## 도구

| 분류 | 도구 |
|---|---|
| 기본 | whoami, list_projects, list_project_members, get_project_overview |
| 작업 | list_tasks, list_my_tasks, get_task, create_task, update_task, move_task, assign_task |
| 일정 | list_milestones, list_calendar |
| 회의 | list_meetings, get_meeting, create_meeting, respond_meeting, link_meeting_minutes |
| 문서 | list_document_categories, list_documents, read_document, create_document, update_document, append_to_document |
| 댓글 | list_comments, add_comment |
| 활동 기록 | list_activities |
| 알림 | list_notifications |

- 권한은 서버가 판단합니다. VIEWER 키로 쓰기 도구를 부르면 403 과 안내가 돌아옵니다(댓글은 VIEWER 도 쓸 수 있음).
- `version`(낙관적 잠금)이 필요한 수정은 안 주면 최신 값을 먼저 읽어 채웁니다. 409 가 나면 다시 읽고 시도하라고 안내합니다.
- 문서는 `read_document` 가 돌려준 `revision` 을 `update_document` 의 `baseRevision` 으로 넘깁니다. 그 사이 누가 고쳤으면 409 와 최신 내용이 옵니다. 고친 내용은 편집 중인 사람 화면에도 바로 반영되고 버전 기록이 남습니다.
- 회의 시각은 시간대 없는 `YYYY-MM-DDTHH:mm:ss`(서버 시간 기준)입니다.
- 원격 HTTP(Streamable HTTP) 방식은 배포 환경이 정해진 뒤 붙입니다.

## 개발

```bash
npm run type-check
npm test          # 가짜 백엔드 + 메모리 연결로 도구를 시험
```
