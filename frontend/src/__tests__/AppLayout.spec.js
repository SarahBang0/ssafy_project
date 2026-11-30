import { describe, it, expect } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import App from '../App.vue'
import router from '../router'

async function mountAt(path) {
  router.push(path)
  await router.isReady()
  const wrapper = mount(App, { global: { plugins: [router] } })
  await flushPromises()
  return wrapper
}

describe('공통 레이아웃', () => {
  it.each(['/', '/없는/주소'])('%s 모두 같은 헤더·푸터 안에서 보인다', async (path) => {
    const wrapper = await mountAt(path)

    expect(wrapper.find('header').exists()).toBe(true)
    expect(wrapper.find('footer').exists()).toBe(true)
  })

  it('없는 주소는 「페이지를 찾을 수 없어요」와 「홈으로」 버튼을 보여 주고, 버튼은 /로 간다', async () => {
    const wrapper = await mountAt('/없는/주소')

    expect(wrapper.find('main').text()).toContain('페이지를 찾을 수 없어요')
    const home = wrapper.find('main a[href="/"]')
    expect(home.text()).toBe('홈으로')

    await home.trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe('/')
  })
})
