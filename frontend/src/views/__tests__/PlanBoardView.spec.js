// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MYPAGE-01.8(12/08): 확정 시안 C2 · C3에 맞춰 문구만 고쳤다 (「입찰 과정 보드」→「입찰 진행 보드」, 「마감 가까운 순 · N건」→「찜한 공고 N건」, 「~어요」→하십시오체). 동작 기대값은 그대로.
// FR-PLAN-01.13(3차 시안 C-1): 5칸 칸반 · 끌어 옮기기 · 360 v-tabs · PC 단계 탭(옆으로 넘기기)이 없어지고 폴더 인덱스 탭(전체 · 5단계) + 목록 판이 되었다.
//   그 기대값(칸 · 칸 제목 · 부제 · 힌트 · 결과 칸 안내 · 360 v-tabs · jump 탭)은 탭 · 줄 기대값으로 고쳤다. 로딩 · 오류 · 빈 보드 · 기준 시각 · 겹친 요청 기대값은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getBoard } from '@/api/plans'
import RetryNotice from '@/components/RetryNotice.vue'
import PlanCard from '@/components/plan/PlanCard.vue'
import { formatCollectedAt } from '@/utils/dateText'
import PlanBoardView from '@/views/PlanBoardView.vue'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'

// FR-PLAN-01.9 `/plans` 보드 화면 (체크리스트 1~10번, 11번 배치는 사람이 본다).
// getBoard(FR-PLAN-01.6)는 목이다. 호출마다 테스트가 쥔 deferred promise를 돌려준다.
// 라우터는 메모리 기록의 실제 vue-router, 카드는 실제 PlanCard, 창 너비는 resize 이벤트로 바꾼다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn() }))

const COLLECTED_AT = '2026-12-03T10:00:00+09:00'
const PC_WIDTH = 1280
const MOBILE_WIDTH = 360
const originalWidth = window.innerWidth

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

// 07 PlanCard. 제목으로 카드를 구분한다.
function planCard(id, stage, overrides = {}) {
  return {
    watchId: id,
    stage,
    targetType: 'BID',
    bidNoticeNo: `R26BK${String(id).padStart(8, '0')}`,
    preSpecNo: null,
    title: `카드 ${id}`,
    demandAgencyName: '○○광역시 ○○구',
    closeAt: '2026-12-05T17:00:00+09:00',
    closed: false,
    canceled: false,
    checklistDone: 1,
    checklistTotal: 4,
    ...overrides,
  }
}

// 서버가 준 순서: 단계가 섞여 있고, 목록은 이 순서 그대로다.
const SERVER_ITEMS = [
  planCard(5, 'PREP'),
  planCard(1, 'NOTICE'),
  planCard(4, 'PREP'),
  planCard(2, 'PRE_SPEC', {
    targetType: 'PRE_SPEC',
    bidNoticeNo: null,
    preSpecNo: 'R26BD00000002',
  }),
  planCard(3, 'PREP'),
  planCard(6, 'BID'),
]

const board = (overrides = {}) => ({ items: SERVER_ITEMS, collectedAt: COLLECTED_AT, ...overrides })

let requests
let reportedCollectedAt = []
let router
let wrapper

async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

async function mountBoard({ width = PC_WIDTH, path = '/plans', attach = false } = {}) {
  await setWidth(width)
  const blank = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/bids', name: 'bids', component: blank },
      { path: '/bids/:bidNo', component: blank },
      { path: '/pre-specs/:no', component: blank },
      { path: '/plans', name: 'plans', component: PlanBoardView },
    ],
  })
  await router.push(path)
  await router.isReady()
  reportedCollectedAt = []
  wrapper = mount(PlanBoardView, {
    attachTo: attach ? document.body : undefined,
    global: {
      plugins: [router],
      provide: { [SECTION_COLLECTED_KEY]: (value) => reportedCollectedAt.push(value) },
    },
  })
  await flushPromises()
}

beforeEach(() => {
  requests = []
  vi.mocked(getBoard).mockReset()
  vi.mocked(getBoard).mockImplementation(() => {
    const pending = deferred()
    requests.push(pending)
    return pending.promise
  })
})

afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  await setWidth(originalWidth)
})

async function answer(index, response = board()) {
  expect(requests.length, `${index + 1}번째 getBoard 호출이 있어야 한다`).toBeGreaterThan(index)
  requests[index].resolve(response)
  await flushPromises()
}

async function fail(index, error) {
  requests[index].reject(error)
  await flushPromises()
}

const apiError = () => new ApiError({ code: 'INTERNAL_ERROR', message: '서버 오류', status: 500 })
const norm = (text) => text.replace(/\s+/g, ' ').trim()
const cardTitles = () =>
  wrapper.findAllComponents(PlanCard).map((c) => c.find('[data-testid="plan-title"]').text())
const tabs = () => wrapper.findAll('[role="tab"]')
const tabByKey = (key) => wrapper.find(`[data-testid="plan-tab-${key}"]`)
// 탭을 누르면 router.replace가 끝난 뒤(주소가 바뀐 뒤)에야 목록이 바뀐다
async function pickTab(key) {
  await tabByKey(key).trigger('click')
  await vi.waitFor(() => expect(tabByKey(key).attributes('aria-selected')).toBe('true'))
}

describe.each([
  ['PC', PC_WIDTH],
  ['360', MOBILE_WIDTH],
])('PlanBoardView 폴더 탭 + 목록 (FR-PLAN-01.13) %s', (_name, width) => {
  it('[1] 화면에 들어오면 getBoard를 한 번 부른다', async () => {
    await mountBoard({ width })

    expect(getBoard).toHaveBeenCalledTimes(1)
  })

  it('[1] 탭 6개(전체 · 사전규격 · 공고 · 준비 · 투찰 · 결과)가 건수와 함께 있고 처음은 「전체」이며 줄이 서버 순서 그대로 다 보인다', async () => {
    await mountBoard({ width })
    await answer(0)

    expect(wrapper.find('[role="tablist"]').exists()).toBe(true)
    expect(tabs().map((t) => norm(t.text()))).toEqual([
      '전체 6',
      '사전규격 1',
      '공고 1',
      '준비 3',
      '투찰 1',
      '결과 0',
    ])
    expect(tabs().filter((t) => t.attributes('aria-selected') === 'true')).toHaveLength(1)
    expect(tabByKey('ALL').attributes('aria-selected')).toBe('true')
    expect(cardTitles()).toEqual(['카드 5', '카드 1', '카드 4', '카드 2', '카드 3', '카드 6'])
    expect(wrapper.find('[data-testid="board-subtitle"]').text()).toBe(
      '찜한 공고를 단계별로 나눠 준비합니다',
    )
    expect(wrapper.find('[draggable="true"]').exists()).toBe(false)
  })

  it('[1] 탭을 고르면 그 단계의 줄만 서버 순서로 보이고 주소(?stage=)에 남으며, 「전체」를 고르면 주소에서 빠진다 (다른 쿼리는 그대로)', async () => {
    await mountBoard({ width, path: '/plans?x=1' })
    await answer(0)

    await pickTab('PREP')
    expect(cardTitles()).toEqual(['카드 5', '카드 4', '카드 3'])
    expect(tabByKey('PREP').attributes('aria-selected')).toBe('true')
    expect(router.currentRoute.value.query).toEqual({ x: '1', stage: 'PREP' })

    await pickTab('PRE_SPEC')
    expect(cardTitles()).toEqual(['카드 2'])

    await pickTab('ALL')
    expect(cardTitles()).toHaveLength(6)
    expect(router.currentRoute.value.query).toEqual({ x: '1' })
  })

  it('[1] 주소에 ?stage=가 있으면 그 탭으로 시작하고, 알 수 없는 값이면 「전체」다', async () => {
    await mountBoard({ width, path: '/plans?stage=BID' })
    await answer(0)
    expect(cardTitles()).toEqual(['카드 6'])
    expect(tabByKey('BID').attributes('aria-selected')).toBe('true')
    wrapper.unmount()

    await mountBoard({ width, path: '/plans?stage=NOPE' })
    await answer(1)
    expect(tabByKey('ALL').attributes('aria-selected')).toBe('true')
    expect(cardTitles()).toHaveLength(6)
  })

  it('[1] 탭은 ←→로 초점이 옮겨 가고(끝에서 돈다), 고른 탭만 Tab으로 들어간다', async () => {
    await mountBoard({ width, attach: true })
    await answer(0)
    const list = wrapper.findAll('[role="tab"]')
    expect(list.map((t) => t.attributes('tabindex'))).toEqual(['0', '-1', '-1', '-1', '-1', '-1'])

    list[0].element.focus()
    await list[0].trigger('keydown', { key: 'ArrowLeft' })
    await flushPromises()
    expect(document.activeElement).toBe(list[5].element)

    await list[5].trigger('keydown', { key: 'ArrowRight' })
    await flushPromises()
    expect(document.activeElement).toBe(list[0].element)
  })

  it('[6] 고른 탭에 줄이 없으면 「이 단계에 공고가 없습니다」를 보인다 (결과 입력 안내는 없다)', async () => {
    await mountBoard({ width })
    await answer(0, board({ items: [planCard(1, 'PREP')] }))

    await pickTab('RESULT')

    expect(wrapper.find('[data-testid="plan-empty"]').text()).toBe('이 단계에 공고가 없습니다')
    expect(wrapper.text()).not.toContain('낙찰')
    expect(cardTitles()).toEqual([])
  })

  it('[6] 로딩 중에는 스켈레톤(aria-hidden)과 status 글자 한 번이 있다', async () => {
    await mountBoard({ width })

    const skeleton = wrapper.find('[data-testid="board-skeleton"]')
    expect(skeleton.exists()).toBe(true)
    expect(skeleton.attributes('aria-hidden')).toBe('true')
    const status = wrapper.findAll('[role="status"]')
    expect(status).toHaveLength(1)
    expect(status[0].text()).toBe('보드를 불러오는 중입니다')
    expect(wrapper.findAllComponents(PlanCard)).toHaveLength(0)

    await answer(0)

    expect(wrapper.find('[data-testid="board-skeleton"]').exists()).toBe(false)
    expect(wrapper.find('[role="status"]').exists()).toBe(false)
  })

  it('[7] 실패하면 RetryNotice를 보이고, 다시 시도하면 getBoard를 한 번 더 부른다', async () => {
    await mountBoard({ width })
    await fail(0, apiError())

    const notice = wrapper.findComponent(RetryNotice)
    expect(notice.exists()).toBe(true)
    expect(notice.text()).toContain('보드를 불러오지 못했습니다')
    expect(getBoard).toHaveBeenCalledTimes(1)

    await notice.find('button').trigger('click')

    expect(getBoard).toHaveBeenCalledTimes(2)
    expect(wrapper.findComponent(RetryNotice).exists()).toBe(false)
    await answer(1)
    expect(cardTitles()).toHaveLength(6)
  })

  it('[8] 찜이 0장이면 탭 대신 빈 상태와 /bids 버튼이 보인다', async () => {
    await mountBoard({ width })
    await answer(0, board({ items: [] }))

    expect(tabs()).toHaveLength(0)
    expect(wrapper.text()).toContain('아직 찜한 공고가 없습니다')
    expect(wrapper.text()).toContain('공고를 찜하면 보드에 카드가 생깁니다')
    const link = wrapper.findAll('a').find((a) => a.text() === '공고 검색으로')
    expect(link.attributes('href')).toBe('/bids')
  })

  // FR-MYPAGE-01.11 (디자이너 검수 12/08): 제목 옆 기준 시각 글자를 없애고 LNB 상자(SectionShell)로 넘긴다. 상자 글자는 SectionShell 테스트가 본다
  it('[9] 응답 기준 시각을 묶음 틀로 넘기고, 머리에는 「○시 기준」 글자가 없다', async () => {
    await mountBoard({ width })
    await answer(0)

    expect(reportedCollectedAt).toEqual([COLLECTED_AT])
    expect(wrapper.find('[data-testid="board-collected"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain(formatCollectedAt(COLLECTED_AT))
  })

  it('[9] collectedAt이 null이면 묶음 틀로 넘기지 않고 「기준」 글자도 없다', async () => {
    await mountBoard({ width })
    await answer(0, board({ collectedAt: null }))

    expect(reportedCollectedAt).toEqual([])
    expect(wrapper.text()).not.toContain('기준')
  })

  it('[10] 모든 줄에 같은 now 인스턴스가 내려가고 message는 비어 있다', async () => {
    await mountBoard({ width })
    await answer(0)

    const planCards = wrapper.findAllComponents(PlanCard)
    expect(planCards).toHaveLength(6)
    const nowValues = planCards.map((c) => c.props('now'))
    expect(nowValues[0]).toBeInstanceOf(Date)
    nowValues.forEach((value) => expect(value).toBe(nowValues[0]))
    planCards.forEach((c) => expect(c.props('message')).toBe(''))
  })

  it('[1] 겹친 요청은 마지막 것만 반영한다 (다시 시도 중 앞 응답은 버린다)', async () => {
    await mountBoard({ width })
    await fail(0, apiError())
    await wrapper.findComponent(RetryNotice).find('button').trigger('click')

    await answer(1, board({ items: [planCard(9, 'PREP')] }))

    expect(cardTitles()).toEqual(['카드 9'])
  })
})

// 12/17 예진 결정으로 수용 기준 6번이 「로딩은 지금 그대로(5칸 틀)」에서 「탭 + 줄 모양 뼈대」로 바뀌어 기대를 고쳤다
describe('PlanBoardView 로딩 모양 (FR-PLAN-01.13 6번: 탭 + 줄 모양 뼈대)', () => {
  it.each([
    ['PC', undefined],
    ['360', MOBILE_WIDTH],
  ])('[6] %s: 옛 5칸 틀 대신 탭 6개 자리와 줄 모양 뼈대를 그린다', async (_name, width) => {
    await mountBoard({ width })
    const skeleton = wrapper.find('[data-testid="board-skeleton"]')

    expect(skeleton.find('.board-grid').exists()).toBe(false)
    expect(skeleton.findAll('.plan-skel__tab')).toHaveLength(6)
    const rows = skeleton.findAll('[data-testid="board-skeleton-row"]')
    expect(rows.length).toBeGreaterThanOrEqual(3)
    for (const row of rows) {
      expect(row.find('.plan-skel__title').exists()).toBe(true)
      expect(row.find('.plan-skel__bar').exists()).toBe(true)
      expect(row.find('.plan-skel__select').exists()).toBe(true)
    }
  })
})

// FR-MYPAGE-01.30 43번: 단계 칩은 단계마다 색 클래스가 다르고, 고른 칩은 ✓로도 구분된다
describe('PlanBoardView 단계 칩 (FR-MYPAGE-01.30)', () => {
  it('「전체」는 흰 칩, 단계 5개는 순서대로 색 클래스가 다르며, ✓는 고른 칩에만 있고 옮겨도 색은 그대로다', async () => {
    await mountBoard()
    await answer(0)
    const tones = () =>
      tabs().map((t) => t.classes().find((c) => /^plan-tabs__tab--(all|step-\d)$/.test(c)))
    const checked = () => tabs().map((t) => t.find('svg.lucide-check').exists())
    const expected = ['all', 'step-1', 'step-2', 'step-3', 'step-4', 'step-5'].map(
      (tone) => `plan-tabs__tab--${tone}`,
    )

    expect(tones()).toEqual(expected)
    expect(checked()).toEqual([true, false, false, false, false, false])
    await pickTab('PREP')
    expect(tones()).toEqual(expected)
    expect(checked()).toEqual([false, false, false, true, false, false])
  })
})
