import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { RouterLinkStub, flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import * as api from '@/api/qualification'
import BidQualification from '@/components/biddetail/BidQualification.vue'
import qualificationSource from '@/components/biddetail/BidQualification.vue?raw'
import { useAuthStore } from '@/stores/auth'

import { EXPLAIN_DONE, QUALIFICATION } from './qualificationFixtures'

// FR-BID-06.9·06.10 자격 검사 구역. API는 서버 06.4·06.7·06.8 모양의 응답(qualificationFixtures.js)을 돌려주게
// 바꿔 끼운다 (06.10에서 가짜 데이터 파일을 걷어 내 예전 목 값을 옮김). AI 설명은 2초마다 조회해 가짜 시계로 넘긴다.
vi.mock('@/api/qualification', async () => {
  const fx = await import('./qualificationFixtures')
  return {
    getQualification: vi.fn(async (bidNo) => ({
      ...structuredClone(fx.QUALIFICATION),
      bidNoticeNo: bidNo,
    })),
    requestQualificationExplain: vi.fn(async () => structuredClone(fx.EXPLAIN_ACCEPTED)),
    getQualificationQuestion: vi.fn(async (id) => ({
      ...structuredClone(fx.EXPLAIN_DONE),
      questionId: id,
    })),
  }
})

let wrapper
async function mountSection(loggedIn = true, slots = {}) {
  if (loggedIn) {
    useAuthStore().setLogin({ accessToken: 'a', member: { companyName: '(주)한빛소프트' } })
  }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/bids/R1')
  wrapper = mount(BidQualification, {
    props: { bidNo: 'R1' },
    slots,
    global: { plugins: [router], stubs: { RouterLink: RouterLinkStub } },
  })
  await flushPromises()
}
// FR-BID-06.12: 항목 칸에 이름 아래 근거(「나라장터」 · 「AI」)가 붙어 이름만 읽는다. AI 표시는 근거 줄로 옮겼다.
// FR-MYPAGE-01.16 3번: 공고문 쪽수는 「근거」 칸(.qualification__pages)에만 있어 쪽수 기대값을 그 칸으로 옮겼다.
// FR-BID-06.14: AI 설명을 기다리는 동안 맨 아래 「읽는 중」 줄이 생겼다. 판정 줄만 보는 아래 도우미는 그 줄을 빼고,
// 그 줄은 「FR-BID-06.14」 묶음에서 따로 본다
const judgedRows = () => wrapper.findAll('tbody tr:not(.qualification__row--pending)')
const rowTexts = () => judgedRows().map((row) => row.find('.qualification__name').text())
const sources = () => judgedRows().map((row) => row.find('.qualification__source').text())
const pageCells = () => judgedRows().map((row) => row.find('.qualification__pages').text())
const statuses = () => judgedRows().map((row) => row.find('.qualification__status').text())
// FR-MYPAGE-01.33: 「n개 항목 중」 줄과 판정별 개수 배지 3개의 글자
const summary = () => [
  wrapper.find('.qualification__total').text(),
  ...wrapper.findAll('.qualification__count').map((badge) => badge.text()),
]
const judged = (overrides) => ({ ...structuredClone(QUALIFICATION), ...overrides })
const done = (overrides) => ({ ...structuredClone(EXPLAIN_DONE), ...overrides })

describe('FR-BID-06 우리 회사 자격 검사', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    vi.mocked(api.requestQualificationExplain).mockClear()
    vi.mocked(api.getQualificationQuestion).mockClear()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  it('비로그인이면 검사하지 않고 로그인 안내를 보인다', async () => {
    await mountSection(false)

    expect(wrapper.text()).toContain('로그인하면')
    // FR-BID-01.66 4차-2: 버튼 대신 글자 링크, 로그인하면 이 화면으로 돌아온다
    const login = wrapper.getComponent('.qualification__login')
    expect(login.text()).toBe('로그인하러 가기')
    expect(login.props('to')).toEqual({ path: '/login', query: { redirect: '/bids/R1' } })
    expect(wrapper.find('table').exists()).toBe(false)
  })

  it('서버 판정 표가 먼저 보이고, 설명을 접수한 뒤 2초 뒤 조회해 AI 줄을 붙인다', async () => {
    await mountSection()

    expect(rowTexts()).toEqual(['지역 제한', '면허'])
    // FR-BID-06.14 2번: 표 아래 한 줄 「AI가 공고문에서 다른 자격 항목을 찾는 중입니다」를 표 안 AI 줄로 바꿨다
    expect(wrapper.find('[data-testid="qualification-ai-pending"]').text()).toContain(
      'AI가 공고문을 읽는 중입니다',
    )
    expect(api.requestQualificationExplain).toHaveBeenCalledTimes(1)
    expect(api.getQualificationQuestion).not.toHaveBeenCalled()

    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(api.getQualificationQuestion).toHaveBeenCalledWith(9001)
    // FR-BID-06.12: 줄 순서가 미충족 → 확인 필요 → 충족이 되고 줄 배경 대신 판정 칩으로만 구분해 기대값을 고침
    expect(rowTexts()).toEqual(['직접생산확인증명서', '지역 제한', '면허', '기업 규모'])
    expect(statuses()).toEqual(['미충족', '확인 필요', '확인 필요', '확인 필요'])
    expect(sources()).toEqual(['AI', '나라장터', '나라장터', 'AI'])
    expect(pageCells()).toEqual(['6쪽', '-', '-', '5쪽'])
    expect(wrapper.find('.qualification__overall').text()).toBe('확인 필요')
    expect(summary()).toEqual(['4개 항목 중', '충족 0', '확인 필요 3', '미충족 1'])
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(false)
    // FR-BID-06.12: 안내 문구를 한 줄로 합쳐 AI 안내는 그 줄의 끝 조각이 됨
    // FR-BID-03.22: 안내 줄에서 「나라장터 제한 조건 …」 · 「지역 · 면허 …」가 빠져 AI 안내만 남아 앞의 「· 」를 뺐다
    expect(wrapper.find('[data-testid="qualification-ai-note"]').text()).toBe(
      'AI 항목은 공고문 원문을 확인해 주십시오',
    )
  })

  it('AI 설명이 실패해도 서버 판정 표는 그대로이고 다시 받을 수 있다', async () => {
    vi.mocked(api.getQualificationQuestion).mockResolvedValueOnce({
      questionId: 9001,
      status: 'FAILED',
      errorCode: 'AI_SERVER_ERROR',
    })
    await mountSection()
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    // FR-BID-06.14 4번 12/17 바뀜(4-1): AI가 실패하면 AI 줄을 넣지 않고(서버 판정 표 그대로), 표 아래 빨간 안내 대신 회색 한 줄 + 「다시 확인」을 둔다
    expect(rowTexts()).toEqual(['지역 제한', '면허'])
    expect(wrapper.find('[data-testid="qualification-explain-note"]').text()).toContain(
      '기업 규모 · 실적 같은 조건은 AI가 확인하지 못했습니다',
    )
    expect(wrapper.find('[data-testid="qualification-ai-note"]').exists()).toBe(false)

    await wrapper.find('.qualification__explain-again').trigger('click')
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(api.requestQualificationExplain).toHaveBeenCalledTimes(2)
    expect(rowTexts()).toHaveLength(4)
  })

  it('취소된 공고면 안내를 보이고, 제한 조건 기준 시각을 보인다', async () => {
    vi.mocked(api.getQualification).mockResolvedValueOnce(judged({ canceled: true }))
    await mountSection()

    expect(wrapper.find('[data-testid="qualification-canceled"]').text()).toBe(
      '취소된 공고입니다 · 마지막 차수 기준으로 판정했습니다',
    )
    // FR-BID-03.22 5번: 제한 조건 기준 시각은 표 아래 줄이 아니라 「자격 검사」 제목 옆 물음표 창 안에 있다 (열어서 확인)
    expect(wrapper.find('[data-testid="qualification-collected"]').exists()).toBe(false)
    await wrapper.find('[data-testid="qualification-help-button"]').trigger('click')
    expect(wrapper.find('[data-testid="qualification-collected"]').text()).toBe(
      '나라장터 제한 조건 · 12월 7일 10:00 기준',
    )
  })

  // FR-BID-06.12: 「회사 프로필 고치기」를 줄 안에서 빼고 위 요약 상자에 한 번만 둔다 (줄마다 → 한 번으로 고침)
  // FR-BID-06.13: 링크 글자가 「회사 프로필 확인하기」 버튼 모양으로 바뀌어 찾는 글자만 고쳤다 (가는 곳 · 한 번만 · 줄 안에 없음은 그대로)
  it('「회사 프로필 확인하기」는 요약 상자에 한 번만 있고 줄 안에는 없다', async () => {
    await mountSection()

    const links = wrapper
      .findAllComponents(RouterLinkStub)
      .filter((link) => link.text().includes('회사 프로필 확인하기'))
    expect(links).toHaveLength(1)
    expect(links[0].props('to')).toBe('/company')
    expect(wrapper.find('.qualification__box--summary').element.contains(links[0].element)).toBe(
      true,
    )
    const license = wrapper.findAll('tbody tr')[1]
    expect(license.text()).toContain('회사 프로필에 면허가 없습니다')
    // FR-BID-03.16 (디자이너 검수 2차): 「확인 필요」 줄 오른쪽에 「프로필 채우기」 보조 버튼을 두라는 지시로
    // 줄 안 링크 0개 → 「프로필 채우기」 하나로 바뀌었다. 요약 상자의 「회사 프로필 확인하기」 한 번은 그대로다
    const rowLinks = license.findAllComponents(RouterLinkStub)
    expect(rowLinks.map((link) => link.text())).toEqual(['프로필 채우기'])
    expect(rowLinks[0].props('to')).toBe('/company')
  })

  it('AI 설명은 누를 때마다 새로 접수하고, 다른 질문이 진행 중(429)이면 표는 두고 안내한다', async () => {
    vi.mocked(api.requestQualificationExplain).mockRejectedValueOnce(
      Object.assign(new Error('진행 중'), { code: 'AI_QUESTION_IN_PROGRESS', status: 429 }),
    )
    await mountSection()

    // FR-BID-06.14 4-2 (12/17 바뀜): 다른 AI 질문 진행 중은 실패가 아니라 AI 줄 없이 회색 안내 한 줄만 둔다
    expect(rowTexts()).toEqual(['지역 제한', '면허'])
    expect(wrapper.find('[data-testid="qualification-explain-note"]').text()).toContain(
      '다른 AI 질문에 답하는 중입니다. 잠시 뒤 다시 확인해 주십시오',
    )
    expect(api.getQualificationQuestion).not.toHaveBeenCalled()

    await wrapper.find('.qualification__explain-again').trigger('click')
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(api.requestQualificationExplain).toHaveBeenCalledTimes(2)
    expect(api.requestQualificationExplain).toHaveBeenLastCalledWith('R1')
    expect(rowTexts()).toHaveLength(4)
  })

  it('공고서를 못 읽으면(docNotice) 서버 판정 표는 그대로이고 안내를 보인다', async () => {
    vi.mocked(api.getQualificationQuestion).mockResolvedValueOnce(
      done({ items: [], citations: [], docNotice: '공고서를 읽지 못했습니다' }),
    )
    await mountSection()
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(rowTexts()).toEqual(['지역 제한', '면허'])
    expect(wrapper.text()).toContain('공고서를 읽지 못했습니다')
    expect(wrapper.find('[data-testid="qualification-ai-note"]').exists()).toBe(false)
  })

  it('AI 줄 근거는 번호로 응답 citations에서 쪽수(location)를 찾는다', async () => {
    vi.mocked(api.getQualificationQuestion).mockResolvedValueOnce(
      done({
        items: [{ ...EXPLAIN_DONE.items[0], citations: [1, 2] }],
      }),
    )
    await mountSection()
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    // FR-MYPAGE-01.16 3번: 쪽수는 「근거」 칸에만 보이고 이름 아래는 「AI」다
    expect(pageCells()[2]).toBe('5쪽, 6쪽')
    expect(sources()[2]).toBe('AI')
  })

  describe('FR-BID-06.12 면허 방법 칩 · 안내 한 줄 · 표 역할', () => {
    const licenses = (prefix, count) =>
      Array.from({ length: count }, (_, i) => ({
        code: `${prefix}${i}`,
        name: `${prefix} 면허 ${i + 1}`,
      }))
    const twoGroups = () =>
      judged({
        license: {
          status: 'NOT_MET',
          groups: [
            { groupNo: 1, licenses: licenses('가', 5) },
            { groupNo: 2, licenses: licenses('나', 2) },
          ],
          reasons: [],
        },
      })
    const methods = () => wrapper.findAll('[data-testid="license-method"]')
    const chipTexts = (method) =>
      method.findAll('.qualification__chips > :not(button)').map((c) => c.text())

    it('[4] 묶음이 여럿이면 「아래 N가지 중 하나를 모두 갖춰야 합니다」와 방법 1 · 방법 2로 나뉜다', async () => {
      vi.mocked(api.getQualification).mockResolvedValueOnce(twoGroups())
      await mountSection()

      expect(wrapper.find('.qualification__lead').text()).toBe(
        '아래 2가지 중 하나를 모두 갖춰야 합니다',
      )
      expect(methods().map((m) => m.find('.qualification__method-name').text())).toEqual([
        '방법 1',
        '방법 2',
      ])
      expect(chipTexts(methods()[1])).toEqual(['나 면허 1', '나 면허 2'])
    })

    it('[4] 칩은 방법마다 3개까지이고 「+N」을 누르면 그 방법의 칩이 모두 보인다', async () => {
      vi.mocked(api.getQualification).mockResolvedValueOnce(twoGroups())
      await mountSection()

      expect(chipTexts(methods()[0])).toEqual(['가 면허 1', '가 면허 2', '가 면허 3'])
      const more = methods()[0].find('.qualification__more')
      expect(more.text()).toBe('+2')
      expect(methods()[1].find('.qualification__more').exists()).toBe(false)

      await more.trigger('click')

      expect(chipTexts(methods()[0])).toHaveLength(5)
      expect(methods()[0].find('.qualification__more').exists()).toBe(false)
    })

    it('[4] 묶음이 하나면 「모두 갖춰야 합니다」이고 방법 이름이 없다', async () => {
      await mountSection()

      expect(wrapper.find('.qualification__lead').text()).toBe('모두 갖춰야 합니다')
      expect(methods()).toHaveLength(1)
      expect(methods()[0].find('.qualification__method-name').exists()).toBe(false)
      expect(chipTexts(methods()[0])).toEqual(['소프트웨어사업자'])
    })

    // FR-BID-03.21 2번: 줄 바탕을 없애 「충족 줄만 --met」이 다시 「배경 클래스 없음」이 됐다. 충족 줄이 맨 뒤인 순서는 그대로 본다
    it('[1] 충족 줄은 맨 뒤이고, 줄 바탕 클래스는 어느 줄에도 없다', async () => {
      vi.mocked(api.getQualification).mockResolvedValueOnce(
        judged({ region: { status: 'MET', limits: ['서울특별시'], reasons: [] } }),
      )
      await mountSection()

      expect(rowTexts()).toEqual(['면허', '지역 제한'])
      expect(statuses()).toEqual(['확인 필요', '충족'])
      expect(judgedRows().map((row) => row.classes().join(' '))).toEqual([
        'qualification__row',
        'qualification__row',
      ])
    })

    it('[6] 안내는 한 줄(p 하나)이다', async () => {
      await mountSection()
      await vi.advanceTimersByTimeAsync(2000)
      await flushPromises()

      const note = wrapper.find('[data-testid="qualification-note"]')
      expect(note.element.tagName).toBe('P')
      // FR-BID-03.22 5번: 앞의 두 안내는 물음표 창으로 옮겨 AI 안내만 남았다
      expect(note.text()).toBe('AI 항목은 공고문 원문을 확인해 주십시오')
    })

    it('[7] 표는 table · row · rowheader · cell 역할이고 머리 칸은 네 개다', async () => {
      await mountSection()

      expect(wrapper.find('table').attributes('role')).toBe('table')
      expect(wrapper.findAll('thead th').map((th) => th.text())).toEqual([
        '항목',
        '공고 조건',
        '우리 회사',
        '판정',
      ])
      const row = wrapper.find('tbody tr')
      expect(row.attributes('role')).toBe('row')
      expect(row.find('th').attributes('role')).toBe('rowheader')
      // FR-BID-03.16: 「확인 필요」 줄이 있으면 오른쪽 「프로필 채우기」 칸이 하나 더 생긴다 (머리 칸 글자는 네 개 그대로)
      expect(row.findAll('td').map((td) => td.attributes('role'))).toEqual([
        'cell',
        'cell',
        'cell',
        'cell',
      ])
    })
  })
})

// FR-BID-03.14: 판정 상자 오른쪽(1:1)에 aside 칸(3줄 요약). aside가 없으면 판정 상자 하나만 줄에 있다.
describe('FR-BID-03.14 판정 상자 옆 aside 칸', () => {
  const ASIDE = { aside: '<section data-testid="aside">요약</section>' }
  const topChildren = () => wrapper.find('[data-testid="qualification-top"]').element.children

  afterEach(() => wrapper?.unmount())

  it('로그인: 판정 상자 바로 다음(같은 줄)에 aside가 있다', async () => {
    await mountSection(true, ASIDE)

    const children = [...topChildren()]
    expect(children).toHaveLength(2)
    expect(children[0].classList).toContain('qualification__box--summary')
    expect(children[1].dataset.testid).toBe('aside')
  })

  it('aside가 없으면 판정 상자 하나만 있다 (줄 전체를 쓴다)', async () => {
    await mountSection(true)

    const children = [...topChildren()]
    expect(children).toHaveLength(1)
    expect(children[0].classList).toContain('qualification__box--summary')
  })

  it('비로그인: 「로그인하면 …」 안내 상자 오른쪽에 aside가 있다', async () => {
    await mountSection(false, ASIDE)

    const children = [...topChildren()]
    expect(children).toHaveLength(2)
    expect(children[0].textContent).toContain('로그인하면 우리 회사가 지원할 수 있는지')
    expect(children[1].dataset.testid).toBe('aside')
  })
})

// FR-BID-06.13 (디자이너 검수) · FR-MYPAGE-01.33: 항목 수 → 판정 글자 → 개수 배지 → 「회사 프로필 확인하기」
describe('판정 상자 배치 (FR-BID-06.13)', () => {
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  it('항목 수 · 판정 글자 · 배지 · 버튼이 차례로 따로 놓이고, 옛 「고치기」 글자는 없다', async () => {
    await mountSection()

    const box = wrapper.find('.qualification__box--summary')
    const order = [...box.element.children].map((el) => el.className.split(' ')[0])
    expect(order).toEqual([
      'qualification__who-line',
      'qualification__total',
      'qualification__overall',
      'qualification__counts',
      'qualification__profile-btn',
    ])
    expect(box.find('.qualification__total').text()).toMatch(/^\d+개 항목 중$/)
    expect(box.findAll('.qualification__count').map((badge) => badge.text())).toEqual([
      expect.stringMatching(/^충족 \d+$/),
      expect.stringMatching(/^확인 필요 \d+$/),
      expect.stringMatching(/^미충족 \d+$/),
    ])
    expect(box.find('.qualification__profile-btn').text()).toBe('회사 프로필 확인하기')
    expect(wrapper.text()).not.toContain('회사 프로필 고치기')
  })

  // jsdom은 배치를 계산하지 못해 규칙이 있는지를 소스로 본다 (폭별 측정은 PR 본문)
  it('남는 높이는 제목 줄 아래로만 가고(grid 첫 줄 1fr), 배지 · 링크 글자 크기는 상자 안쪽 폭으로 줄인다 (FR-BID-01.75)', () => {
    const style = qualificationSource.slice(qualificationSource.indexOf('<style'))
    const box = style.match(/\n\.qualification__box--summary \{([^}]*)\}/)[1]

    expect(box).toMatch(/display:\s*grid/)
    expect(box).toMatch(/grid-template-rows:\s*1fr/)
    expect(box).toMatch(/container-type:\s*inline-size/)
    expect(style).toMatch(
      /@container \(max-width: 520px\) \{[\s\S]*?\.qualification__count \{[^}]*font-size: 15px/,
    )
  })
})

// FR-BID-03.16 (디자이너 검수 2차, 시안 377:5013): 판정별 줄 배경 · 「프로필 채우기」 · 근거 칸
describe('FR-BID-03.16 자격 표 프로필 채우기 · 근거 칸 (줄 바탕은 FR-BID-03.21에서 없앰)', () => {
  afterEach(() => vi.useRealTimers())

  const rowOf = (name) =>
    wrapper.findAll('tbody tr').find((row) => row.find('.qualification__name').text() === name)

  it('AI 설명이 쪽수를 주면 「근거」 칸이 생기고, 줄마다 쪽수(없으면 -)다', async () => {
    vi.useFakeTimers()
    await mountSection()
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(wrapper.findAll('thead th').map((th) => th.text())).toContain('근거')
    const pages = wrapper.findAll('tbody tr').map((row) => row.find('.qualification__pages').text())
    expect(pages).toContain('5쪽')
    expect(pages).toContain('6쪽')
    // 서버 판정(지역 · 면허) 줄은 쪽수가 없어 「-」
    expect(rowOf('면허').find('.qualification__pages').text()).toBe('-')
  })

  it('쪽수가 하나도 없으면 「근거」 칸이 없다', async () => {
    vi.useFakeTimers()
    vi.mocked(api.getQualificationQuestion).mockResolvedValueOnce(
      done({ items: EXPLAIN_DONE.items.map((item) => ({ ...item, citations: [] })) }),
    )
    await mountSection()
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(wrapper.findAll('thead th').map((th) => th.text())).not.toContain('근거')
    expect(wrapper.find('.qualification__pages').exists()).toBe(false)
  })

  // FR-BID-03.21 2번: 미충족 줄 연노랑(--not-met) 기대를 「미충족 줄도 바탕 클래스 없음」으로 고쳤다 (프로필 채우기 확인은 그대로)
  it('미충족 줄에는 프로필 채우기가 없고 바탕 클래스도 없으며, 확인 필요 줄에는 「프로필 채우기」(/company)', async () => {
    vi.useFakeTimers()
    await mountSection()
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(wrapper.find('tr.qualification__row--not-met').exists()).toBe(false)
    const notMet = judgedRows().filter(
      (row) => row.find('.qualification__status').text() === '미충족',
    )
    expect(notMet.length).toBeGreaterThan(0)
    expect(notMet.every((row) => !row.find('[data-testid="qualification-fill"]').exists())).toBe(
      true,
    )
    const unknown = rowOf('면허')
    expect(unknown.classes()).toEqual(['qualification__row'])
    expect(unknown.findComponent(RouterLinkStub).props('to')).toBe('/company')
  })

  it('확인 필요 줄이 없으면 「프로필 채우기」 칸도 없다', async () => {
    vi.mocked(api.getQualification).mockResolvedValueOnce(
      judged({
        region: { status: 'MET', limits: ['서울특별시'], reasons: [] },
        license: { status: 'MET', groups: [], reasons: [] },
      }),
    )
    vi.mocked(api.requestQualificationExplain).mockReturnValueOnce(new Promise(() => {}))
    await mountSection()

    expect(wrapper.find('[data-testid="qualification-fill"]').exists()).toBe(false)
    expect(wrapper.find('.qualification__action').exists()).toBe(false)
    // FR-BID-03.21 2번: 충족 줄 연초록 클래스(--met) 개수 기대를 충족 칩 두 개로 고쳤다
    expect(wrapper.find('tr.qualification__row--met').exists()).toBe(false)
    expect(statuses()).toEqual(['충족', '충족'])
  })
})

describe('FR-BID-03.21 판정 색 · 판정 상자', () => {
  beforeEach(() => {
    vi.useFakeTimers()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  it('[1] 판정 칩: 충족 ok ✓ · 확인 필요 warn ? · 미충족 danger ✕', async () => {
    await mountSection()
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    const chipOf = (name) =>
      judgedRows()
        .find((row) => row.find('.qualification__name').text() === name)
        .find('.qualification__verdict')
    const unknown = chipOf('면허')
    expect(unknown.classes()).toContain('ui-chip--warn')
    expect(unknown.find('.lucide-circle-question-mark').exists()).toBe(true)
    const notMet = chipOf('직접생산확인증명서')
    expect(notMet.classes()).toContain('ui-chip--danger')
    expect(notMet.find('.lucide-x').exists()).toBe(true)
    wrapper.unmount()

    vi.mocked(api.getQualification).mockResolvedValueOnce(
      judged({
        region: { status: 'MET', limits: ['서울특별시'], reasons: [] },
        license: { status: 'MET', groups: [], reasons: [] },
      }),
    )
    await mountSection()
    const met = wrapper.find('.qualification__verdict')
    expect(met.classes()).toContain('ui-chip--ok')
    expect(met.find('.lucide-check').exists()).toBe(true)
  })

  it('[2] 판정 상자는 판정 색 클래스, 「확인 중」이면 판정 색이 없다', async () => {
    await mountSection()
    const box = () => wrapper.get('[data-testid="qualification-overall-box"]')
    // AI 설명을 기다리는 동안은 「확인 중」
    expect(box().text()).toContain('확인 중')
    expect(box().classes().join(' ')).not.toMatch(/qualification__box--(ok|warn|danger)/)

    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()
    expect(box().classes()).toContain('qualification__box--warn')
    wrapper.unmount()

    vi.mocked(api.getQualification).mockResolvedValueOnce(judged({ status: 'NOT_MET' }))
    await mountSection()
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()
    expect(wrapper.get('[data-testid="qualification-overall-box"]').classes()).toContain(
      'qualification__box--danger',
    )
  })
})

describe('FR-BID-06.14 AI 줄 분석 중 · 종합 판정 「확인 중」', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    vi.mocked(api.requestQualificationExplain).mockClear()
    vi.mocked(api.getQualificationQuestion).mockClear()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  const pending = () => wrapper.find('[data-testid="qualification-ai-pending"]')
  const overallText = () => wrapper.find('.qualification__overall').text()
  const aiFailedRow = () =>
    judgedRows().find((row) => row.find('.qualification__name').text() === 'AI 항목')
  const settle = async () => {
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()
  }
  const busyError = () =>
    Object.assign(new Error('진행 중'), { code: 'AI_QUESTION_IN_PROGRESS', status: 429 })

  it('[1][2] 판정 줄은 바로 보이고, 맨 아래 AI 줄에 불러오는 모양과 「AI가 공고문을 읽는 중입니다」', async () => {
    await mountSection()

    expect(rowTexts()).toEqual(['지역 제한', '면허'])
    const row = wrapper.findAll('tbody tr').at(-1)
    expect(row.attributes('data-testid')).toBe('qualification-ai-pending')
    expect(row.find('.qualification__name').text()).toBe('AI 항목')
    expect(row.find('.qualification__source').text()).toBe('AI')
    expect(row.find('[role="status"]').text()).toBe('AI가 공고문을 읽는 중입니다')
    // FR-PRESPEC-01.11: Vuetify 회전 표시 대신 공통 UiSpinner(16)
    expect(row.find('.v-progress-circular').exists()).toBe(false)
    expect(row.find('.ui-spinner').attributes('width')).toBe('16')
    expect(wrapper.text()).not.toContain('AI가 공고문에서 다른 자격 항목을 찾는 중입니다')
  })

  it('[2] 읽는 중 칸은 항목 칸 뒤 나머지 칸(공고 조건 · 우리 회사 · 판정 · 프로필 채우기)을 합친다', async () => {
    await mountSection()

    expect(pending().find('.qualification__pending').attributes('colspan')).toBe('4')
    expect(wrapper.findAll('thead th, thead td')).toHaveLength(5)
  })

  it('[3] 기다리는 동안 종합 판정은 「확인 중」이고, 개수는 판정 줄만 센다', async () => {
    vi.mocked(api.getQualification).mockResolvedValueOnce(
      judged({
        status: 'MET',
        region: { status: 'MET', limits: [], reasons: [] },
        license: { status: 'MET', groups: [], reasons: [] },
      }),
    )
    await mountSection()

    expect(overallText()).toBe('확인 중')
    expect(summary()).toEqual(['2개 항목 중', '충족 2', '확인 필요 0', '미충족 0'])
  })

  it('FR-MYPAGE-01.33: 0인 배지만 흐린 표시이고, 「확인 중」에는 원 아이콘이 없다가 판정이 오면 생긴다', async () => {
    await mountSection()
    const overallIcon = () => wrapper.find('.qualification__overall .v-icon')
    const zero = () =>
      wrapper
        .findAll('.qualification__count')
        .map((badge) => badge.classes().includes('qualification__count--zero'))

    expect(overallText()).toBe('확인 중')
    expect(overallIcon().exists()).toBe(false)
    expect(zero()).toEqual([true, false, true])

    await settle()

    expect(overallIcon().attributes('aria-hidden')).toBe('true')
    expect(overallIcon().find('svg.lucide-circle-question-mark').exists()).toBe(true)
    expect(zero()).toEqual([true, false, false])
  })

  it('[3] AI 설명이 오면 읽는 중 줄이 사라지고 종합 판정은 서버 값이다', async () => {
    await mountSection()
    await settle()

    expect(pending().exists()).toBe(false)
    expect(overallText()).toBe('확인 필요')
    expect(rowTexts()).toHaveLength(4)
  })

  it('[3] 공고서를 못 읽어 항목이 없어도(docNotice) 읽는 중 줄이 사라지고 종합 판정은 서버 값이다', async () => {
    vi.mocked(api.getQualificationQuestion).mockResolvedValueOnce(
      done({ items: [], citations: [], docNotice: '공고서를 읽지 못했습니다' }),
    )
    await mountSection()
    await settle()

    expect(pending().exists()).toBe(false)
    expect(overallText()).toBe('확인 필요')
    expect(rowTexts()).toEqual(['지역 제한', '면허'])
  })

  // FR-BID-06.14 4번 12/17 바뀜(4-1 · 4-2): 전에는 「공고문을 읽지 못했습니다 · - · 확인 필요」 AI 줄이 개수에 들었지만,
  // 이제 AI 줄을 넣지 않고 개수 · 종합 판정은 서버 판정 줄(지역 · 면허)만으로 계산한다
  it.each([
    [
      '조회 결과 실패',
      () =>
        vi.mocked(api.getQualificationQuestion).mockResolvedValueOnce({
          questionId: 9001,
          status: 'FAILED',
          errorCode: 'AI_SERVER_ERROR',
        }),
    ],
    [
      '요청 오류',
      () => vi.mocked(api.requestQualificationExplain).mockRejectedValueOnce(new Error('x')),
    ],
    [
      '다른 AI 질문 진행 중',
      () => vi.mocked(api.requestQualificationExplain).mockRejectedValueOnce(busyError()),
    ],
  ])('[4] %s면 AI 줄을 넣지 않고 개수는 판정 줄(지역 · 면허)만 센다', async (_, fail) => {
    fail()
    await mountSection()
    await settle()

    expect(pending().exists()).toBe(false)
    expect(aiFailedRow()).toBeUndefined()
    expect(rowTexts()).toEqual(['지역 제한', '면허'])
    expect(wrapper.text()).not.toContain('공고문을 읽지 못했습니다')
    expect(summary()).toEqual(['2개 항목 중', '충족 0', '확인 필요 2', '미충족 0'])
    expect(overallText()).toBe('확인 필요')
    expect(wrapper.find('[data-testid="qualification-ai-note"]').exists()).toBe(false)
  })

  it('[4] 서버 판정이 충족이면 AI가 실패해도 종합 판정은 서버 값(충족)이다', async () => {
    vi.mocked(api.getQualification).mockResolvedValueOnce(
      judged({
        status: 'MET',
        region: { status: 'MET', limits: [], reasons: [] },
        license: { status: 'MET', groups: [], reasons: [] },
      }),
    )
    vi.mocked(api.requestQualificationExplain).mockRejectedValueOnce(new Error('x'))
    await mountSection()

    expect(overallText()).toBe('충족')
    expect(summary()).toEqual(['2개 항목 중', '충족 2', '확인 필요 0', '미충족 0'])
  })

  it.each([
    [
      '조회 결과 실패',
      () =>
        vi.mocked(api.getQualificationQuestion).mockResolvedValueOnce({
          questionId: 9001,
          status: 'FAILED',
          errorCode: 'AI_SERVER_ERROR',
        }),
    ],
    [
      '요청 오류',
      () => vi.mocked(api.requestQualificationExplain).mockRejectedValueOnce(new Error('x')),
    ],
  ])(
    '[4-1] %s면 표 아래에 회색 한 줄과 텍스트 버튼 「다시 확인」이 있고 빨강은 없다',
    async (_, fail) => {
      fail()
      await mountSection()
      await settle()

      const note = wrapper.get('[data-testid="qualification-explain-note"]')
      expect(note.text()).toContain(
        '기업 규모 · 실적 같은 조건은 AI가 확인하지 못했습니다. 공고문 원문을 확인해 주십시오',
      )
      expect(note.attributes('role')).toBe('status')
      expect(note.classes()).toContain('ui-sub')
      expect(note.find('.ui-danger').exists()).toBe(false)
      expect(wrapper.find('.ui-danger').exists()).toBe(false)
      expect(wrapper.find('[role="alert"]').exists()).toBe(false)
      const again = note.get('.qualification__explain-again')
      expect(again.text()).toBe('다시 확인')
      expect(again.classes()).toContain('ui-btn--text')
      expect(wrapper.text()).not.toContain('AI 설명 다시 받기')
    },
  )

  it('[4-2] 다른 AI 질문 진행 중이면 AI 줄 없이 회색 한 줄 「다른 AI 질문에 답하는 중입니다 …」와 「다시 확인」', async () => {
    vi.mocked(api.requestQualificationExplain).mockRejectedValueOnce(busyError())
    await mountSection()
    await settle()

    const note = wrapper.get('[data-testid="qualification-explain-note"]')
    expect(note.text()).toContain('다른 AI 질문에 답하는 중입니다. 잠시 뒤 다시 확인해 주십시오')
    expect(note.text()).not.toContain('AI가 확인하지 못했습니다')
    expect(note.classes()).toContain('ui-sub')
    expect(wrapper.find('.ui-danger').exists()).toBe(false)
    expect(note.get('.qualification__explain-again').text()).toBe('다시 확인')
    expect(aiFailedRow()).toBeUndefined()
    expect(rowTexts()).toEqual(['지역 제한', '면허'])
  })

  it('[4-1] AI가 성공하면 회색 안내 줄은 없다', async () => {
    await mountSection()
    expect(wrapper.find('[data-testid="qualification-explain-note"]').exists()).toBe(false)
    await settle()
    expect(wrapper.find('[data-testid="qualification-explain-note"]').exists()).toBe(false)
  })

  // FR-BID-06.14 4번 12/17 바뀜: 실패한 AI 줄이 없어져 정렬 대상은 서버 판정 줄뿐이다 (미충족 → 확인 필요 → 충족 순은 그대로)
  it('[4] AI가 실패해도 서버 판정 줄은 미충족 → 확인 필요 → 충족 순으로 정렬된다', async () => {
    vi.mocked(api.getQualification).mockResolvedValueOnce(
      judged({ region: { status: 'MET', limits: ['서울특별시'], reasons: [] } }),
    )
    vi.mocked(api.requestQualificationExplain).mockRejectedValueOnce(new Error('x'))
    await mountSection()

    expect(rowTexts()).toEqual(['면허', '지역 제한'])
  })

  // FR-BID-06.14 4번 12/17 바뀜: 실패한 AI 줄이 없어져, 「AI 줄에 체크 칸 · 프로필 채우기 없음」 대신
  // AI가 실패해도 서버 판정 줄의 체크 칸 · 「프로필 채우기」는 그대로임을 본다
  it('[4] AI가 실패해도 서버 판정 줄에는 체크 칸과 「프로필 채우기」가 그대로 있다', async () => {
    vi.mocked(api.requestQualificationExplain).mockRejectedValueOnce(new Error('x'))
    await mountSection()
    await wrapper.setProps({ watched: true })

    expect(aiFailedRow()).toBeUndefined()
    const server = judgedRows()
    expect(server).toHaveLength(2)
    expect(server.every((each) => each.find('input[type="checkbox"]').exists())).toBe(true)
    expect(server.every((each) => each.find('[data-testid="qualification-fill"]').exists())).toBe(
      true,
    )
  })

  it('[2] 찜해서 체크 칸이 있으면 읽는 중 줄도 다른 줄과 같은 시작선(--pick)이고 체크 칸은 비어 있다', async () => {
    await mountSection()
    await wrapper.setProps({ watched: true })

    expect(pending().classes()).toContain('qualification__row--pick')
    expect(pending().find('.qualification__pick').exists()).toBe(true)
    expect(pending().find('input').exists()).toBe(false)
  })

  // FR-BID-06.14 4번 12/17 바뀜: 버튼 글자가 「AI 설명 다시 받기」 → 「다시 확인」, 누르기 전에 AI 줄이 있다는 기대는 AI 줄이 없다는 기대로
  it('[4] 「다시 확인」을 누르면 다시 읽는 중 줄과 「확인 중」으로 돌아간다', async () => {
    vi.mocked(api.requestQualificationExplain).mockRejectedValueOnce(new Error('x'))
    await mountSection()
    expect(aiFailedRow()).toBeUndefined()
    expect(wrapper.find('[data-testid="qualification-explain-note"]').exists()).toBe(true)
    expect(pending().exists()).toBe(false)

    const again = wrapper.find('.qualification__explain-again')
    expect(again.text()).toBe('다시 확인')
    await again.trigger('click')
    await flushPromises()

    expect(pending().exists()).toBe(true)
    expect(wrapper.find('[data-testid="qualification-explain-note"]').exists()).toBe(false)
    expect(aiFailedRow()).toBeUndefined()
    expect(overallText()).toBe('확인 중')

    await settle()
    expect(pending().exists()).toBe(false)
    expect(rowTexts()).toHaveLength(4)
  })
})

// FR-USER-07.26 판정 상자: 개인 회원은 「내 지원 판정」 · 「내 프로필 확인하기」, 기업 회원은 그대로
describe('FR-USER-07.26 판정 상자 개인 회원 글자', () => {
  afterEach(() => wrapper?.unmount())
  const who = () => wrapper.find('[data-testid="qualification-overall-who"]')
  const profileBtn = () => wrapper.find('.qualification__profile-btn')

  it('[4] 개인 회원: 「내 지원 판정」 · 「내 프로필 확인하기」 (가는 곳 /company)', async () => {
    await mountSection()
    useAuthStore().memberType = 'PERSONAL'
    await flushPromises()
    expect(who().text()).toBe('내 지원 판정 결과') // FR-BID-03.22 6번: 「내 지원 판정」을 대신함
    expect(profileBtn().text()).toBe('내 프로필 확인하기')
    const link = wrapper
      .findAllComponents(RouterLinkStub)
      .find((l) => l.text() === '내 프로필 확인하기')
    expect(link.props('to')).toBe('/company')
  })

  it('[4] 기업 회원: 「{회사 이름} 지원 판정」 · 「회사 프로필 확인하기」 그대로다', async () => {
    await mountSection()
    useAuthStore().memberType = 'COMPANY'
    await flushPromises()
    expect(who().text()).toBe('(주)한빛소프트 지원 판정 결과') // FR-BID-03.22 6번
    expect(who().classes()).not.toContain('qualification__who--pending')
    expect(profileBtn().text()).toBe('회사 프로필 확인하기')
  })

  it('[6] 회원 종류를 받기 전: 회사 이름 글자로 자리만 잡고 가림 표시가 붙는다', async () => {
    await mountSection()
    useAuthStore().memberType = null
    await flushPromises()
    expect(who().text()).toBe('(주)한빛소프트 지원 판정 결과') // FR-BID-03.22 6번
    expect(who().classes()).toContain('qualification__who--pending')
    expect(profileBtn().text()).toBe('회사 프로필 확인하기')
    expect(profileBtn().classes()).toContain('qualification__who--pending')
  })
})

// FR-BID-03.23 (지은 리뷰 #1554 약속): 물음표 창을 열지 않아도 판정 상자 제목 옆에 기준 시각이 보인다
describe('FR-BID-03.23 판정 상자 제목 옆 기준 시각', () => {
  afterEach(() => wrapper?.unmount())
  const asOf = () => wrapper.find('[data-testid="qualification-asof"]')
  const who = () => wrapper.find('[data-testid="qualification-overall-who"]')

  it('[1] 제목 바로 옆(같은 줄 묶음)에 「MM/DD HH:mm 기준」이 KST로 보이고, 제목 글자는 그대로다', async () => {
    api.getQualification.mockResolvedValueOnce(judged({ collectedAt: '2026-12-16T00:05:00Z' }))
    await mountSection()

    expect(asOf().text()).toBe('12/16 09:05 기준')
    expect(asOf().element.parentElement).toBe(who().element.parentElement)
    expect(who().element.nextElementSibling).toBe(asOf().element)
    expect(who().text()).toBe('(주)한빛소프트 지원 판정 결과')
  })

  it('[2] collectedAt이 없거나 읽을 수 없으면 기준 글자가 없다', async () => {
    api.getQualification.mockResolvedValueOnce(judged({ collectedAt: null }))
    await mountSection()
    expect(asOf().exists()).toBe(false)
    wrapper.unmount()

    api.getQualification.mockResolvedValueOnce(judged({ collectedAt: '없음' }))
    await mountSection()
    expect(asOf().exists()).toBe(false)
  })

  it('[3] 물음표 창 안 「나라장터 제한 조건 · ○월 ○일 ○○:○○ 기준」은 그대로다', async () => {
    await mountSection()
    expect(asOf().text()).toBe('12/07 10:00 기준')
    await wrapper.find('[data-testid="qualification-help-button"]').trigger('click')
    expect(wrapper.find('[data-testid="qualification-collected"]').text()).toBe(
      '나라장터 제한 조건 · 12월 7일 10:00 기준',
    )
  })
})

describe('FR-BID-01.66 7번 공고서 없음 안내 자리', () => {
  it('docNotice는 role=status 한 줄로 자격 표 바로 위에 한 번만 있다', async () => {
    vi.useFakeTimers()
    vi.mocked(api.getQualificationQuestion).mockResolvedValueOnce(
      done({ items: [], citations: [], docNotice: '공고서를 읽지 못했습니다' }),
    )
    await mountSection()
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    const notice = wrapper.get('[data-testid="qualification-doc-notice"]')
    expect(notice.attributes('role')).toBe('status')
    expect(notice.element.nextElementSibling.tagName).toBe('TABLE')
    expect(wrapper.text().split('공고서를 읽지 못했습니다')).toHaveLength(2)
    vi.useRealTimers()
  })
})

describe('FR-BID-01.68 「다시 검사」 자리 (지은 댓글 94)', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    vi.mocked(api.getQualification).mockClear()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  it('판정 상자 첫 줄에 새로고침 아이콘이 붙은 버튼 하나가 있고 제목 줄에는 없다', async () => {
    await mountSection()

    const button = wrapper.get(
      '[data-testid="qualification-overall-box"] .qualification__who-line .qualification__again',
    )
    expect(button.text()).toBe('다시 검사')
    expect(button.find('.v-icon[aria-hidden="true"] .lucide-rotate-cw').exists()).toBe(true)
    expect(wrapper.findAll('.qualification__again')).toHaveLength(1)
    expect(wrapper.get('.ui-section-head').text()).not.toContain('다시 검사')
  })

  it('검사에 실패하면 문장 옆에 버튼이 있고, 누르면 다시 요청해 판정 상자가 나온다', async () => {
    vi.mocked(api.getQualification).mockRejectedValueOnce(new Error('실패'))
    await mountSection()

    const alert = wrapper.get('[role="alert"]')
    const button = wrapper.get('.qualification__again')
    expect(alert.text()).toBe('자격을 검사하지 못했습니다') // 버튼 글자는 알림 밖
    expect(button.element.parentElement).toBe(alert.element.parentElement)

    await button.trigger('click')
    await flushPromises()

    expect(api.getQualification).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[data-testid="qualification-overall-box"]').exists()).toBe(true)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })
})
