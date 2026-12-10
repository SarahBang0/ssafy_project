// FR-USER-02.11 (디자인 시안 v2): 계정 화면 문구를 하십시오체로 바꿔(…요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { describe, it, expect, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import App from '../App.vue'
import router from '../router'

async function mountAt(path) {
  // 가드(재발급 대기·로그인 확인)까지 끝나 이동이 마무리될 때까지 기다린다
  await router.push(path)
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

  it('없는 주소는 「페이지를 찾을 수 없습니다」와 「홈으로」 버튼을 보여 주고, 버튼은 /로 간다', async () => {
    const wrapper = await mountAt('/없는/주소')

    expect(wrapper.find('main').text()).toContain('페이지를 찾을 수 없습니다')
    const home = wrapper.find('main a[href="/"]')
    expect(home.text()).toBe('홈으로')

    await home.trigger('click')
    // 클릭 뒤 이동은 라우터 가드(재발급 대기 등)를 지나야 끝나므로 flushPromises 한 번에 기대지 않고 도착할 때까지 기다린다
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/'), { timeout: 3000 })
  })
})
