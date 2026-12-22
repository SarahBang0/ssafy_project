import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import { useChatStore } from '@/stores/chat'
import PreSpecDetailView from '@/views/PreSpecDetailView.vue'

// FR-PRESPEC-01 사전규격 상세
vi.mock('@/api/http', () => ({
  default: { get: vi.fn(), post: vi.fn(), delete: vi.fn(), patch: vi.fn() },
}))

const get = vi.mocked(http.get)

const detail = (over = {}) => ({
  preSpecNo: 'R26BD00271675',
  title: '2027 스마트 민원 안내 시스템 구축',
  orderAgencyName: '서울특별시교육청',
  demandAgencyName: '서울특별시교육청',
  budgetAmount: 132000000,
  opinionCloseAt: '2099-12-06T18:00:00+09:00',
  registeredAt: '2026-12-01T09:00:00+09:00',
  bidNoticeNos: [],
  attachments: [{ fileName: null, url: 'https://example.com/a.hwp' }],
  deliveryDays: 180,
  deliveryDeadline: null,
  collectedAt: '2026-12-04T09:00:00+09:00',
  watched: false,
  memo: null,
  ...over,
})

let wrapper
async function mountAt() {
  const stub = { template: '<div />' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/pre-specs/:preSpecNo', name: 'pre-spec-detail', component: PreSpecDetailView },
      { path: '/bids/:bidNo', component: stub },
      { path: '/recommended/pre-specs', component: stub },
    ],
  })
  await router.push('/pre-specs/R26BD00271675')
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}

describe('FR-PRESPEC-01 사전규격 상세', () => {
  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('제목·정보 요약·첨부(순번 이름)를 보이고, 본공고가 없으면 알림 안내를 보인다', async () => {
    get.mockImplementation((url) =>
      Promise.resolve(url.endsWith('/checklist') ? { checklist: null } : detail()),
    )
    await mountAt()

    expect(get).toHaveBeenCalledWith('/pre-specs/R26BD00271675')
    expect(wrapper.find('h1').text()).toBe('2027 스마트 민원 안내 시스템 구축')
    expect(wrapper.text()).toContain('1억 3,200만원')
    expect(wrapper.text()).toContain('계약일부터 180일')
    // FR-BID-03.14: 이름 없는 첨부는 「사전규격서 n」
    expect(wrapper.text()).toContain('사전규격서 1')
    expect(wrapper.text()).not.toContain('첨부 파일 1')
    // FR-PRESPEC-01.10: 「본공고가 올라오면 알려 드립니다」 안내 줄은 없앴다
    expect(wrapper.text()).not.toContain('본공고가 올라오면')
  })

  it('BUG-1769: 되돌아가기 버튼의 글자는 「뒤로」다', async () => {
    get.mockImplementation((url) =>
      Promise.resolve(url.endsWith('/checklist') ? { checklist: null } : detail()),
    )
    await mountAt()

    expect(wrapper.get('button.pre-spec-back').text()).toBe('뒤로')
  })

  it('본공고가 있으면 공고 상세 링크를 보인다', async () => {
    get.mockImplementation((url) =>
      Promise.resolve(
        url.endsWith('/checklist') ? { checklist: null } : detail({ bidNoticeNos: ['R26BK01'] }),
      ),
    )
    await mountAt()

    expect(wrapper.find('a[href="/bids/R26BK01"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('본공고 올라옴')
  })

  it('FR-PRESPEC-01.9: 화면 전체를 공통 종이 배경 부품으로 감싼다', async () => {
    get.mockImplementation((url) =>
      Promise.resolve(url.endsWith('/checklist') ? { checklist: null } : detail()),
    )
    await mountAt()

    const paper = wrapper.find('.ui-paper')
    expect(paper.exists()).toBe(true)
    expect(paper.find('.page-body h1').exists()).toBe(true)
  })

  it('없는 사전규격이면 안내를 보인다', async () => {
    get.mockRejectedValue(new ApiError({ code: 'PRE_SPEC_NOT_FOUND', status: 404, message: 'x' }))
    await mountAt()

    expect(wrapper.text()).toContain('사전규격을 찾을 수 없습니다')
  })
})

// FR-BID-03.15 (디자이너 검수): 사전규격 상세도 공고 상세와 같은 공용 「AI 분석」 버튼. 누르면 챗봇 창이 열린다
describe('AI 분석 버튼 (FR-BID-03.15)', () => {
  beforeEach(() => get.mockReset())
  afterEach(() => wrapper?.unmount())

  it('「AI 분석」 공용 버튼이 하나 있고, 누르면 챗봇 창이 열린다', async () => {
    get.mockImplementation((url) =>
      Promise.resolve(String(url).endsWith('/checklist') ? { checklist: null } : detail()),
    )
    await mountAt()

    const buttons = wrapper.findAll('.ui-ai-btn')
    expect(buttons).toHaveLength(1)
    expect(buttons[0].text()).toBe('AI 분석')

    await buttons[0].trigger('click')
    expect(useChatStore().open).toBe(true)
  })
})

// FR-PRESPEC-01.8 (배포 검수 2차 D5 · P9): 본공고 소식 · 칩 둘 · 정보 상자 · 기관 이름 · 첨부 줄 목록
describe('배포 검수 2차 (FR-PRESPEC-01.8)', () => {
  const open = (over = {}) => {
    get.mockImplementation((url) =>
      Promise.resolve(String(url).endsWith('/checklist') ? { checklist: null } : detail(over)),
    )
    return mountAt()
  }

  beforeEach(() => get.mockReset())
  afterEach(() => wrapper?.unmount())

  // FR-PRESPEC-01.10: 띠 · 안내 줄을 없애고 제목 옆 알약으로 바꿨다 (기존 두 테스트를 요구사항 변경에 맞게 고침)
  it('본공고가 없으면 알약 · 띠 · 안내 줄이 없고 D-day 칩이 있다', async () => {
    await open()

    expect(wrapper.find('.pre-spec-pill').exists()).toBe(false)
    expect(wrapper.find('.pre-spec-news').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('본공고가 올라오면 알려 드립니다')
    expect(wrapper.findAll('.ui-chip')[0].text()).toMatch(/^D-\d+$/)
  })

  it('본공고가 있으면 제목 옆 알약이 첫 번호의 공고 상세로 가고 D-day 칩 · 띠 · 맨 아래 「본공고」 구역은 없다', async () => {
    await open({ bidNoticeNos: ['R26BK01', 'R26BK02'] })

    const pill = wrapper.get('a.pre-spec-pill')
    expect(pill.text()).toBe('본공고 올라옴 →')
    expect(pill.attributes('href')).toBe('/bids/R26BK01')
    expect(pill.attributes('aria-label')).toBe('본공고 올라옴, 본공고 상세로 이동')
    // 알약은 제목 바로 뒤, 같은 글 흐름
    expect(wrapper.get('h1').element.nextElementSibling).toBe(pill.element)
    expect(wrapper.get('h1').text()).toBe('2027 스마트 민원 안내 시스템 구축')
    expect(wrapper.findAll('.ui-chip').map((chip) => chip.text())).toEqual(['사전규격'])
    expect(wrapper.find('.pre-spec-news').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('본공고가 올라왔습니다')
    expect(wrapper.find('section[aria-label="본공고"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('공고 R26BK01 보기')
  })

  // FR-BID-01.66 4차-1: 600 미만은 제목 아래에 있어, 초점도 하트 · AI 분석 다음에 간다
  it('600 미만에서는 본공고 알약이 하트 · AI 분석 묶음 다음에 하나만 있다', async () => {
    const before = window.innerWidth
    window.innerWidth = 360
    window.dispatchEvent(new Event('resize'))
    try {
      await open({ bidNoticeNos: ['R26BK01'] })

      expect(wrapper.findAll('a.pre-spec-pill')).toHaveLength(1)
      expect(wrapper.get('.pre-spec-head__actions').element.nextElementSibling).toBe(
        wrapper.get('a.pre-spec-pill').element,
      )
    } finally {
      window.innerWidth = before
      window.dispatchEvent(new Event('resize'))
    }
  })

  it('칩은 D-day 먼저, 사전규격 다음 둘뿐이고 「의견 」 접두어·마감 글자가 없다', async () => {
    await open()

    const chips = wrapper.findAll('.ui-chip').map((chip) => chip.text())
    expect(chips).toHaveLength(2)
    expect(chips[0]).toMatch(/^D-\d+$/)
    expect(chips[1]).toBe('사전규격')
  })

  it('정보 상자: 위 줄 배정예산과 기준 시각, 아래 3칸은 날짜(D-day 글자 없음)이고 발주기관 칸이 없다', async () => {
    await open()

    const box = wrapper.get('.pre-spec-summary')
    expect(box.get('.pre-spec-summary__budget').text()).toBe('1억 3,200만원')
    expect(box.get('.pre-spec-summary__collected').text()).toBe('12/04 09:00 수집 · 실시간 아님')
    const cells = box.findAll('.pre-spec-summary__date').map((cell) => cell.text())
    // 공고 상세와 같은 모양(formatDateTime): 올해가 아니면 앞에 연도가 붙는다. 의견 마감은 시각까지 보인다.
    expect(cells).toHaveLength(3)
    expect(cells[0]).toMatch(/^공개일(2026\/)?12\/01 \(화\) 09:00$/)
    expect(cells[1]).toBe('의견 마감2099/12/06 (일) 18:00')
    expect(cells[2]).toBe('납품 기한계약일부터 180일')
    expect(box.text()).not.toContain('발주기관')
    expect(box.text()).not.toMatch(/D-\d/)
  })

  it('값이 없으면 「정보 없음」 · 「마감일 미정」이다', async () => {
    await open({
      budgetAmount: null,
      registeredAt: null,
      opinionCloseAt: null,
      deliveryDays: null,
      collectedAt: null,
    })

    const box = wrapper.get('.pre-spec-summary')
    expect(box.get('.pre-spec-summary__budget').text()).toBe('정보 없음')
    expect(box.get('.pre-spec-summary__collected').text()).toBe('-')
    expect(box.findAll('.pre-spec-summary__value').map((v) => v.text())).toEqual([
      '정보 없음',
      '마감일 미정',
      '정보 없음',
    ])
  })

  it('기관 이름은 수요기관 하나만 한 번 보이고(없으면 발주기관), 링크는 없다', async () => {
    await open({ demandAgencyName: '수요기관 A', orderAgencyName: '발주기관 B' })
    expect(wrapper.findAll('.pre-spec-agency')).toHaveLength(1)
    expect(wrapper.get('.pre-spec-agency').text()).toBe('수요기관 A')
    expect(wrapper.get('.pre-spec-agency').find('a').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('발주기관 B')
    wrapper.unmount()

    await open({ demandAgencyName: null, orderAgencyName: '발주기관 B' })
    expect(wrapper.get('.pre-spec-agency').text()).toBe('발주기관 B')
  })

  it('찜 하트가 AI 버튼 왼쪽, 같은 제목 줄 오른쪽에 있다', async () => {
    await open()

    const actions = wrapper.get('.pre-spec-head__actions')
    expect(actions.element.children[0].classList.contains('ui-heart')).toBe(true)
    expect(actions.element.children[1].classList.contains('ui-ai-btn')).toBe(true)
  })

  it('첨부는 줄마다 파일 이름과 내려받기 링크이고, 없으면 안내 한 줄이다', async () => {
    await open({
      attachments: [
        { fileName: '사전규격서.hwp', url: 'https://example.com/a.hwp' },
        { fileName: '위험.hwp', url: 'javascript:alert(1)' },
      ],
    })

    const rows = wrapper.findAll('.pre-spec-files__item')
    expect(rows).toHaveLength(1)
    expect(rows[0].get('.pre-spec-files__name').text()).toBe('사전규격서.hwp')
    const link = rows[0].get('a.pre-spec-files__download')
    expect(link.attributes('href')).toBe('https://example.com/a.hwp')
    expect(link.attributes('aria-label')).toBe('사전규격서.hwp 내려받기 (새 탭)')
    wrapper.unmount()

    await open({ attachments: [] })
    expect(wrapper.findAll('.pre-spec-files__item')).toHaveLength(0)
    expect(wrapper.get('.pre-spec-files').text()).toBe('첨부 문서가 없습니다')
  })
})

describe('FR-BID-01.66 12 · 13번 사전규격 상세 기관 카드', () => {
  const open = (agencyCode, agencyResponse) => {
    get.mockImplementation((url) => {
      if (url.startsWith('/agencies/')) return agencyResponse()
      return Promise.resolve(
        url.endsWith('/checklist') ? { checklist: null } : detail({ agencyCode }),
      )
    })
    return mountAt()
  }

  beforeEach(() => {
    get.mockReset()
  })
  afterEach(() => wrapper?.unmount())

  it('agencyCode가 있으면 기관 상세 링크가 있는 카드가 이름 줄을 대신한다', async () => {
    await open('7010000', () => Promise.resolve({ agencyName: '서울특별시교육청' }))

    const card = wrapper.get('[data-testid="bid-agency-card"]')
    expect(card.get('a').attributes('href')).toBe('/agencies/7010000')
    expect(card.text()).toContain('기관 정보 펼치기')
    expect(card.text()).not.toContain('공고번호')
    expect(wrapper.find('.pre-spec-agency').exists()).toBe(false)
  })

  it('agencyCode가 null이면 기관 API를 부르지 않고 이름만 보인다', async () => {
    await open(null, () => Promise.resolve({ agencyName: '부르면 안 됨' }))

    expect(get.mock.calls.filter(([url]) => url.startsWith('/agencies/'))).toHaveLength(0)
    expect(wrapper.find('[data-testid="bid-agency-card"]').exists()).toBe(false)
    expect(wrapper.get('.pre-spec-agency').text()).toBe('서울특별시교육청')
  })

  it('기관 API가 실패하면 이름이 그대로 남는다', async () => {
    await open('7010000', () => Promise.reject(new ApiError({ code: 'X', status: 404 })))

    expect(wrapper.find('[data-testid="bid-agency-card"]').exists()).toBe(false)
    expect(wrapper.get('.pre-spec-agency').text()).toBe('서울특별시교육청')
  })
})
