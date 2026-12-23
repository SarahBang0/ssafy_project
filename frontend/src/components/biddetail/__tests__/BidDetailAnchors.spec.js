import { afterEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidDetailAnchors from '@/components/biddetail/BidDetailAnchors.vue'
import anchorsSource from '@/components/biddetail/BidDetailAnchors.vue?raw'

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

// FR-BID-03.19 2번(배포 검수 40 · 51 · 52 · 53): 탭은 구역 제목과 같은 이름 네 개이고, 개수 숫자 · 「기관 정보」 링크가 없다
describe('BidDetailAnchors 탭 이름 (FR-BID-03.19)', () => {
  it('탭은 공고 정보 · 자격 검사 · 변경 내역 · 해당 공고 관련 게시물이고 링크는 없다', () => {
    const router = createRouter({ history: createMemoryHistory(), routes: [] })
    wrapper = mount(BidDetailAnchors, { global: { plugins: [router] } })

    expect(wrapper.findAll('nav > *').map((el) => el.text())).toEqual([
      '공고 정보',
      '자격 검사',
      '변경 내역',
      '해당 공고 관련 게시물',
    ])
    expect(wrapper.find('nav a').exists()).toBe(false)
  })
})

// 테스트는 CSS를 그리지 않아 스타일 글자를 읽는다
describe('BidDetailAnchors 탭 선 (FR-NOTI-02.12)', () => {
  it('선은 회색 선(안쪽 그림자)을 덮는 ::after의 둥근 3px이고, 현재 칸에서 펼쳐지며 동작 줄이기면 바로 보인다', () => {
    const style = anchorsSource.split('<style scoped>')[1]
    expect(style).not.toMatch(/border-bottom/)
    expect(style).toMatch(
      /\.bid-anchors \{[^}]*padding: 12px 0 1px;[^}]*box-shadow: inset 0 -1px 0 var\(--line\);/,
    )
    expect(style).toMatch(/\.bid-anchors > \* \{\s*position: relative;\s*padding: 4px 2px 18px;/)
    expect(style).toMatch(
      /\.bid-anchors > \*::after \{[^}]*bottom: -1px;\s*height: 3px;\s*border-radius: 999px;\s*background: var\(--accent-strong\);\s*opacity: 0;\s*transform: scaleX\(0\.6\);\s*transition:\s*opacity 160ms var\(--ease-menu\),\s*transform 160ms var\(--ease-menu\);/,
    )
    expect(style).toMatch(
      /\.bid-anchors > \.bid-anchors__current::after \{\s*opacity: 1;\s*transform: scaleX\(1\);/,
    )
    expect(style).toMatch(
      /prefers-reduced-motion: reduce\) \{\s*\.bid-anchors > \*::after \{\s*transition: none;\s*transform: none;/,
    )
  })
})
