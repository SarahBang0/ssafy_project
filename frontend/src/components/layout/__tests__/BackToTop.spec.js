import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'

import BackToTop from '@/components/layout/BackToTop.vue'
import { useChatStore } from '@/stores/chat'

// FR-BID-01.32 3(배포 검수 13): 화면 높이의 절반보다 더 내리면 나타나고, 누르면 맨 위로 (동작 줄이기면 바로). 챗봇 창이 열리면 감춘다.
let wrapper
const button = () => wrapper.find('[data-testid="back-to-top"]')

function scrollTo(y) {
  Object.defineProperty(window, 'scrollY', { configurable: true, value: y })
  window.dispatchEvent(new Event('scroll'))
}

describe('BackToTop (FR-BID-01.32)', () => {
  beforeEach(() => {
    Object.defineProperty(window, 'innerHeight', { configurable: true, value: 900 })
    scrollTo(0)
  })
  afterEach(() => {
    wrapper?.unmount()
    delete window.matchMedia
    vi.restoreAllMocks()
  })

  it('맨 위에서는 없고, 화면 높이의 절반보다 더 내리면 「맨 위로」 버튼이 나타난다', async () => {
    wrapper = mount(BackToTop)
    expect(button().exists()).toBe(false)

    scrollTo(450)
    await wrapper.vm.$nextTick()
    expect(button().exists()).toBe(false)

    scrollTo(451)
    await wrapper.vm.$nextTick()
    expect(button().attributes('aria-label')).toBe('맨 위로')
  })

  it('누르면 맨 위로 부드럽게, 동작 줄이기면 바로 간다', async () => {
    const to = vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
    wrapper = mount(BackToTop)
    scrollTo(2000)
    await wrapper.vm.$nextTick()

    await button().trigger('click')
    expect(to).toHaveBeenLastCalledWith({ top: 0, behavior: 'smooth' })

    window.matchMedia = vi.fn(() => ({ matches: true }))
    await button().trigger('click')
    expect(to).toHaveBeenLastCalledWith({ top: 0, behavior: 'auto' })
  })

  it('챗봇 창이 열려 있으면 감춘다', async () => {
    wrapper = mount(BackToTop)
    scrollTo(2000)
    await wrapper.vm.$nextTick()
    expect(button().exists()).toBe(true)

    useChatStore().show()
    await wrapper.vm.$nextTick()
    expect(button().exists()).toBe(false)
  })
})
