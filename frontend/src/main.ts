import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import { startRealtime } from './realtime/session'

// Element Plus 컴포넌트는 vite.config.ts 의 자동 import 로 필요한 것만 불러옵니다.
// 메시지·알림처럼 함수로 부르는 컴포넌트의 스타일은 여기서 한 번 불러 둡니다.
import 'element-plus/theme-chalk/el-message.css'
import 'element-plus/theme-chalk/el-message-box.css'
import 'element-plus/theme-chalk/el-notification.css'

const app = createApp(App)

app.use(createPinia())
app.use(router)

app.mount('#app')

// 로그인 기능이 붙기 전 개발용: VITE_REALTIME_DEV_TOKEN 이 있으면 바로 실시간 연결을 시작합니다.
if (import.meta.env.VITE_REALTIME_DEV_TOKEN) startRealtime()
