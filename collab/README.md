# TeamBoard collab

문서 공동 편집(Tiptap + Yjs)용 동기화 서버입니다. [Hocuspocus](https://tiptap.dev/docs/hocuspocus) 기반이며,
권한 확인과 저장은 Spring 백엔드가 맡습니다.

```bash
npm install
npm run dev         # ws://localhost:1234, 헬스 체크 http://localhost:1234/health
npm test
npm run type-check
```

Node 22.18 이상은 TypeScript를 바로 실행하므로 별도 빌드 단계가 없습니다.
환경변수는 `.env.example`을 참고하세요.

## 동작 방식

```
브라우저 ──① POST /api/v1/projects/{p}/documents/{d}/collab-ticket──▶ Spring (접속권 발급, 5분)
   └──② WebSocket /collab, 문서 이름 doc-{d}, token=접속권──▶ collab
                     ③ onAuthenticate ──POST /internal/collab/auth──▶ Spring (VIEWER 는 읽기 전용)
                     ④ onLoadDocument ──GET /internal/documents/{d}/state──▶ Spring
                     ⑤ onStoreDocument ─PUT /internal/documents/{d}/state──▶ Spring (Yjs + Markdown, 2~10초마다)
```

- 저장할 때 Yjs 내용을 Markdown 으로도 바꿔 보냅니다(`src/markdown.ts`). Spring 은 이를 검색·미리보기·버전·내보내기에 씁니다.
- 한 번도 편집하지 않은 문서(템플릿으로 만든 문서)는 Spring 이 준 Markdown 으로 시작 내용을 만듭니다.
- Spring 이 부르는 엔드포인트(`X-Internal-Secret` 필요):
  - `POST /internal/documents/doc-{id}/flush` : 열려 있는 문서를 지금 저장 ("버전 저장" 직전)
  - `POST /internal/documents/doc-{id}/replace` : 내용을 통째로 바꾸고 저장 (버전 복원, 접속자 화면에도 바로 반영)
- 백엔드에서 문서를 불러오지 못하면 접속을 끊습니다. 빈 문서로 열렸다가 저장되어 내용이 지워지는 일을 막기 위해서입니다.
