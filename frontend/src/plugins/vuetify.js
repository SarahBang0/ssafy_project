import { createVuetify } from 'vuetify'
import { ko } from 'vuetify/locale'

// 앱과 테스트(vitest.setup.js)가 같은 설정을 쓴다. 스타일·아이콘 CSS는 main.js에서 불러온다.
// 테마 · 기본값은 디자인 시안 v2 토큰(377:8916)을 따른다 (FR-MYPAGE-01.9): 구조는 검정(primary), 상태는 청록(secondary).
// 크기 · 모서리 · 글자는 tokens.css 변수를 쓰는 vuetify-theme.css가 정한다 (1440px 기준 두 단계).
export default createVuetify({
  locale: {
    locale: 'ko',
    messages: { ko },
  },
  theme: {
    defaultTheme: 'light',
    themes: {
      light: {
        colors: {
          primary: '#111111',
          secondary: '#0E8A9C',
          accent: '#14A3B8',
          background: '#FAFAFB',
          surface: '#FFFFFF',
          error: '#E5484D',
          success: '#2E7D4F',
          warning: '#9A6A00',
          info: '#0E8A9C',
        },
      },
    },
  },
  // 화면이 variant를 따로 정하지 않은 부품만 바뀐다 (정한 곳은 그대로).
  defaults: {
    VBtn: { variant: 'flat' },
    VTextField: { variant: 'outlined', density: 'comfortable', color: 'primary' },
    VTextarea: { variant: 'outlined', density: 'comfortable', color: 'primary' },
    VSelect: { variant: 'outlined', density: 'comfortable', color: 'primary' },
    VAutocomplete: { variant: 'outlined', density: 'comfortable', color: 'primary' },
    VCheckbox: { color: 'primary', density: 'comfortable' },
    VRadio: { color: 'primary' },
    VSwitch: { color: 'secondary', inset: true },
    VTabs: { color: 'secondary', sliderColor: 'secondary' },
    VChip: { label: true },
    VPagination: { variant: 'outlined', activeColor: 'primary', density: 'comfortable' },
    VProgressLinear: { color: 'secondary' },
  },
})
