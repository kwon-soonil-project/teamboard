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
