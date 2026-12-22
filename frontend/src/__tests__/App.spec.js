import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'

import WatchRemoveHost from '@/components/watch/WatchRemoveHost.vue'
import App from '../App.vue'
import router from '../router'

// 셋업 확인: Vuetify·라우터가 붙은 상태로 앱이 뜨고 홈 화면이 보인다.
describe('App', () => {
  it('Vuetify 레이아웃 안에 홈 화면을 보여 준다', async () => {
    router.push('/')
    await router.isReady()

    const wrapper = mount(App, { global: { plugins: [router] } })

    expect(wrapper.find('.v-application').exists()).toBe(true)
    expect(wrapper.text()).toContain('입찰떡')
  })

  // FR-MYPAGE-01.18: 배경 그래픽은 앱 틀에 하나만 있어 모든 화면 뒤에 깔린다
  it('모든 화면 뒤에 사이트 배경 그래픽을 하나 깐다', async () => {
    router.push('/login')
    await router.isReady()

    const wrapper = mount(App, { global: { plugins: [router] } })

    expect(wrapper.findAll('.site-backdrop')).toHaveLength(1)
    expect(wrapper.find('.v-application .site-backdrop').exists()).toBe(true)
  })

  // FR-WATCH-01.10: 하트의 찜 해제 확인 창은 앱 틀에 하나만 둔다
  it('찜 해제 확인 창 자리를 하나 둔다', async () => {
    router.push('/login')
    await router.isReady()

    const wrapper = mount(App, { global: { plugins: [router] } })

    expect(wrapper.findAllComponents(WatchRemoveHost)).toHaveLength(1)
  })
})
