# TeamBoard frontend

Vue 3 + Vite + TypeScript + Pinia + Vue Router + Element Plus

```bash
npm install
npm run dev        # http://localhost:5173 (API·WebSocket은 Vite 프록시로 backend/collab에 연결)
npm run test:unit  # Vitest
npm run lint
npm run build
```

- Element Plus 컴포넌트는 `unplugin-vue-components`로 쓰는 것만 자동으로 불러옵니다. `<el-button>`처럼 바로 쓰면 됩니다.
- `src/components.d.ts`, `src/auto-imports.d.ts`는 자동 생성 파일입니다.
