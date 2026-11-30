import { config } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach } from 'vitest'

import http from './src/api/http'
import vuetify from './src/plugins/vuetify'

// jsdom에는 ResizeObserver가 없다. Vuetify 레이아웃 컴포넌트가 쓰므로 빈 구현으로 채운다.
globalThis.ResizeObserver ??= class {
  observe() {}
  unobserve() {}
  disconnect() {}
}

// 테스트에서 mount할 때마다 Vuetify를 따로 넣지 않아도 되게 한다
config.global.plugins = [vuetify]

// 라우터 가드가 스토어를 쓰므로 테스트마다 새 활성 pinia를 둔다 (FR-USER-02.6)
beforeEach(() => {
  setActivePinia(createPinia())
})

// 테스트 중에는 실제 네트워크로 나가지 않는다. 응답 없이 바로 실패시켜 인터셉터가 NETWORK_ERROR로 바꾸게 한다.
http.defaults.adapter = () => Promise.reject(new Error('테스트 중에는 실제 네트워크를 쓰지 않는다'))
