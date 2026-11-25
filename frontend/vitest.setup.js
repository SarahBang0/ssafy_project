import { config } from '@vue/test-utils'

import vuetify from './src/plugins/vuetify'

// jsdom에는 ResizeObserver가 없다. Vuetify 레이아웃 컴포넌트가 쓰므로 빈 구현으로 채운다.
globalThis.ResizeObserver ??= class {
  observe() {}
  unobserve() {}
  disconnect() {}
}

// 테스트에서 mount할 때마다 Vuetify를 따로 넣지 않아도 되게 한다
config.global.plugins = [vuetify]
