import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'

import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { h } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'

import WatchCard from '@/components/watch/WatchCard.vue'
import { useAuthStore } from '@/stores/auth'

// FR-MYPAGE-01.22 (3차 시안 Z12) 찜 카드 (수용 기준 1 · 2 · 4)
vi.mock('@/api/watches', () => ({
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const NOW = new Date('2026-12-03T10:00:00+09:00')
const bidItem = {
  watchId: 11,
  targetType: 'BID',
  bid: {
    bidNoticeNo: 'R26BK01774739',
    bidNoticeOrd: '000',
    title: '2026년 스마트 민원 안내 시스템 구축 용역',
    demandAgencyName: '○○광역시 ○○구',
    estimatedPrice: 120000000,
    budgetAmount: null,
    closeAt: '2026-12-05T17:00:00+09:00',
    noticeKind: '등록공고',
    isNegotiation: false,
    watched: true,
  },
  preSpec: null,
  memo: null,
  stage: 'NOTICE',
  gaveUpAt: null,
  closeAt: '2026-12-05T17:00:00+09:00',
  closed: false,
  canceled: false,
  fromPreSpec: false,
}
const preSpecItem = {
  ...bidItem,
  watchId: 12,
  targetType: 'PRE_SPEC',
  bid: null,
  preSpec: {
    preSpecNo: 'R26BD00271700',
    title: '○○센터 통합 유지관리 용역',
    demandAgencyName: '○○공사',
    budgetAmount: 88000000,
    opinionCloseAt: '2026-12-04T10:00:00+09:00',
    registeredAt: '2026-11-20T09:00:00+09:00',
    attachmentUrl: null,
    watched: true,
  },
  stage: 'PRE_SPEC',
}

let router
let wrapper

function mountCard(props = {}, slots = {}) {
  wrapper = mount(WatchCard, {
    props: { item: bidItem, now: NOW, ...props },
    slots,
    global: { plugins: [router] },
  })
  return wrapper
}

beforeEach(async () => {
  vi.resetAllMocks()
  useAuthStore().setLogin({ accessToken: 'access-token', member: { id: 1 } })
  const blank = { render: () => h('div') }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: blank },
      { path: '/bids/:bidNo', component: blank },
      { path: '/pre-specs/:preSpecNo', component: blank },
    ],
  })
  await router.push('/')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('FR-MYPAGE-01.22 WatchCard 카드 모양', () => {
  it('[1] 카드 안 링크는 제목 링크 하나(카드 전체로 넓힌다)이고, 누르면 상세로 간다. 하트는 자기 동작(unwatch)만 하고 이동하지 않는다', async () => {
    mountCard()

    const links = wrapper.findAll('a')
    expect(links).toHaveLength(1)
    expect(links[0].classes()).toContain('watch-card__link')
    expect(links[0].attributes('href')).toBe('/bids/R26BK01774739')

    await wrapper.get('.watch-card__heart').trigger('click')
    await flushPromises()
    expect(wrapper.emitted('unwatch')).toHaveLength(1)
    expect(router.currentRoute.value.path).toBe('/')

    await links[0].trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe('/bids/R26BK01774739')
  })

  it('[1] 사전규격 카드의 제목 링크는 /pre-specs/{번호}로 간다', () => {
    mountCard({ item: preSpecItem })

    expect(wrapper.get('a').attributes('href')).toBe('/pre-specs/R26BD00271700')
  })

  it('[4] 포기한 카드는 watch-card--gave-up(72%) · 「포기」 칩이 있고 단계 칩은 없다. 되돌리기 버튼은 아래 줄 오른쪽 끝 슬롯에 그려지고 「상세 보기」 자리를 대신한다', () => {
    mountCard(
      { item: { ...bidItem, gaveUpAt: '2026-12-01T09:00:00+09:00', closed: true } },
      { actions: '<button type="button">포기 되돌리기</button>' },
    )

    expect(wrapper.classes()).toContain('watch-card--gave-up')
    const chips = wrapper.findAll('[data-testid="watch-chip"]')
    expect(chips.map((c) => c.text())).toEqual(['포기', '마감 지남', '보드에서 빠짐'])
    expect(chips[0].classes()).toContain('watch-card__chip--danger')
    expect(wrapper.find('[data-testid="watch-stage"]').exists()).toBe(false)
    expect(wrapper.get('.watch-card__actions').text()).toBe('포기 되돌리기')
    expect(wrapper.find('.watch-card__more').exists()).toBe(false)
  })

  it('[2] 아래 줄: 메모가 없으면 「메모 없음」 연회색, 있으면 그 글자(앞에 「메모: 」는 읽기용), 오른쪽에 「상세 보기 ›」', () => {
    mountCard()
    expect(wrapper.get('.watch-memo-compact-text').text()).toBe('메모 없음')
    expect(wrapper.get('.watch-memo-compact-text').classes()).toContain(
      'watch-memo-compact-text--empty',
    )
    expect(wrapper.get('.watch-card__more').text()).toBe('상세 보기 ›')
    wrapper.unmount()

    mountCard({ item: { ...bidItem, memo: '제안서 목차 정리 중' } })
    expect(wrapper.get('.watch-memo-compact-text').text()).toBe('메모: 제안서 목차 정리 중')
    expect(wrapper.get('.watch-memo-compact-text').classes()).not.toContain(
      'watch-memo-compact-text--empty',
    )
  })

  // 지은 리뷰 #1574: 「변경됨」 배지가 카드 전체 링크(::after)에 덮여 상세 맨 위로 갔다.
  // 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (homeReview15.spec.js와 같은 방식)
  it('[1] 카드 안 다른 링크 · 버튼(배지 · 하트 · 되돌리기 슬롯)은 카드 전체 링크(::after) 위에 온다', () => {
    mountCard({ changed: true })
    const badge = wrapper.get('.ui-changed-badge')
    expect(badge.attributes('href')).toBe('/bids/R26BK01774739#bid-changes')
    expect(badge.classes()).toContain('watch-card__badge')

    const css = readFileSync(resolve(cwd(), 'src/components/watch/WatchCard.vue'), 'utf8')
    const rule = (selector) => {
      const at = css.indexOf(`${selector} {`)
      if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
      return css.slice(at, css.indexOf('}', at))
    }
    for (const selector of [
      '.watch-card__badge',
      '.watch-card__heart.ui-heart.v-btn',
      '.watch-card__actions',
    ]) {
      expect(rule(selector)).toMatch(/position:\s*relative/)
      expect(rule(selector)).toMatch(/z-index:\s*1/)
    }
  })

  // 브라우저 확인: 카드 전체 링크(::after)가 읽기 전용 줄(마이페이지 요약)에도 걸려 요약 화면의 탭 · 단추를 덮었다
  it('[1] 제목 링크를 넓히는 ::after는 2열 카드(.watch-card) 안에서만 쓴다. 읽기 전용 줄에는 없다', () => {
    const css = readFileSync(resolve(cwd(), 'src/components/watch/WatchCard.vue'), 'utf8')
    const afterRules = css.match(/^[^\n{}]*watch-card__link::after[^{]*\{/gm) ?? []
    expect(afterRules.length).toBeGreaterThan(0)
    for (const r of afterRules) expect(r.trim()).toMatch(/^\.watch-card \.watch-card__link/)
  })
})

// BUG-1743: 아래 줄 메모 글을 누르면 편집이 열려야 하고(공고로 가지 않는다), 아래 줄은 카드 바닥에 고정된다
describe('BUG-1743 WatchCard 메모 글 클릭 · 아래 줄 위치', () => {
  const sourceOf = (file) => readFileSync(resolve(cwd(), `src/components/watch/${file}`), 'utf8')
  // 선택자 글자가 정확히 `selector {`로 시작하는 규칙의 본문
  const ruleBody = (css, selector) => {
    const at = css.indexOf(`${selector} {`)
    if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
    return css.slice(at, css.indexOf('}', at))
  }

  it.each([
    ['메모 없는 공고', { item: bidItem }],
    ['메모 있는 공고', { item: { ...bidItem, memo: '제안서 목차 정리 중' } }],
    ['사전규격', { item: preSpecItem }],
  ])(
    '[메모 글] %s 카드에서 메모 글을 누르면 메모 편집 칸이 열리고 상세로 가지 않는다',
    async (_name, props) => {
      mountCard(props)
      expect(wrapper.find('textarea[aria-label="메모"]').exists()).toBe(false)

      await wrapper.get('.watch-memo-compact-text').trigger('click')
      await flushPromises()

      expect(wrapper.find('textarea[aria-label="메모"]').exists()).toBe(true)
      expect(router.currentRoute.value.path).toBe('/')
    },
  )

  it('[메모 글] 메모 글 규칙에 position:relative와 z-index:1이 있어 카드 전체 링크(::after) 위에 온다', () => {
    const css = sourceOf('WatchMemoLine.vue')
    const rules = [...css.matchAll(/([^{}]*\.watch-memo-compact-text[^{}]*)\{([^}]*)\}/g)]
    expect(rules.length).toBeGreaterThan(0)
    const covered = rules.filter(
      ([, , body]) => /position:\s*relative/.test(body) && /z-index:\s*1\b/.test(body),
    )
    expect(covered.length).toBeGreaterThan(0)
  })

  it('[아래 줄 고정] .watch-card는 세로 flex이고 .watch-card__bottom은 margin-top:auto로 카드 바닥에 붙는다', () => {
    const css = sourceOf('WatchCard.vue')

    const card = ruleBody(css, '.watch-card')
    expect(card).toMatch(/display:\s*flex/)
    expect(card).toMatch(/flex-direction:\s*column/)
    expect(ruleBody(css, '.watch-card__bottom')).toMatch(/margin-top:\s*auto/)
  })
})

// BUG-1743 (예진 요청으로 추가): 「상세 보기 ›」는 평소에도 --accent-deep · 굵기 700(「보드에서 보기 →」와 같음),
// 카드에 마우스를 올리거나 제목 링크에 키보드 포커스가 가면 밑줄
describe('BUG-1743 「상세 보기 ›」 모양', () => {
  const css = () => readFileSync(resolve(cwd(), 'src/components/watch/WatchCard.vue'), 'utf8')
  const ruleBody = (source, selector) => {
    const at = source.indexOf(`${selector} {`)
    if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
    return source.slice(at, source.indexOf('}', at))
  }

  it('평소 글자색 --accent-deep, 굵기 700', () => {
    const body = ruleBody(css(), '.watch-card__more')
    expect(body).toMatch(/color:\s*var\(--accent-deep\)/)
    expect(body).toMatch(/font-weight:\s*700/)
  })

  it('카드 hover · 제목 링크 focus-visible이면 밑줄', () => {
    const source = css()
    const hover = [...source.matchAll(/([^{}]*\.watch-card__more[^{}]*)\{([^}]*)\}/g)].filter(
      ([, selector]) => selector.includes(':hover') && selector.includes(':focus-visible'),
    )
    expect(hover.length).toBeGreaterThan(0)
    expect(hover.some(([, , body]) => /text-decoration:\s*underline/.test(body))).toBe(true)
  })
})
