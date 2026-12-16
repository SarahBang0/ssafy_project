// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-PLAN-01.13(3차 시안 C-1): 끌어 옮기기(PC)와 360 선택·「…」 메뉴 단계 옮기기가 없어지고 줄의 「진행 단계」 드롭다운이 옮기기 길이 되었다.
//   끌기 · 칸 테두리 · 칸 제목 건수 · 360 v-tabs 기대값은 드롭다운 · 탭 건수 기대값으로 고쳤고, 옮긴 뒤 안내(「○○로 옮겼습니다 · 되돌리기」)와 되돌리기 기대값을 더했다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getBoard, moveStage } from '@/api/plans'
import PlanCard from '@/components/plan/PlanCard.vue'
import PlanBoardView from '@/views/PlanBoardView.vue'

// FR-PLAN-01.10 보드 카드 옮기기 (화면). getBoard·moveStage는 목, 카드는 실제 PlanCard, 창 너비는 resize로 바꾼다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn(), moveStage: vi.fn() }))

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

const planCard = (id, stage) => ({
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
})

// PREP = 1·2·3, NOTICE = 4, BID = 5
const ITEMS = [
  planCard(1, 'PREP'),
  planCard(4, 'NOTICE'),
  planCard(2, 'PREP'),
  planCard(5, 'BID'),
  planCard(3, 'PREP'),
]

let moves
let wrapper

async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

async function mountBoard({ width = PC_WIDTH, path = '/plans' } = {}) {
  await setWidth(width)
  const blank = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/bids', component: blank },
      { path: '/plans', component: PlanBoardView },
    ],
  })
  await router.push(path)
  await router.isReady()
  getBoard.mockResolvedValue({ items: ITEMS.map((c) => ({ ...c })), collectedAt: null })
  // 안내(v-snackbar)는 body 쪽 오버레이라 wrapper를 문서에 붙이고 안은 document.body에서 찾는다
  wrapper = mount(PlanBoardView, {
    attachTo: document.body,
    global: { plugins: [router], stubs: { transition: false } },
  })
  await flushPromises()
}

beforeEach(() => {
  vi.stubGlobal('visualViewport', {
    width: window.innerWidth,
    height: window.innerHeight,
    offsetLeft: 0,
    offsetTop: 0,
    scale: 1,
    addEventListener() {},
    removeEventListener() {},
  })
  moves = []
  getBoard.mockReset()
  moveStage.mockReset()
  moveStage.mockImplementation(() => {
    const pending = deferred()
    moves.push(pending)
    return pending.promise
  })
})

afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
  await setWidth(originalWidth)
})

const norm = (text) => text.replace(/\s+/g, ' ').trim()
const titles = () =>
  wrapper.findAllComponents(PlanCard).map((c) => c.find('[data-testid="plan-title"]').text())
const planCardOf = (title) =>
  wrapper
    .findAllComponents(PlanCard)
    .find((c) => c.find('[data-testid="plan-title"]').text() === title)
const tabLabels = () => wrapper.findAll('[role="tab"]').map((t) => norm(t.text()))
const noticeText = () => document.body.querySelector('.v-snackbar')?.textContent ?? ''
const undoButton = () => document.body.querySelector('[data-testid="move-undo"]')
const stageOf = (title) => planCardOf(title).find('button[aria-haspopup="listbox"]').text()

// 줄의 「진행 단계」 드롭다운을 열어 단계를 고른다 (실제 UiSelect)
async function pickStage(title, stageTitle) {
  await planCardOf(title).find('button[aria-haspopup="listbox"]').trigger('click')
  const option = [...planCardOf(title).element.querySelectorAll('[role="option"]')].find(
    (el) => el.textContent.trim() === stageTitle,
  )
  option.click()
  await flushPromises()
}

async function pickTab(key) {
  await wrapper.find(`[data-testid="plan-tab-${key}"]`).trigger('click')
  await vi.waitFor(() =>
    expect(wrapper.find(`[data-testid="plan-tab-${key}"]`).attributes('aria-selected')).toBe(
      'true',
    ),
  )
}

describe.each([
  ['PC', PC_WIDTH],
  ['360', MOBILE_WIDTH],
])('PlanBoardView 단계 옮기기 (FR-PLAN-01.10 → 01.13) %s', (_name, width) => {
  it('[4] 「전체」에서 단계를 고르면 moveStage를 부르고, 줄은 목록에 남은 채 그 단계가 보이며 탭 건수가 바뀐다', async () => {
    await mountBoard({ width })
    expect(tabLabels()).toEqual(['전체 5', '사전규격 0', '공고 1', '준비 3', '투찰 1', '결과 0'])

    await pickStage('카드 2', '투찰')

    expect(moveStage).toHaveBeenCalledTimes(1)
    expect(moveStage).toHaveBeenCalledWith(2, 'BID')
    expect(titles()).toEqual(['카드 1', '카드 4', '카드 2', '카드 5', '카드 3'])
    expect(stageOf('카드 2')).toBe('투찰')
    expect(tabLabels()).toEqual(['전체 5', '사전규격 0', '공고 1', '준비 2', '투찰 2', '결과 0'])

    moves[0].resolve({ watchId: 2, stage: 'BID' })
    await flushPromises()
    expect(getBoard).toHaveBeenCalledTimes(1)
  })

  it('[4] 「준비」 탭에서 단계를 고르면 성공 뒤 그 줄이 목록에서 빠지고 탭 건수가 바뀐다', async () => {
    await mountBoard({ width, path: '/plans?stage=PREP' })
    expect(titles()).toEqual(['카드 1', '카드 2', '카드 3'])

    await pickStage('카드 2', '투찰')
    moves[0].resolve({ watchId: 2, stage: 'BID' })
    await flushPromises()

    expect(titles()).toEqual(['카드 1', '카드 3'])
    expect(tabLabels()).toEqual(['전체 5', '사전규격 0', '공고 1', '준비 2', '투찰 2', '결과 0'])
  })

  it('[4] 성공하면 「투찰로 옮겼습니다」 안내와 「되돌리기」가 뜨고, 성공 전에는 안내가 없다', async () => {
    await mountBoard({ width })

    await pickStage('카드 2', '투찰')
    expect(noticeText()).toBe('')

    moves[0].resolve({ watchId: 2, stage: 'BID' })
    await flushPromises()

    expect(noticeText()).toContain('투찰로 옮겼습니다')
    expect(undoButton().textContent.trim()).toBe('되돌리기')
  })

  it('[4] 사전규격으로 옮기면 안내 글자는 「사전규격으로 옮겼습니다」다', async () => {
    await mountBoard({ width })

    await pickStage('카드 2', '사전규격')
    moves[0].resolve({ watchId: 2, stage: 'PRE_SPEC' })
    await flushPromises()

    expect(noticeText()).toContain('사전규격으로 옮겼습니다')
  })

  it('[4] 「되돌리기」를 누르면 같은 API로 이전 단계로 옮기고, 성공하면 줄이 돌아오고 안내가 닫힌다', async () => {
    await mountBoard({ width, path: '/plans?stage=PREP' })
    await pickStage('카드 2', '투찰')
    moves[0].resolve({ watchId: 2, stage: 'BID' })
    await flushPromises()
    expect(titles()).toEqual(['카드 1', '카드 3'])
    expect(document.body.querySelector('.v-snackbar--active')).not.toBeNull()

    undoButton().click()
    await flushPromises()
    expect(moveStage).toHaveBeenCalledTimes(2)
    expect(moveStage).toHaveBeenLastCalledWith(2, 'PREP')
    moves[1].resolve({ watchId: 2, stage: 'PREP' })
    await flushPromises()

    expect(titles()).toEqual(['카드 2', '카드 1', '카드 3'])
    await vi.waitFor(() => expect(document.body.querySelector('.v-snackbar--active')).toBeNull())
  })

  // 12/17 예진 결정: 되돌리기 실패는 아래 안내 띠에 「되돌리지 못했습니다 · 다시 시도」로 보인다 (전에는 「옮겼습니다」 안내가 그대로 남았다)
  it('[4] 되돌리기가 실패하면 안내 띠가 「되돌리지 못했습니다 · 다시 시도」로 바뀌고, 그 줄 안에도 문구가 보인다', async () => {
    await mountBoard({ width })
    await pickStage('카드 2', '투찰')
    moves[0].resolve({ watchId: 2, stage: 'BID' })
    await flushPromises()

    undoButton().click()
    await flushPromises()
    moves[1].reject(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
    await flushPromises()

    await vi.waitFor(() => expect(noticeText()).toContain('되돌리지 못했습니다'))
    expect(noticeText()).not.toContain('투찰로 옮겼습니다')
    expect(undoButton().textContent.trim()).toBe('다시 시도')
    expect(document.body.querySelector('.v-snackbar--active')).not.toBeNull()
    expect(planCardOf('카드 2').find('[data-testid="plan-message"]').text()).toBe(
      '단계를 옮기지 못했습니다',
    )
  })

  it('[4] 「준비」 탭에서 되돌리기가 실패해 줄이 빠져도 안내 띠는 보이고, 「다시 시도」는 같은 API로 이전 단계로 다시 옮긴다', async () => {
    await mountBoard({ width, path: '/plans?stage=PREP' })
    await pickStage('카드 2', '투찰')
    moves[0].resolve({ watchId: 2, stage: 'BID' })
    await flushPromises()

    undoButton().click()
    await flushPromises()
    moves[1].reject(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
    await flushPromises()

    expect(titles()).toEqual(['카드 1', '카드 3'])
    await vi.waitFor(() => expect(noticeText()).toContain('되돌리지 못했습니다'))
    expect(document.body.querySelector('.v-snackbar--active')).not.toBeNull()

    undoButton().click()
    await flushPromises()
    expect(moveStage).toHaveBeenCalledTimes(3)
    expect(moveStage).toHaveBeenLastCalledWith(2, 'PREP')
    moves[2].resolve({ watchId: 2, stage: 'PREP' })
    await flushPromises()

    expect(titles()).toEqual(['카드 2', '카드 1', '카드 3'])
    await vi.waitFor(() => expect(document.body.querySelector('.v-snackbar--active')).toBeNull())
  })

  it.each([
    [
      '409 WATCH_GAVE_UP',
      new ApiError({ code: 'WATCH_GAVE_UP', message: 'x', status: 409 }),
      '포기한 카드입니다',
    ],
    [
      '404',
      new ApiError({ code: 'WATCH_NOT_FOUND', message: 'x', status: 404 }),
      '찾을 수 없는 카드입니다',
    ],
    ['네트워크 오류', new Error('Network Error'), '단계를 옮기지 못했습니다'],
  ])(
    '[4] 옮기기가 %s로 실패하면 줄은 원래 단계에 남고 그 줄 안에만 오류 문구가 보이며 안내는 없다',
    async (_label, failure, expected) => {
      await mountBoard({ width, path: '/plans?stage=PREP' })

      await pickStage('카드 2', '투찰')
      moves[0].reject(failure)
      await flushPromises()

      expect(titles()).toEqual(['카드 1', '카드 2', '카드 3'])
      expect(stageOf('카드 2')).toBe('준비')
      expect(planCardOf('카드 2').find('[data-testid="plan-message"]').text()).toBe(expected)
      expect(planCardOf('카드 1').find('[data-testid="plan-message"]').text()).toBe('')
      expect(
        planCardOf('카드 2').find('[data-testid="plan-message"]').attributes('aria-live'),
      ).toBe('polite')
      expect(noticeText()).toBe('')
      await pickTab('ALL')
      expect(tabLabels()[3]).toBe('준비 3')
    },
  )

  it('[4] 그 줄을 다시 옮기기 시작하면 오류 문구가 사라지고, 같은 줄이 요청 중이면 다시 골라도 요청은 한 번이다', async () => {
    await mountBoard({ width })
    await pickStage('카드 2', '투찰')
    moves[0].reject(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
    await flushPromises()
    expect(planCardOf('카드 2').find('[data-testid="plan-message"]').text()).toBe(
      '단계를 옮기지 못했습니다',
    )

    await pickStage('카드 2', '공고')
    expect(planCardOf('카드 2').find('[data-testid="plan-message"]').text()).toBe('')

    await pickStage('카드 2', '결과')
    expect(moveStage).toHaveBeenCalledTimes(2)
  })
})
