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
  it('왼쪽 로고 「입찰떡」를 누르면 홈(/)으로 간다', async () => {
    wrapper = await mountAt('/bids', 1280)

    const logo = wrapper.find('header a[href="/"]')
    expect(logo.text()).toBe('입찰떡')
    await logo.trigger('click')
    // /bids의 필터 패널(v-select)이 라우터 이동을 한 틱 늦춰서 이동이 끝날 때까지 기다린다 (FR-BID-02.17)
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/'))
  })

  // FR-MYPAGE-01.6 (D-94 1절): 로그인 전에도 메뉴 4개가 보이고 「공고」가 /bids로 간다. 옛 「「커뮤니티」 하나뿐」에서 구조가 바뀌어 고침
  it('PC 비로그인: 글자 메뉴 4개(공고 · 입찰 관리 · 우리 회사 · 커뮤니티)와 돋보기가 있고 ☰ 버튼은 없다', async () => {
    wrapper = await mountAt('/', 1280)

    expect(wrapper.findAll('header nav a').map((a) => a.text())).toEqual([
      '공고',
      '입찰 관리',
      '우리 회사',
      '커뮤니티',
    ])
    expect(wrapper.find('header nav a[href="/bids"]').text()).toBe('공고')
    expect(wrapper.find('header button[aria-label="공고 검색"]').exists()).toBe(true)
    expect(wrapper.find('[aria-label="메뉴 열기"]').exists()).toBe(false)
  })

  it('960px 미만에서는 로고 · 돋보기 · ☰만 보이고, ☰를 누르면 로그인·회원가입이 든 서랍이 열린다', async () => {
    wrapper = await mountAt('/', 600)

    expect(wrapper.find('header a[href="/login"]').exists()).toBe(false)
    expect(wrapper.find('header button[aria-label="공고 검색"]').exists()).toBe(true)
    const burger = wrapper.find('[aria-label="메뉴 열기"]')
    expect(burger.exists()).toBe(true)

    await burger.trigger('click')
    await flushPromises()

    const drawer = wrapper.find('.v-navigation-drawer')
    expect(drawer.classes()).toContain('v-navigation-drawer--temporary')
    expect(drawer.classes()).toContain('v-navigation-drawer--active')
    expect(drawer.text()).toContain('로그인')
    expect(drawer.text()).toContain('회원가입')
    expect(drawer.text()).not.toContain('공고 검색')
  })

  it('서랍에서 항목을 누르면 이동하고 서랍이 닫힌다', async () => {
    wrapper = await mountAt('/', 600)
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    await wrapper.find('.v-navigation-drawer a[href="/login"]').trigger('click')
    await flushPromises()

    // 로그인 화면은 처음 열 때 불러오는 화면이라 이동이 끝날 때까지 기다린다
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/login'))
    expect(wrapper.find('.v-navigation-drawer').classes()).not.toContain(
      'v-navigation-drawer--active',
    )
  })
})
