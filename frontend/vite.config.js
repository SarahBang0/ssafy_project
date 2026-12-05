import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vuetify from 'vite-plugin-vuetify'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    vue(),
    // 쓰는 Vuetify 컴포넌트만 자동으로 불러온다 (번들 크기 줄임)
    // 글꼴 등 Vuetify SASS 변수는 src/styles/settings.scss (D-69)
    vuetify({ autoImport: true, styles: { configFile: 'src/styles/settings.scss' } }),
    vueDevTools(),
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    // 개발 서버는 API와 같은 출처를 쓴다 (Refresh 쿠키 SameSite 문제 방지, frontend/CLAUDE.md)
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
