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

// BUG-1308: 탭을 누르면 구역 위 끝이 고정 헤더 아래 끝 + 16px에 온다 (scrollIntoView block start는 헤더 밑으로 가렸다)
describe('BidDetailAnchors 구역으로 가기 (BUG-1308)', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('「공고 정보」를 누르면 구역에 헤더 아래 끝 + 16px만큼 scroll-margin-top을 주고 그 구역으로 scrollIntoView 한다', async () => {
    const scrollIntoView = vi.fn()
    Element.prototype.scrollIntoView = scrollIntoView
    const header = document.createElement('header')
    header.className = 'v-app-bar'
    header.getBoundingClientRect = () => ({ top: 0, bottom: 88, height: 88 })
    const section = document.createElement('section')
    section.id = 'bid-info'
    document.body.append(header, section)
    const router = createRouter({ history: createMemoryHistory(), routes: [] })
    wrapper = mount(BidDetailAnchors, { props: { postCount: 0 }, global: { plugins: [router] } })

    await wrapper.findAll('nav button')[0].trigger('click')

    const toSection = scrollIntoView.mock.contexts.findIndex((el) => el === section)
    expect(toSection).toBeGreaterThanOrEqual(0)
    expect(scrollIntoView.mock.calls[toSection][0]).toMatchObject({ block: 'start' })
    expect(section.style.scrollMarginTop).toBe('104px')
  })
})
