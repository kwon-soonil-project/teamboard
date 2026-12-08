import 'vue-router'

declare module 'vue-router' {
  interface RouteMeta {
    /** 바깥 틀. 'auth' = 로그인 화면용(상단바 없음), 기본은 'app'. */
    layout?: 'app' | 'auth'
    /** 브라우저 탭 제목 */
    title?: string
    /** 로그인 없이 볼 수 있는 화면이면 true (로그인 가드에서 사용 예정) */
    public?: boolean
  }
}
