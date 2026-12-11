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

describe('PreSpecRow (FR-MATCH-02.7 R1)', () => {
  it('[R1] 왼쪽은 D-day 하나, 가운데는 「n개 일치」 · 칩 / 사업명 / 기관 / 내려받기, 오른쪽은 배정예산 · 의견 마감 · 하트다', () => {
    const w = mountRow()

    // 왼쪽: 「의견」 글자 없이 「D-2」 하나
    expect(w.find('.pre-spec-row__left').text()).toBe('D-2')
    // 가운데: 일치 줄이 사업명보다 앞, 사업명은 상세 링크, 그 아래 기관 · 내려받기
    const main = w.find('.pre-spec-row__main')
    expect(main.find('.pre-spec-row__score').text().replace(/\s+/g, '')).toBe('2개일치')
    expect(
      main.findAll('.matched-chips [role="listitem"]').map((c) => c.attributes('title')),
    ).toEqual(['AI', '클라우드'])
    expect(main.find('h3 a').attributes('href')).toBe('/pre-specs/PS2026120001')
    expect(main.find('h3').text()).toBe('스마트 행정 시스템 구축 사전규격')
    expect(main.find('.pre-spec-row__meta').text()).toBe('○○광역시')
    const download = main.find('a.pre-spec-row__download')
    expect(download.text()).toBe('사전규격서 내려받기')
    expect(download.attributes('href')).toBe('https://example.com/spec.hwp')
    expect(download.attributes('target')).toBe('_blank')
    expect(download.attributes('rel')).toContain('noopener')
    // 오른쪽: 배정예산 라벨 + 금액, 의견 마감, 찜 하트
    expect(w.find('.pre-spec-row__price-label').text()).toBe('배정예산')
    expect(w.find('.pre-spec-row__price').text()).toBe('2억 5,000만원')
    expect(w.find('.pre-spec-row__deadline').text()).toBe('의견 마감 12/12 (토)')
    expect(w.find('.pre-spec-row__heart').attributes('aria-label')).toBe('찜하기')
  })
})
