import { describe, expect, it } from 'vitest'

import bidRowSource from '@/components/BidRow.vue?raw'
import homeSectionsSource from '@/components/HomeSections.vue?raw'
import homeMatchedSource from '@/components/home/HomeMatched.vue?raw'
import searchResultListSource from '@/components/SearchResultList.vue?raw'
import recommendedBidsTabSource from '@/views/recommended/RecommendedBidsTab.vue?raw'
import agencyBidRowsSource from '@/components/review/AgencyBidRows.vue?raw'

// BUG-1716: 창 폭 600~900px에서 공고 줄(BidRow)의 제목 칸이 거의 0이 된다.
// 금액 · 마감을 제목 아래로 내리는 규칙이 창 폭 기준 @media (max-width: 599.98px)뿐이라,
// 홈처럼 줄이 놓인 칸이 좁은 곳(창 700px에서 줄 폭 368px, 600px에서 268px)에서는 한 줄 격자가 깨진다.
// 고치는 방향: 목록 상자를 container-type: inline-size로 만들고, BidRow에 같은 규칙을 @container로 더한다.
// jsdom은 배치를 계산하지 못하므로 규칙이 있는지를 소스로 본다 (BUG-1223 HomeTaskCards.spec과 같은 방식).
//
// 기준 폭 근거 (1280px 실측): 왼쪽 칸 58 + 간격 20×3 + 금액 칸 135.4 + 하트 32 + 오른쪽 여백 6 = 291.4,
// 제목 「가」 10자 = 129.6 → 제목 10자가 들어가는 최소 줄 폭 421px.
// 금액이 세 자리 더 긴 경우(+약 30px)의 여유를 두어 460 미만으로 잡는다.
// 창 600px의 검색 · 맞춤 · 기관 목록 줄 폭(520px, 제목 칸 228px)은 지금처럼 한 줄 모양을 유지한다.

const styleOf = (source) => source.slice(source.indexOf('<style'))

// 정규식이 찾은 여는 `{` 뒤부터, 짝이 맞는 닫는 `}` 앞까지(블록 본문)를 중괄호를 세어 잘라 낸다.
const blockBody = (style, atRulePattern) => {
  const m = style.match(atRulePattern)
  if (!m) return null
  let depth = 1
  let i = m.index + m[0].length
  const start = i
  for (; i < style.length && depth > 0; i += 1) {
    if (style[i] === '{') depth += 1
    else if (style[i] === '}') depth -= 1
  }
  return depth === 0 ? style.slice(start, i - 1) : null
}

const squash = (text) => text.replace(/\s+/g, ' ').trim()

const style = styleOf(bidRowSource)
const MEDIA = /@media\s*\(max-width:\s*599\.98px\)\s*\{/
const CONTAINER = /@container\s*\(max-width:\s*([\d.]+)px\)\s*\{/

describe('BidRow 좁은 줄 규칙 (BUG-1716)', () => {
  it('기준 폭이 421px(제목 10자) 이상, 520px(창 600px 검색 목록 줄 폭) 미만인 @container 규칙이 있다', () => {
    const m = style.match(CONTAINER)
    expect(m).not.toBeNull()
    const max = Number(m[1])
    expect(max).toBeGreaterThanOrEqual(421)
    expect(max).toBeLessThan(520)
  })

  it('@container 안에서 격자를 3칸으로 줄이고 금액 · 마감을 제목 아래, 하트를 오른쪽 위로 보낸다', () => {
    const body = blockBody(style, CONTAINER)
    expect(body).not.toBeNull()
    const grid = body.match(/\.bid-row\s*\{[^}]*grid-template-columns:\s*([^;]+);/)
    expect(grid).not.toBeNull()
    expect(grid[1]).not.toMatch(/\bauto\b/)
    expect(body).toMatch(/\.bid-row__right\s*\{[^}]*grid-column:\s*2\s*;[^}]*grid-row:\s*2\s*;/)
    expect(body).toMatch(/\.bid-row__watch\s*\{[^}]*grid-column:\s*3\s*;[^}]*grid-row:\s*1\s*;/)
  })

  it('@container 규칙 본문이 600px 미만 @media 규칙 본문과 같다', () => {
    const container = blockBody(style, CONTAINER)
    const media = blockBody(style, MEDIA)
    expect(media).not.toBeNull()
    expect(container).not.toBeNull()
    expect(squash(container)).toBe(squash(media))
  })

  it('컨테이너가 없는 곳을 위한 @media (max-width: 599.98px) 규칙이 남아 있다', () => {
    expect(style).toMatch(MEDIA)
  })
})

describe('BidRow를 담는 목록 상자는 자기 폭을 재는 상자다 (BUG-1716)', () => {
  it.each([
    { name: 'HomeSections', source: homeSectionsSource, selector: '.home-sections__rows' },
    { name: 'HomeSections', source: homeSectionsSource, selector: '.home-sections__list' },
    { name: 'HomeMatched', source: homeMatchedSource, selector: '.home-matched__list' },
    {
      name: 'SearchResultList',
      source: searchResultListSource,
      selector: '.search-result-list__rows',
    },
    {
      name: 'RecommendedBidsTab',
      source: recommendedBidsTabSource,
      selector: '.recommended-bids__rows',
    },
    { name: 'AgencyBidRows', source: agencyBidRowsSource, selector: '.agency-bids' },
  ])('$name의 $selector 스타일에 container-type: inline-size가 있다', ({ source, selector }) => {
    const escaped = selector.replace(/[.\\]/g, '\\$&')
    const pattern = new RegExp(`${escaped}\\s*\\{[^}]*container-type:\\s*inline-size`)
    expect(styleOf(source)).toMatch(pattern)
  })

  it('HomeSections의 #rows 슬롯에서 BidRow가 home-sections__rows 요소 안에 있다', () => {
    const start = homeSectionsSource.indexOf('<template #rows')
    expect(start).toBeGreaterThanOrEqual(0)
    const end = homeSectionsSource.indexOf('<template #fallback', start)
    const slot = homeSectionsSource.slice(start, end === -1 ? undefined : end)
    const open = slot.search(/<div\b[^>]*class="[^"]*\bhome-sections__rows\b[^"]*"[^>]*>/)
    expect(open).toBeGreaterThanOrEqual(0)
    expect(slot.indexOf('<BidRow')).toBeGreaterThan(open)
    expect(slot.lastIndexOf('</div>')).toBeGreaterThan(slot.lastIndexOf('/>'))
  })
})
