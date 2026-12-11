import { createApp } from 'vue'
import { createPinia } from 'pinia'

import 'pretendard/dist/web/variable/pretendardvariable-dynamic-subset.css'
import 'vuetify/styles'
import '@mdi/font/css/materialdesignicons.css'
import './styles/tokens.css'
import './styles/vuetify-theme.css'

import App from './App.vue'
import http from './api/http'
import { installAuthInterceptor } from './api/authInterceptor'
import router from './router'
import vuetify from './plugins/vuetify'
import { useAuthStore } from './stores/auth'

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(vuetify)

// Pinia·라우터가 준비된 뒤 한 번만 붙인다 (FR-USER-02.7)
installAuthInterceptor({ http, auth: useAuthStore(), router })
// 로그인 · 복원 뒤 회원 종류(개인 · 기업)를 한 번 더 받아 둔다 (FR-USER-07.8)
useAuthStore().startMemberTypeSync()

app.mount('#app')
