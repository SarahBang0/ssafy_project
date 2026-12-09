import { afterEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidDetailAnchors from '@/components/biddetail/BidDetailAnchors.vue'

// FR-BID-01.20 D2: 현재 구역 칩이 바뀌면 그 칩이 줄 안으로 들어온다 (scrollIntoView). jsdom에는 scrollIntoView가 없어 끼운다.
let wrapper

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  document.body.innerHTML = ''
  delete Element.prototype.scrollIntoView
})

describe('BidDetailAnchors (FR-BID-01.20 D2)', () => {
  it('칩을 누르면 그 칩이 현재 칩이 되고 scrollIntoView({ inline: nearest })로 화면 안에 온다', async () => {
    const scrollIntoView = vi.fn()
    Element.prototype.scrollIntoView = scrollIntoView
    const router = createRouter({ history: createMemoryHistory(), routes: [] })
    wrapper = mount(BidDetailAnchors, { props: { postCount: 3 }, global: { plugins: [router] } })
    const chips = wrapper.findAll('nav button')
    expect(chips[0].classes()).toContain('bid-anchors__current')
    scrollIntoView.mockClear()

    await wrapper.find('[data-testid="bid-anchor-posts"]').trigger('click')

    expect(scrollIntoView).toHaveBeenCalledWith({ inline: 'nearest', block: 'nearest' })
    expect(scrollIntoView.mock.contexts.at(-1)).toBe(
      wrapper.find('[data-testid="bid-anchor-posts"]').element,
    )
    expect(wrapper.find('[data-testid="bid-anchor-posts"]').classes()).toContain(
      'bid-anchors__current',
    )
    expect(chips[0].classes()).not.toContain('bid-anchors__current')
  })
})
