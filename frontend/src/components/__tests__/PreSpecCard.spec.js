import { describe, expect, it, vi } from 'vitest'
import { RouterLinkStub, mount } from '@vue/test-utils'

import PreSpecCard from '@/components/PreSpecCard.vue'

// FR-MATCH-02.6 M1(1.5차): 「n개 일치」와 칩 묶음이 윗줄 · 수요기관 아래에서 사업명 바로 위 한 줄로 옮겨 위치 기대값을 고침 (개수 · 0개면 없음은 그대로).
// 체크리스트 FR-MATCH-01.17 1~6. 7(360px 줄바꿈)은 화면 확인.
const NOW = new Date('2026-12-02T10:00:00+09:00')

const samplePreSpec = {
  preSpecNo: 'PS2026120001',
  title: '2026년 스마트 민원 안내 시스템 구축 사업',
  demandAgencyName: '○○광역시 ○○구',
  budgetAmount: 250000000,
  opinionCloseAt: '2026-12-04T18:00:00+09:00',
  registeredAt: '2026-11-25T09:30:00+09:00',
  attachmentUrl: 'https://example.go.kr/spec/PS2026120001.hwp',
  watched: false,
}

function mountCard(overrides = {}, props = {}) {
  return mount(PreSpecCard, {
    props: { preSpec: { ...samplePreSpec, ...overrides }, now: NOW, ...props },
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

const heart = (wrapper) => wrapper.find('.pre-spec-card__heart')
const message = (wrapper) => wrapper.find('[data-testid="watch-message"]')

describe('PreSpecCard', () => {
  it('[1] 사업명·수요기관·배정예산·의견 마감 줄·칩·하트를 보여 주고 사업명은 사전규격 상세 링크다', () => {
    const wrapper = mountCard()

    expect(wrapper.find('h3').text()).toBe('2026년 스마트 민원 안내 시스템 구축 사업')
    expect(wrapper.text()).toContain('○○광역시 ○○구')
    expect(wrapper.text()).toContain('배정예산 2억 5,000만원')
    expect(wrapper.text()).toContain('의견 마감 12/04 (금)')
    expect(wrapper.find('[data-testid="dday-chip"]').text()).toBe('의견 D-2')
    expect(heart(wrapper).exists()).toBe(true)
    // FR-PRESPEC-01: 상세 화면이 생겨 제목이 링크가 됐다
    expect(wrapper.find('h3 a').exists()).toBe(true)
    expect(wrapper.find('.pre-spec-card__download').attributes('href')).toBe(
      samplePreSpec.attachmentUrl,
    )
  })

  it('[1] registeredAt은 어떤 모양으로도 보이지 않는다', () => {
    const wrapper = mountCard()

    expect(wrapper.text()).not.toContain('11/25')
    expect(wrapper.text()).not.toContain('2026-11-25')
    expect(wrapper.text()).not.toContain('등록')
  })

  it('[1] 첨부가 없는 카드의 링크는 제목 하나뿐이다', () => {
    const wrapper = mountCard({ attachmentUrl: null })

    expect(wrapper.findAll('a')).toHaveLength(1)
  })

  it('now를 주지 않으면 현재 시각으로 칩과 마감 줄을 만든다', () => {
    vi.useFakeTimers()
    vi.setSystemTime(NOW)
    try {
      const wrapper = mount(PreSpecCard, { props: { preSpec: samplePreSpec } })

      expect(wrapper.find('[data-testid="dday-chip"]').text()).toBe('의견 D-2')
    } finally {
      vi.useRealTimers()
    }
  })

  it.each([
    [250000000, '배정예산 2억 5,000만원'],
    [0, '금액 미공개'],
    [1, '금액 미공개'],
    [null, '금액 미공개'],
  ])('[2] budgetAmount %s이면 「%s」', (budgetAmount, expected) => {
    const wrapper = mountCard({ budgetAmount })

    expect(wrapper.text()).toContain(expected)
  })

  it('[3] 의견 마감 12/04 18:00이면 「의견 마감 12/04 (금)」과 「의견 D-2」 칩이다', () => {
    const wrapper = mountCard({ opinionCloseAt: '2026-12-04T18:00:00+09:00' })

    expect(wrapper.text()).toContain('의견 마감 12/04 (금)')
    expect(wrapper.find('[data-testid="dday-chip"]').text()).toBe('의견 D-2')
  })

  it('[3] opinionCloseAt이 null이면 「마감일 미정」이고 칩이 없다', () => {
    const wrapper = mountCard({ opinionCloseAt: null })

    expect(wrapper.text()).toContain('마감일 미정')
    expect(wrapper.find('[data-testid="dday-chip"]').exists()).toBe(false)
    expect(wrapper.find('.v-chip').exists()).toBe(false)
  })

  it('[4] 웹 주소면 「사전규격서 내려받기」 링크가 그 주소로 새 탭에 열린다', () => {
    const wrapper = mountCard({ attachmentUrl: 'https://example.go.kr/spec/a.hwp' })

    const link = wrapper.find('a.pre-spec-card__download')
    expect(link.text()).toContain('사전규격서 내려받기')
    expect(link.attributes('href')).toBe('https://example.go.kr/spec/a.hwp')
    expect(link.attributes('target')).toBe('_blank')
    expect(link.attributes('rel')).toBe('noopener noreferrer')
  })

  it.each([[null], ['ftp://example.go.kr/a.hwp'], ['']])(
    '[4] attachmentUrl이 %j이면 내려받기 링크가 없다',
    (attachmentUrl) => {
      const wrapper = mountCard({ attachmentUrl })

      expect(wrapper.find('a.pre-spec-card__download').exists()).toBe(false)
      expect(wrapper.text()).not.toContain('사전규격서 내려받기')
    },
  )

  it('[5] watched를 안 주면 항목의 watched를 따른다 (빈 하트·찜하기 / 찬 하트·찜 해제)', () => {
    const notWatched = mountCard({ watched: false })
    expect(heart(notWatched).attributes('aria-label')).toBe('찜하기')
    expect(heart(notWatched).find('.mdi-heart-outline').exists()).toBe(true)

    const watched = mountCard({ watched: true })
    expect(heart(watched).attributes('aria-label')).toBe('찜 해제')
    expect(heart(watched).find('.mdi-heart').exists()).toBe(true)
    expect(heart(watched).find('.mdi-heart-outline').exists()).toBe(false)
  })

  it.each([
    [false, true, '찜 해제'],
    [true, false, '찜하기'],
  ])('[5] 항목 watched=%s여도 watched 속성 %s가 우선해 「%s」다', (item, prop, label) => {
    const wrapper = mountCard({ watched: item }, { watched: prop })

    expect(heart(wrapper).attributes('aria-label')).toBe(label)
  })

  it.each([
    [true, 'true'],
    [false, undefined],
  ])('[5] watchBusy가 %s이면 aria-busy는 %s다', (watchBusy, expected) => {
    const wrapper = mountCard({}, { watchBusy })

    expect(heart(wrapper).attributes('aria-busy')).toBe(expected)
  })

  it('[5] watchMessage를 주면 하트 옆 자리에 보이고 null이면 자리는 남고 비어 있다', async () => {
    const wrapper = mountCard({}, { watchMessage: '찜하지 못했어요' })
    expect(message(wrapper).text()).toBe('찜하지 못했어요')
    expect(message(wrapper).attributes('aria-live')).toBe('polite')

    await wrapper.setProps({ watchMessage: null })
    expect(message(wrapper).exists()).toBe(true)
    expect(message(wrapper).text()).toBe('')
  })

  it('[5] 하트를 누르면 toggle-watch가 preSpecNo와 함께 한 번만 올라온다', async () => {
    const wrapper = mountCard()

    await heart(wrapper).trigger('click')

    expect(wrapper.emitted('toggle-watch')).toEqual([['PS2026120001']])
  })

  it('[5] 내려받기 링크를 눌러도 toggle-watch는 올라오지 않는다', async () => {
    const wrapper = mountCard()

    await wrapper.find('a.pre-spec-card__download').trigger('click')

    expect(wrapper.emitted('toggle-watch')).toBeUndefined()
  })

  it('[6] demandAgencyName이 null이면 수요기관 글자만 빠지고 나머지는 그대로다', () => {
    const wrapper = mountCard({ demandAgencyName: null })

    expect(wrapper.find('.pre-spec-card__agency').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('○○광역시')
    expect(wrapper.find('h3').text()).toBe('2026년 스마트 민원 안내 시스템 구축 사업')
    expect(wrapper.text()).toContain('배정예산 2억 5,000만원')
    expect(wrapper.text()).toContain('의견 마감 12/04 (금)')
    expect(wrapper.find('[data-testid="dday-chip"]').text()).toBe('의견 D-2')
    expect(wrapper.find('a.pre-spec-card__download').attributes('href')).toBe(
      samplePreSpec.attachmentUrl,
    )
    expect(heart(wrapper).exists()).toBe(true)
  })
})

// FR-MATCH-02.5: 윗줄 「n개 일치」(n = 맞은 키워드 칩 개수), 수요기관 줄 다음에 칩 묶음 → 02.6 M1: 둘 다 사업명 바로 위 한 줄
describe('PreSpecCard 맞은 키워드 칩 (FR-MATCH-02.5)', () => {
  it('「n개 일치」와 칩 묶음은 사업명 바로 위 한 줄에 있고, 윗줄 D-day 칩 옆에는 없다 (02.6 M1)', () => {
    const wrapper = mountCard({}, { matchedKeywords: ['AI', '클라우드'] })

    const top = wrapper.find('[data-testid="dday-chip"]').element.parentElement
    expect(top.textContent).not.toContain('개 일치')
    const match = wrapper.find('.pre-spec-card__match')
    expect(match.element.nextElementSibling.tagName).toBe('H3')
    expect(match.text().replace(/\s+/g, '')).toContain('2개일치')
    expect(wrapper.find('.pre-spec-card__score-num').text()).toBe('2')
    expect(match.find('.matched-chips').exists()).toBe(true)
    expect(
      wrapper.findAll('.matched-chips [role="listitem"]').map((c) => c.attributes('title')),
    ).toEqual(['AI', '클라우드'])
  })

  it('수요기관이 없고 의견 마감도 없어도 「n개 일치」와 칩이 보이고, 키가 없으면 둘 다 없다', () => {
    const wrapper = mountCard(
      { demandAgencyName: null, opinionCloseAt: null },
      { matchedKeywords: ['AI'] },
    )

    expect(wrapper.find('[data-testid="dday-chip"]').exists()).toBe(false)
    expect(wrapper.find('.pre-spec-card__score').text().replace(/\s+/g, '')).toBe('1개일치')
    expect(wrapper.findAll('.matched-chips [role="listitem"]')).toHaveLength(1)

    const none = mountCard()
    expect(none.find('.pre-spec-card__score').exists()).toBe(false)
    expect(none.find('.matched-chips').exists()).toBe(false)
  })
})
