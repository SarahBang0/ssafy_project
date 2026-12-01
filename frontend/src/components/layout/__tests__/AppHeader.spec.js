import { afterEach, describe, it, expect, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import App from '@/App.vue'
import router from '@/router'

const originalWidth = window.innerWidth

// Vuetify display는 창 너비와 resize 이벤트를 따른다.
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

async function mountAt(path, width) {
  await setWidth(width)
  router.push(path)
  await router.isReady()
  const wrapper = mount(App, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  return wrapper
}

let wrapper
afterEach(async () => {
  wrapper?.unmount()
  await setWidth(originalWidth)
})

describe('AppHeader', () => {
  it('왼쪽 로고 「공공입찰 알리미」를 누르면 홈(/)으로 간다', async () => {
    wrapper = await mountAt('/bids', 1280)

    const logo = wrapper.find('header a[href="/"]')
    expect(logo.text()).toBe('공공입찰 알리미')
    await logo.trigger('click')
    // /bids의 필터 패널(v-select)이 라우터 이동을 한 틱 늦춰서 이동이 끝날 때까지 기다린다 (FR-BID-02.17)
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/'))
  })

  it('PC에서는 가운데 메뉴 「공고 검색」이 /bids로 연결되고 ☰ 버튼은 없다', async () => {
    wrapper = await mountAt('/', 1280)

    const menu = wrapper.find('header a[href="/bids"]')
    expect(menu.text()).toBe('공고 검색')
    expect(wrapper.find('[aria-label="메뉴 열기"]').exists()).toBe(false)
  })

  it('헤더 오른쪽에 로그인·회원가입 버튼을 만들지 않는다 (로그인 상태 자리는 비워 둠)', async () => {
    wrapper = await mountAt('/', 1280)

    const header = wrapper.find('header').text()
    expect(header).not.toContain('로그인')
    expect(header).not.toContain('회원가입')
  })

  it('960px 미만에서는 메뉴 대신 ☰ 버튼이 보이고, 누르면 같은 메뉴가 든 서랍이 열린다', async () => {
    wrapper = await mountAt('/', 600)

    expect(wrapper.find('header a[href="/bids"]').exists()).toBe(false)
    const burger = wrapper.find('[aria-label="메뉴 열기"]')
    expect(burger.exists()).toBe(true)

    await burger.trigger('click')
    await flushPromises()

    const drawer = wrapper.find('.v-navigation-drawer')
    expect(drawer.classes()).toContain('v-navigation-drawer--temporary')
    expect(drawer.classes()).toContain('v-navigation-drawer--active')
    expect(drawer.text()).toContain('공고 검색')
  })

  it('서랍에서 메뉴를 누르면 이동하고 서랍이 닫힌다', async () => {
    wrapper = await mountAt('/', 600)
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    await wrapper.find('.v-navigation-drawer a[href="/bids"]').trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.path).toBe('/bids')
    expect(wrapper.find('.v-navigation-drawer').classes()).not.toContain(
      'v-navigation-drawer--active',
    )
  })
})
