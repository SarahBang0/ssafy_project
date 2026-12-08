// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MYPAGE-01.8(12/08): 확정 시안 C2 · C3에 맞춰 문구만 고쳤다 (「입찰 과정 보드」→「입찰 진행 보드」, 「마감 가까운 순 · N건」→「찜한 공고 N건」, 「~어요」→하십시오체). 동작 기대값은 그대로.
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

// 서버가 준 순서: 칸을 가로질러 섞여 있고, 같은 칸 안에서는 이 순서가 칸 안 순서다.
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

async function mountBoard({ width = PC_WIDTH, path = '/plans' } = {}) {
  await setWidth(width)
  const blank = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/bids', name: 'bids', component: blank },
      { path: '/plans', name: 'plans', component: PlanBoardView },
    ],
  })
  await router.push(path)
  await router.isReady()
  reportedCollectedAt = []
  wrapper = mount(PlanBoardView, {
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
const cardTitles = (root = wrapper) =>
  root.findAllComponents(PlanCard).map((c) => c.find('[data-testid="plan-title"]').text())
const column = (stage) => wrapper.find(`[data-testid="board-column-${stage}"]`)
const tabs = () => wrapper.findAll('[role="tab"]')
const tabByTitle = (title) => tabs().find((t) => norm(t.text()).startsWith(title))

describe('PlanBoardView (FR-PLAN-01.9) PC', () => {
  it('[1] 화면에 들어오면 getBoard를 한 번 부른다', async () => {
    await mountBoard()

    expect(getBoard).toHaveBeenCalledTimes(1)
  })

  it('[2][3] 5칸이 사전규격·공고·준비·투찰·결과 순서로 나란히 있다', async () => {
    await mountBoard()
    await answer(0)

    const headings = wrapper.findAll('h2').map((h) => norm(h.text()))
    expect(headings).toEqual(['사전규격 1', '공고 1', '준비 3', '투찰 1', '결과 0'])
    expect(tabs()).toHaveLength(0)
  })

  it('[2] 응답 items를 stage로 나누고 칸 안은 서버 순서 그대로다', async () => {
    await mountBoard()
    await answer(0)

    expect(cardTitles(column('PREP'))).toEqual(['카드 5', '카드 4', '카드 3'])
    expect(cardTitles(column('PRE_SPEC'))).toEqual(['카드 2'])
    expect(cardTitles(column('NOTICE'))).toEqual(['카드 1'])
    expect(cardTitles(column('BID'))).toEqual(['카드 6'])
    expect(cardTitles(column('RESULT'))).toEqual([])
  })

  it('[3] 부제와 머리 오른쪽 힌트가 PC 문구다', async () => {
    await mountBoard()
    await answer(0)

    expect(wrapper.find('[data-testid="board-subtitle"]').text()).toBe(
      '찜한 공고를 단계별로 옮기며 준비합니다',
    )
    expect(wrapper.find('[data-testid="board-hint"]').text()).toBe(
      '카드를 끌어 다른 칸으로 옮깁니다',
    )
  })

  it('[5] 결과 칸이 비면 테두리 상자 안내, 다른 빈 칸은 「카드가 없습니다」다', async () => {
    await mountBoard()
    await answer(0, board({ items: [planCard(1, 'PREP')] }))

    const result = column('RESULT').find('.board-result-empty')
    expect(result.exists()).toBe(true)
    expect(norm(result.text())).toBe('옮겨 두기만 합니다. 낙찰·유찰 같은 결과 입력은 아직 없습니다')
    expect(column('RESULT').text()).not.toContain('카드가 없습니다')

    const notice = column('NOTICE')
    expect(norm(notice.text())).toContain('카드가 없습니다')
    expect(notice.find('p').classes()).toContain('text-medium-emphasis')
    expect(notice.find('.board-result-empty').exists()).toBe(false)
  })

  it('[5] 결과 칸에 카드가 있으면 안내 상자를 그리지 않는다', async () => {
    await mountBoard()
    await answer(0, board({ items: [planCard(1, 'RESULT')] }))

    expect(column('RESULT').find('.board-result-empty').exists()).toBe(false)
    expect(cardTitles(column('RESULT'))).toEqual(['카드 1'])
  })

  it('[6] 로딩 중에는 5칸 틀 스켈레톤(aria-hidden)과 status 글자 한 번이 있다', async () => {
    await mountBoard()

    const skeleton = wrapper.find('[data-testid="board-skeleton"]')
    expect(skeleton.exists()).toBe(true)
    expect(skeleton.attributes('aria-hidden')).toBe('true')
    expect(skeleton.element.children).toHaveLength(5)
    const status = wrapper.findAll('[role="status"]')
    expect(status).toHaveLength(1)
    expect(status[0].text()).toBe('보드를 불러오는 중입니다')
    expect(wrapper.findAllComponents(PlanCard)).toHaveLength(0)

    await answer(0)

    expect(wrapper.find('[data-testid="board-skeleton"]').exists()).toBe(false)
    expect(wrapper.find('[role="status"]').exists()).toBe(false)
  })

  it('[7] 실패하면 RetryNotice를 보이고, 다시 시도하면 getBoard를 한 번 더 부른다', async () => {
    await mountBoard()
    await fail(0, apiError())

    const notice = wrapper.findComponent(RetryNotice)
    expect(notice.exists()).toBe(true)
    expect(notice.text()).toContain('보드를 불러오지 못했습니다')
    expect(getBoard).toHaveBeenCalledTimes(1)

    await notice.find('button').trigger('click')

    expect(getBoard).toHaveBeenCalledTimes(2)
    expect(wrapper.findComponent(RetryNotice).exists()).toBe(false)
    await answer(1)
    expect(cardTitles(column('PREP'))).toEqual(['카드 5', '카드 4', '카드 3'])
  })

  it('[8] 찜이 0장이면 칸 대신 빈 상태와 /bids 버튼이 보인다', async () => {
    await mountBoard()
    await answer(0, board({ items: [] }))

    expect(wrapper.text()).toContain('아직 찜한 공고가 없습니다')
    expect(wrapper.text()).toContain('공고를 찜하면 보드에 카드가 생깁니다')
    expect(wrapper.find('[data-testid="board-column-PREP"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="board-hint"]').exists()).toBe(false)
    const link = wrapper.findAll('a').find((a) => a.text() === '공고 검색으로')
    expect(link.attributes('href')).toBe('/bids')
  })

  // FR-MYPAGE-01.11 (디자이너 검수 12/08): 제목 옆 기준 시각 글자를 없애고 LNB 상자(SectionShell)로 넘긴다. 상자 글자는 SectionShell 테스트가 본다
  it('[9] 응답 기준 시각을 묶음 틀로 넘기고, 머리에는 「○시 기준」 글자가 없다', async () => {
    await mountBoard()
    await answer(0)

    expect(reportedCollectedAt).toEqual([COLLECTED_AT])
    expect(wrapper.find('[data-testid="board-collected"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain(formatCollectedAt(COLLECTED_AT))
  })

  it('[9] collectedAt이 null이면 묶음 틀로 넘기지 않고 「기준」 글자도 없다', async () => {
    await mountBoard()
    await answer(0, board({ collectedAt: null }))

    expect(reportedCollectedAt).toEqual([])
    expect(wrapper.text()).not.toContain('기준')
  })

  it('[10] 모든 카드에 같은 now 인스턴스가 내려가고 message·포기 리스너는 붙이지 않는다', async () => {
    await mountBoard()
    await answer(0)

    const planCards = wrapper.findAllComponents(PlanCard)
    expect(planCards).toHaveLength(6)
    const nowValues = planCards.map((c) => c.props('now'))
    expect(nowValues[0]).toBeInstanceOf(Date)
    nowValues.forEach((value) => expect(value).toBe(nowValues[0]))
    planCards.forEach((c) => {
      expect(c.props('message')).toBe('')
      expect(c.vm.$attrs['onGive-up']).toBeUndefined()
    })
  })

  it('[1] 겹친 요청은 마지막 것만 반영한다 (다시 시도 중 앞 응답은 버린다)', async () => {
    await mountBoard()
    await fail(0, apiError())
    await wrapper.findComponent(RetryNotice).find('button').trigger('click')

    await answer(1, board({ items: [planCard(9, 'PREP')] }))

    expect(cardTitles(column('PREP'))).toEqual(['카드 9'])
  })
})

describe('PlanBoardView (FR-PLAN-01.9) 360', () => {
  it('[4] 단계 탭 5개가 사전규격·공고·준비·투찰·결과 순서로 이름과 건수를 보인다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    await answer(0)

    expect(tabs().map((t) => norm(t.text()))).toEqual([
      '사전규격1',
      '공고1',
      '준비3',
      '투찰1',
      '결과0',
    ])
    expect(wrapper.findAll('h2')).toHaveLength(0)
  })

  it('[4] 처음 선택은 「준비」이고 그 칸의 카드만, 서버 순서로 보인다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    await answer(0)

    const selected = tabs().filter((t) => t.attributes('aria-selected') === 'true')
    expect(selected.map((t) => norm(t.text()))).toEqual(['준비3'])
    expect(cardTitles()).toEqual(['카드 5', '카드 4', '카드 3'])
  })

  it('[4] 탭을 바꾸면 그 칸의 카드로 바뀌고 router·URL 쿼리는 그대로다', async () => {
    await mountBoard({ width: MOBILE_WIDTH, path: '/plans?x=1' })
    await answer(0)
    const before = router.currentRoute.value.fullPath

    await tabByTitle('투찰').trigger('click')
    await flushPromises()

    expect(cardTitles()).toEqual(['카드 6'])
    expect(tabByTitle('투찰').attributes('aria-selected')).toBe('true')
    expect(router.currentRoute.value.fullPath).toBe(before)
    expect(router.currentRoute.value.query).toEqual({ x: '1' })

    await tabByTitle('사전규격').trigger('click')
    await flushPromises()
    expect(cardTitles()).toEqual(['카드 2'])
    expect(router.currentRoute.value.fullPath).toBe(before)
  })

  it('[4] 부제는 탭 문구이고 힌트는 없다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    await answer(0)

    expect(wrapper.find('[data-testid="board-subtitle"]').text()).toBe(
      '단계 탭을 눌러 한 칸씩 봅니다',
    )
    expect(wrapper.find('[data-testid="board-hint"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('카드를 끌어')
  })

  it('[4] 탭 5개가 한 줄에 들어가도록 grow이고 화살표(슬라이드 이동)가 없다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    await answer(0)

    expect(wrapper.find('.v-tabs').classes()).toContain('v-tabs--grow')
    expect(wrapper.find('.v-slide-group__prev').exists()).toBe(false)
    expect(wrapper.find('.v-slide-group__next').exists()).toBe(false)
  })

  it('[5] 결과 탭이 비면 테두리 상자 안내, 다른 빈 탭은 「카드가 없습니다」다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    await answer(0)

    await tabByTitle('결과').trigger('click')
    await flushPromises()
    expect(norm(wrapper.find('.board-result-empty').text())).toBe(
      '옮겨 두기만 합니다. 낙찰·유찰 같은 결과 입력은 아직 없습니다',
    )

    await tabByTitle('공고').trigger('click')
    await flushPromises()
    expect(wrapper.find('.board-result-empty').exists()).toBe(false)
    expect(cardTitles()).toEqual(['카드 1'])
  })

  it('[5] 빈 탭은 「카드가 없습니다」를 연한 글자로 보인다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    await answer(0, board({ items: [planCard(1, 'PREP')] }))

    await tabByTitle('투찰').trigger('click')
    await flushPromises()

    const empty = wrapper.findAll('p').find((p) => p.text() === '카드가 없습니다')
    expect(empty.classes()).toContain('text-medium-emphasis')
  })

  it('[6] 로딩 중에는 한 칸 모양 스켈레톤(aria-hidden)과 status 글자 한 번이 있다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })

    const skeleton = wrapper.find('[data-testid="board-skeleton"]')
    expect(skeleton.attributes('aria-hidden')).toBe('true')
    expect(skeleton.element.children.length).toBeLessThan(5)
    const status = wrapper.findAll('[role="status"]')
    expect(status).toHaveLength(1)
    expect(status[0].text()).toBe('보드를 불러오는 중입니다')

    await answer(0)
    expect(wrapper.find('[role="status"]').exists()).toBe(false)
  })

  it('[7] 실패하면 RetryNotice, 다시 시도하면 getBoard 두 번째 호출', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    await fail(0, apiError())

    expect(wrapper.text()).toContain('보드를 불러오지 못했습니다')
    await wrapper.findComponent(RetryNotice).find('button').trigger('click')

    expect(getBoard).toHaveBeenCalledTimes(2)
  })

  it('[8] 찜이 0장이면 탭 대신 빈 상태와 /bids 버튼이 보인다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    await answer(0, board({ items: [] }))

    expect(tabs()).toHaveLength(0)
    expect(wrapper.text()).toContain('아직 찜한 공고가 없습니다')
    expect(wrapper.text()).toContain('공고를 찜하면 보드에 카드가 생깁니다')
    const link = wrapper.findAll('a').find((a) => a.text() === '공고 검색으로')
    expect(link.attributes('href')).toBe('/bids')
  })

  // FR-MYPAGE-01.11 (디자이너 검수 12/08): 제목 옆 기준 시각 글자를 없애고 LNB 상자(SectionShell)로 넘긴다. 상자 글자는 SectionShell 테스트가 본다
  it('[9] 360에서도 기준 시각을 묶음 틀로 넘기고 null이면 넘기지 않는다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    await answer(0)
    expect(reportedCollectedAt).toEqual([COLLECTED_AT])
    wrapper.unmount()

    await mountBoard({ width: MOBILE_WIDTH })
    await answer(1, board({ collectedAt: null }))
    expect(reportedCollectedAt).toEqual([])
  })

  it('[10] 선택한 칸의 카드에도 같은 now가 내려가고 message·포기 리스너는 붙이지 않는다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    await answer(0)

    const planCards = wrapper.findAllComponents(PlanCard)
    expect(planCards).toHaveLength(3)
    planCards.forEach((c) => {
      expect(c.props('now')).toBe(planCards[0].props('now'))
      expect(c.props('message')).toBe('')
      expect(c.vm.$attrs['onGive-up']).toBeUndefined()
    })
  })
})

// FR-MYPAGE-01.8 [3] PC 단계 탭(이름 + 개수, 확정 시안 C3): 누르면 그 칸으로 옆으로 넘긴다
describe('PlanBoardView PC 단계 탭 (FR-MYPAGE-01.8)', () => {
  const jumpTabs = () => wrapper.findAll('nav[aria-label="단계로 가기"] button')

  it('[3] 단계 탭은 「사전규격 1」…「결과 0」 다섯 개이고, 누른 탭만 눌림 상태가 되며 그 칸으로 넘긴다', async () => {
    await mountBoard()
    await answer(0)
    const scrolled = []
    for (const section of wrapper.findAll('[data-testid^="board-column-"]')) {
      section.element.scrollIntoView = () => scrolled.push(section.attributes('data-testid'))
    }

    expect(jumpTabs().map((b) => norm(b.text()))).toEqual([
      '사전규격 1',
      '공고 1',
      '준비 3',
      '투찰 1',
      '결과 0',
    ])
    await jumpTabs()[2].trigger('click')

    expect(jumpTabs().map((b) => b.attributes('aria-pressed'))).toEqual([
      'false',
      'false',
      'true',
      'false',
      'false',
    ])
    expect(scrolled).toEqual(['board-column-PREP'])
  })

  it('[3] 360에서는 단계 탭 대신 지금처럼 v-tabs 한 칸 보기다', async () => {
    await mountBoard({ width: 360 })
    await answer(0)

    expect(wrapper.find('nav[aria-label="단계로 가기"]').exists()).toBe(false)
  })
})
