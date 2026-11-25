import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'

import App from '../App.vue'
import router from '../router'

// 셋업 확인: Vuetify·라우터가 붙은 상태로 앱이 뜨고 홈 화면이 보인다.
describe('App', () => {
  it('Vuetify 레이아웃 안에 홈 화면을 보여 준다', async () => {
    router.push('/')
    await router.isReady()

    const wrapper = mount(App, { global: { plugins: [router] } })

    expect(wrapper.find('.v-application').exists()).toBe(true)
    expect(wrapper.text()).toContain('공공입찰 알리미')
  })
})
