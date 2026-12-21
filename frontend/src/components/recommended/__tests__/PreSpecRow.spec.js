import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import PreSpecRow from '@/components/recommended/PreSpecRow.vue'

// FR-MATCH-02.7 R1 맞춤 사전규격 줄 (입찰 탭 BidRow와 같은 칸 배치)
const NOW = new Date('2026-12-10T10:00:00+09:00')
const PRE_SPEC = {
  preSpecNo: 'PS2026120001',
  title: '스마트 행정 시스템 구축 사전규격',
  demandAgencyName: '○○광역시',
  budgetAmount: 250000000,
  opinionCloseAt: '2026-12-12T18:00:00+09:00',
  registeredAt: '2026-12-01T09:30:00+09:00',
  attachmentUrl: 'https://example.com/spec.hwp',
  watched: false,
}

function mountRow(props = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { template: '<div />' } }],
  })
  return mount(PreSpecRow, {
    props: { preSpec: PRE_SPEC, now: NOW, matchedKeywords: ['AI', '클라우드'], ...props },
    global: { plugins: [router] },
  })
}

describe('PreSpecRow (FR-MATCH-02.7 R1 · FR-MATCH-02.10)', () => {
  // FR-MATCH-02.10 요구사항 변경: 내려받기가 가운데 칸 맨 아래에서 오른쪽 칸 맨 아래로 옮겨 위치 기대값을 고쳤다 (나머지 기대는 그대로).
  // FR-BID-01.64 바뀜 2(요구사항 변경): 「n개 일치」 줄을 빼고 맞은 조건은 기관 이름 옆 「#AI #클라우드」 글자라 가운데 칸 기대를 고쳤다
  it('[R1] 왼쪽은 D-day 하나, 가운데는 사업명 / 기관 + 「#맞은 조건」, 오른쪽은 배정예산 · 의견 마감 · 내려받기, 맨 끝은 하트다', () => {
    const w = mountRow()

    // 왼쪽: 「의견」 글자 없이 「D-2」 하나
    expect(w.find('.pre-spec-row__left').text()).toBe('D-2')
    // 가운데: 사업명(상세 링크)이 맨 앞, 그 아래 기관 이름 다음 「#AI #클라우드」 글자. 「n개 일치」는 없다
    const main = w.find('.pre-spec-row__main')
    expect(main.element.firstElementChild.tagName).toBe('H3')
    expect(w.text()).not.toContain('개 일치')
    expect(main.find('h3 a').attributes('href')).toBe('/pre-specs/PS2026120001')
    expect(main.find('h3').text()).toBe('스마트 행정 시스템 구축 사전규격')
    const meta = main.find('.pre-spec-row__meta')
    expect(meta.element.firstElementChild.textContent).toBe('○○광역시')
    expect(
      meta.findAll('.matched-chips--plain [role="listitem"]').map((c) => c.attributes('title')),
    ).toEqual(['AI', '클라우드'])
    expect(meta.text().replace(/\s+/g, '')).toBe('○○광역시#AI#클라우드')
    // 오른쪽: 배정예산 라벨 + 금액, 의견 마감, 내려받기
    const right = w.find('.pre-spec-row__right')
    expect(right.find('.pre-spec-row__price-label').text()).toBe('배정예산')
    expect(right.find('.pre-spec-row__price').text()).toBe('2억 5,000만원')
    expect(right.find('.pre-spec-row__deadline').text()).toBe('의견 마감 12/12 (토)')
    const download = right.find('a.pre-spec-row__download')
    expect(download.text()).toBe('사전규격서 내려받기')
    expect(download.attributes('href')).toBe('https://example.com/spec.hwp')
    expect(download.attributes('target')).toBe('_blank')
    expect(download.attributes('rel')).toContain('noopener')
    expect(download.classes()).toContain('pre-spec-row__over')
    // 하트
    expect(w.find('.pre-spec-row__heart').attributes('aria-label')).toBe('찜하기')
  })

  it('[02.10-1] 오른쪽 칸은 위에서부터 「배정예산 + 금액」 한 줄 · 「의견 마감」 · 「내려받기」 세 줄이다', () => {
    const w = mountRow()
    const lines = w.find('.pre-spec-row__right').element.children
    expect([...lines].map((el) => el.className.split(' ')[0])).toEqual([
      'pre-spec-row__price-line',
      'pre-spec-row__deadline',
      'pre-spec-row__download',
    ])
  })

  it('[02.10-1] 배정예산 이름과 금액은 한 줄(같은 요소) 안에 있고, 이름이 금액보다 앞이다', () => {
    const w = mountRow()
    const line = w.find('.pre-spec-row__price-line')
    expect(line.find('.pre-spec-row__price-label').text()).toBe('배정예산')
    expect(line.find('.pre-spec-row__price').text()).toBe('2억 5,000만원')
    expect(line.text().replace(/\s+/g, '')).toBe('배정예산2억5,000만원')
  })

  it('[02.10-2] 가운데 칸에는 내려받기가 없고 제목 · 기관만 남는다', () => {
    const w = mountRow({ matchedKeywords: undefined })
    const main = w.find('.pre-spec-row__main')
    expect(main.find('a.pre-spec-row__download').exists()).toBe(false)
    expect([...main.element.children].map((el) => el.tagName)).toEqual(['H3', 'P'])
  })

  it('[02.10-1] 배정예산이 없으면 「금액 미공개」만 한 줄로 두고 이름은 없다. 의견 마감 · 내려받기는 그대로', () => {
    const w = mountRow({ preSpec: { ...PRE_SPEC, budgetAmount: null } })
    const line = w.find('.pre-spec-row__price-line')
    expect(line.find('.pre-spec-row__price-label').exists()).toBe(false)
    expect(line.text()).toBe('금액 미공개')
    const lines = w.find('.pre-spec-row__right').element.children
    expect([...lines].map((el) => el.className.split(' ')[0])).toEqual([
      'pre-spec-row__price-line',
      'pre-spec-row__deadline',
      'pre-spec-row__download',
    ])
  })

  it('[02.10-1] 첨부가 없으면 내려받기 줄이 없고 오른쪽은 두 줄이다', () => {
    const w = mountRow({ preSpec: { ...PRE_SPEC, attachmentUrl: null } })
    expect(w.find('a.pre-spec-row__download').exists()).toBe(false)
    const lines = w.find('.pre-spec-row__right').element.children
    expect([...lines].map((el) => el.className.split(' ')[0])).toEqual([
      'pre-spec-row__price-line',
      'pre-spec-row__deadline',
    ])
  })
})

// 12/17 예진 결정 10: 화면 낭독기가 「배정예산」과 금액을 붙여 읽지 않게 두 글자 사이에 공백 하나를 둔다 (눈에 보이는 간격은 그대로)
describe('PreSpecRow 배정예산 낭독 공백 (FR-MATCH-02.10)', () => {
  it('줄의 글자는 「배정예산 6억 4,500만원」처럼 이름과 금액 사이가 공백 하나로 나뉜다', () => {
    const w = mountRow({ preSpec: { ...PRE_SPEC, budgetAmount: 645000000 } })
    expect(w.find('.pre-spec-row__price-line').element.textContent).toBe('배정예산 6억 4,500만원')
  })

  it('배정예산이 없으면 「금액 미공개」만 있고 앞뒤에 공백이 없다', () => {
    const w = mountRow({ preSpec: { ...PRE_SPEC, budgetAmount: null } })
    expect(w.find('.pre-spec-row__price-line').element.textContent).toBe('금액 미공개')
  })
})
