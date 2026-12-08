# TeamBoard

팀 프로젝트의 기획·개발 문서와 일정을 함께 관리하는 사이트입니다.
같은 프로젝트의 팀원은 현황을 실시간으로 함께 보고 고칠 수 있습니다.

## 저장소 구조

한 저장소에 세 앱을 두는 모노레포입니다.

| 폴더 | 역할 | 기술 |
| --- | --- | --- |
| `backend/` | REST API, 권한, 저장, 실시간 알림(STOMP) | Java 25, Spring Boot 4.2, JPA, Flyway, MySQL 8.4 |
| `frontend/` | 웹 화면 | Vue 3, Vite, TypeScript, Pinia, Vue Router, Element Plus |
| `collab/` | 문서 공동 편집 동기화 (Yjs) | Node 22.18+, Hocuspocus |
| `mcp/` | AI 에이전트용 MCP 서버 (TeamBoard API 를 도구로) | Node 22.18+, MCP TypeScript SDK |
| `docker-compose.yml` | 로컬 개발용 MySQL, MinIO(S3 호환) | Docker |

```
브라우저 ──REST /api──────────▶ backend (8080) ──▶ MySQL (3306)
   │     ──STOMP /ws──────────▶     │          ──▶ MinIO / R2 (S3 API, 9000)
   └──── Yjs WebSocket ───────▶ collab (1234) ──권한 확인·저장──▶ backend
```

## 필요한 도구

- JDK 25
- Node.js 22.18 이상 (24 LTS 권장)
- Docker (Docker Desktop 등)

## 로컬에서 실행하기

```bash
# 1) MySQL + MinIO 띄우기 (첫 실행 때 첨부파일 버킷도 만들어 집니다)
docker compose up -d

# 2) 백엔드 (http://localhost:8080)
cd backend
./gradlew bootRun

# 3) 문서 동기화 서버 (ws://localhost:1234)
cd collab
npm install
npm run dev

# 4) 프론트엔드 (http://localhost:5173)
cd frontend
npm install
npm run dev
```

http://localhost:5173 을 열면 백엔드와 문서 동기화 서버의 연결 상태가 보입니다.

> PC에 MySQL 이 이미 설치돼 3306 포트를 쓰고 있으면, `.env` 에 `MYSQL_PORT=3307` 을 넣고 `docker compose up -d` 한 뒤
> 백엔드를 `DB_PORT=3307` 로 실행하세요. (PowerShell: `$env:DB_PORT="3307"; .\gradlew.bat bootRun`)

### 헬스 체크

| 주소 | 내용 |
| --- | --- |
| http://localhost:8080/api/health | 백엔드 응답 확인 |
| http://localhost:8080/actuator/health | DB·스토리지(MinIO)까지 포함한 상세 상태 |
| http://localhost:1234/health | collab 서버 상태 |
| http://localhost:9001 | MinIO 콘솔 (teamboard / teamboard-secret) |

### 테스트

```bash
cd backend && ./gradlew test        # Docker 필요 (Testcontainers로 MySQL을 띄웁니다)
cd frontend && npm run test:unit
cd collab && npm test
```

## 설정 값

기본값은 모두 로컬 docker-compose 에 맞춰져 있어 따로 설정하지 않아도 됩니다.
바꿀 때는 환경변수로 덮어씁니다.

| 앱 | 환경변수 |
| --- | --- |
| docker-compose | `.env.example` 참고 (`.env`로 복사해 수정) |
| backend | `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `S3_ENDPOINT`, `S3_REGION`, `S3_ACCESS_KEY`, `S3_SECRET_KEY`, `S3_BUCKET`, `CORS_ALLOWED_ORIGINS`, `COLLAB_URL`, `COLLAB_INTERNAL_SECRET`(collab 과 같은 값) |
| collab | `collab/.env.example` 참고 |
| frontend | `VITE_API_BASE_URL`, `VITE_COLLAB_HTTP_URL` (개발 중에는 비워 두면 Vite 프록시 사용) |

## 참고

- MinIO 공식 Docker Hub 이미지가 더 이상 배포되지 않아, 개발용으로는 커뮤니티 포크 `pgsty/minio`를 버전 고정해 씁니다. 운영은 Cloudflare R2(S3 API 호환)를 쓰므로 코드 변경 없이 설정만 바꾸면 됩니다.
- 배포 설정은 아직 없습니다. 개발을 마친 뒤 배포 환경을 정합니다.

## 실시간 반영과 알림 (다른 기능에서 쓰는 법)

**변경 이벤트** — 서비스의 `@Transactional` 메서드 안에서 부르면 커밋된 뒤에만 `/topic/projects/{projectId}` 로 나갑니다.

```java
projectEvents.publish(projectId, ProjectEventTypes.TASK_UPDATED, task.getId(), task.getVersion(),
        actorId, TaskResponse.from(task));
```

**알림** — 알림함에 저장하고 커밋 뒤 받는 사람의 `/user/queue/notifications` 로 보냅니다. `actorId` 본인은 빠집니다.

```java
notificationService.send(new NotificationRequest(assigneeIds, NotificationType.TASK_ASSIGNED,
        projectId, "TASK", task.getId(), "'" + task.getTitle() + "' 작업에 배정되었습니다.", actorId));
```

**예약 알림** — 회의 시작 30분 전(1분마다 확인, 회차별 한 번), 작업 마감 하루 전(9~21시 매 정각 확인, 담당자에게 한 번).

**알림이 가는 길** — 사이트가 열려 있으면 STOMP 로 바로 가고(탭이 가려져 있으면 브라우저 알림), 닫혀 있으면 등록한 기기로 Web Push 가 갑니다. 어느 쪽이든 알림함에 남습니다. 알림을 눌렀을 때 열 화면은 서버의 `NotificationLinks` 가 정합니다.

**Web Push 설정** — VAPID 키를 `WEBPUSH_PUBLIC_KEY`·`WEBPUSH_PRIVATE_KEY`(base64url)로 주지 않으면 서버가 처음 한 번 만들어 DB(`web_push_vapid_keys`)에 둡니다. 운영에서는 키를 고정하고 `WEBPUSH_SUBJECT`(예: `mailto:운영자 메일`)를 설정하세요. 브라우저 푸시는 HTTPS(또는 localhost)에서만 동작합니다.

**프론트** — 프로젝트 화면에서 `useProjectSocket(projectId)` 로 이벤트(`on('TASK_UPDATED', ...)`)와 접속자(`viewers`)를 받습니다. 실시간 연결은 로그인 스토어가 로그인·로그아웃 때 알아서 켜고 끕니다.

**권한** — STOMP 연결은 로그인 JWT 로 인증하고, 프로젝트 토픽은 그 프로젝트 멤버만 구독할 수 있습니다. 프로젝트에서 빠지면 서버가 그 사람의 구독을 바로 끊습니다.
