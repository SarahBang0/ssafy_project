import { createVuetify } from 'vuetify'
import { ko } from 'vuetify/locale'

// 앱과 테스트(vitest.setup.js)가 같은 설정을 쓴다. 스타일·아이콘 CSS는 main.js에서 불러온다.
export default createVuetify({
  locale: {
    locale: 'ko',
    messages: { ko },
  },
  theme: {
    defaultTheme: 'light',
  },
})
