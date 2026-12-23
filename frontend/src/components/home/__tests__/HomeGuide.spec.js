import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeGuide from '@/components/home/HomeGuide.vue'

// FR-BID-01.76: 홈 「가이드」 책갈피와 공공입찰 안내 창

let wrapper
let router

async function mountGuide() {
  const page = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: page },
      { path: '/recommended', component: page },
    ],
  })
  await router.push('/')
  await router.isReady()
  wrapper = mount(HomeGuide, { global: { plugins: [router] }, attachTo: document.body })
}

const mark = () => wrapper.find('button[aria-label="공공입찰 가이드 열기"]')
// 창은 body 쪽 오버레이에 그려진다. 열려 있는 창만 본다.
const dialog = () => document.body.querySelector('.v-overlay--active .ui-dialog')

async function openGuide() {
  await mark().trigger('click')
  await flushPromises()
}

beforeEach(() => {
  // jsdom에는 visualViewport가 없다. 창(v-overlay)이 열릴 때 쓰므로 빈 구현으로 채운다.
  vi.stubGlobal('visualViewport', { addEventListener() {}, removeEventListener() {} })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

describe('FR-BID-01.76 HomeGuide', () => {
  it('처음에는 창이 없고, 책갈피를 누르면 열리고 단계 5개 · 용어 5개가 보인다', async () => {
    await mountGuide()
    expect(dialog()).toBeNull()

    await openGuide()

    expect(dialog().querySelector('.ui-dialog__title').textContent).toBe('공공입찰, 처음이십니까?')
    expect(dialog().querySelectorAll('ol > li')).toHaveLength(5)
    expect(dialog().querySelectorAll('dl dt')).toHaveLength(5)
  })

  it('닫기를 누르면 초점이 책갈피로 돌아온다', async () => {
    await mountGuide()
    await openGuide()
    const close = dialog().querySelector('button[aria-label="닫기"]')
    close.focus()

    close.click()

    await vi.waitFor(() => expect(document.activeElement).toBe(mark().element))
    expect(dialog()).toBeNull()
  })

  it('「맞춤 공고 보기」 링크는 /recommended로 가고 창이 닫힌다', async () => {
    await mountGuide()
    await openGuide()
    const link = dialog().querySelector('a[href="/recommended"]')
    expect(link.textContent).toContain('맞춤 공고 보기')

    link.click()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/recommended'))
    await vi.waitFor(() => expect(dialog()).toBeNull())
  })
})
