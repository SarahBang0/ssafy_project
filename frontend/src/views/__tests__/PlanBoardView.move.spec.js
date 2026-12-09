// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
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

async function mountBoard({ width = PC_WIDTH, items = ITEMS } = {}) {
  await setWidth(width)
  const blank = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/bids', component: blank },
      { path: '/plans', component: PlanBoardView },
    ],
  })
  await router.push('/plans')
  await router.isReady()
  getBoard.mockResolvedValue({ items: items.map((c) => ({ ...c })), collectedAt: null })
  wrapper = mount(PlanBoardView, { global: { plugins: [router] } })
  await flushPromises()
}

beforeEach(() => {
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
  await setWidth(originalWidth)
})

const norm = (text) => text.replace(/\s+/g, ' ').trim()
const column = (stage) => wrapper.find(`[data-testid="board-column-${stage}"]`)
const titles = (root) =>
  root.findAllComponents(PlanCard).map((c) => c.find('[data-testid="plan-title"]').text())
const headings = () => wrapper.findAll('h2').map((h) => norm(h.text()))
const tabs = () => wrapper.findAll('[role="tab"]')
const planCardOf = (title) =>
  wrapper
    .findAllComponents(PlanCard)
    .find((c) => c.find('[data-testid="plan-title"]').text() === title)
const dragWrapper = (title) => planCardOf(title).element.closest('[data-testid="plan-draggable"]')

async function dragTo(title, stage) {
  const source = wrapper
    .findAll('[data-testid="plan-draggable"]')
    .find((w) => w.element === dragWrapper(title))
  await source.trigger('dragstart')
  await column(stage).trigger('dragover')
  await column(stage).trigger('drop')
}

describe('PlanBoardView 카드 옮기기 (FR-PLAN-01.10) PC', () => {
  it('[6] PC에서는 카드를 감싼 요소가 draggable="true"다', async () => {
    await mountBoard()

    const wrappers = wrapper.findAll('[data-testid="plan-draggable"]')
    expect(wrappers).toHaveLength(5)
    wrappers.forEach((w) => expect(w.attributes('draggable')).toBe('true'))
  })

  it('[1][2][6] 다른 칸에 끌어다 놓으면 moveStage를 부르고 도착 칸 맨 위로 즉시 가며 건수가 바뀐다', async () => {
    await mountBoard()
    expect(headings()).toEqual(['사전규격 0', '공고 1', '준비 3', '투찰 1', '결과 0'])

    await dragTo('카드 2', 'BID')

    expect(moveStage).toHaveBeenCalledTimes(1)
    expect(moveStage).toHaveBeenCalledWith(2, 'BID')
    expect(titles(column('BID'))).toEqual(['카드 2', '카드 5'])
    expect(titles(column('PREP'))).toEqual(['카드 1', '카드 3'])
    expect(headings()).toEqual(['사전규격 0', '공고 1', '준비 2', '투찰 2', '결과 0'])

    moves[0].resolve({ watchId: 2, stage: 'BID' })
    await flushPromises()
    expect(getBoard).toHaveBeenCalledTimes(1)
    expect(headings()).toEqual(['사전규격 0', '공고 1', '준비 2', '투찰 2', '결과 0'])
  })

  it('[6] 같은 칸에 놓으면 요청이 없다', async () => {
    await mountBoard()

    await dragTo('카드 2', 'PREP')

    expect(moveStage).not.toHaveBeenCalled()
    expect(titles(column('PREP'))).toEqual(['카드 1', '카드 2', '카드 3'])
  })

  it('[6] 끌기를 시작하지 않은 dragover·drop은 받지 않는다', async () => {
    await mountBoard()

    const over = await column('BID').trigger('dragover')
    await column('BID').trigger('drop')

    expect(over).toBeUndefined()
    expect(moveStage).not.toHaveBeenCalled()
    expect(column('BID').classes()).not.toContain('border-primary')
  })

  it('[6] 칸은 dragover를 허용한다 (preventDefault)', async () => {
    await mountBoard()
    await wrapper.findAll('[data-testid="plan-draggable"]')[0].trigger('dragstart')

    const event = new Event('dragover', { bubbles: true, cancelable: true })
    column('BID').element.dispatchEvent(event)

    expect(event.defaultPrevented).toBe(true)
  })

  it('[7] 끌고 있는 동안 올라간 칸에만 primary 테두리가 있고 dragleave·drop·dragend에서 지워진다', async () => {
    await mountBoard()
    const source = wrapper.findAll('[data-testid="plan-draggable"]')[0]
    await source.trigger('dragstart')
    expect(column('BID').classes()).not.toContain('border-primary')

    await column('BID').trigger('dragover')
    expect(column('BID').classes()).toEqual(
      expect.arrayContaining(['border-primary', 'border-opacity-100']),
    )
    expect(column('NOTICE').classes()).not.toContain('border-primary')

    await column('BID').trigger('dragleave')
    expect(column('BID').classes()).not.toContain('border-primary')

    await column('NOTICE').trigger('dragover')
    expect(column('NOTICE').classes()).toContain('border-primary')
    await column('NOTICE').trigger('drop')
    expect(column('NOTICE').classes()).not.toContain('border-primary')

    await wrapper.findAll('[data-testid="plan-draggable"]')[0].trigger('dragstart')
    await column('RESULT').trigger('dragover')
    expect(column('RESULT').classes()).toContain('border-primary')
    await wrapper.findAll('[data-testid="plan-draggable"]')[0].trigger('dragend')
    expect(column('RESULT').classes()).not.toContain('border-primary')
  })

  it('[8] PlanCard의 move 이벤트(「…」 메뉴)가 같은 move 함수로 가 moveStage를 부른다', async () => {
    await mountBoard()

    planCardOf('카드 3').vm.$emit('move', ITEMS[4], 'RESULT')
    await flushPromises()

    expect(moveStage).toHaveBeenCalledWith(3, 'RESULT')
    expect(titles(column('RESULT'))).toEqual(['카드 3'])
  })

  it('[4] 실패하면 카드가 원래 자리로 돌아가고 그 카드 안에만 문구가 보인다', async () => {
    await mountBoard()

    await dragTo('카드 2', 'BID')
    moves[0].reject(new ApiError({ code: 'WATCH_GAVE_UP', message: 'x', status: 409 }))
    await flushPromises()

    expect(titles(column('PREP'))).toEqual(['카드 1', '카드 2', '카드 3'])
    expect(titles(column('BID'))).toEqual(['카드 5'])
    const messages = wrapper
      .findAllComponents(PlanCard)
      .map((c) => [
        c.find('[data-testid="plan-title"]').text(),
        c.find('[data-testid="plan-message"]').text(),
      ])
    expect(messages).toEqual(
      expect.arrayContaining([
        ['카드 2', '포기한 카드입니다'],
        ['카드 1', ''],
        ['카드 3', ''],
      ]),
    )
    expect(planCardOf('카드 2').find('[data-testid="plan-message"]').attributes('aria-live')).toBe(
      'polite',
    )
  })

  it('[4] 그 카드를 다시 옮기기 시작하면 문구가 사라진다', async () => {
    await mountBoard()
    await dragTo('카드 2', 'BID')
    moves[0].reject(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
    await flushPromises()
    expect(planCardOf('카드 2').find('[data-testid="plan-message"]').text()).toBe(
      '단계를 옮기지 못했습니다',
    )

    await dragTo('카드 2', 'NOTICE')

    expect(planCardOf('카드 2').find('[data-testid="plan-message"]').text()).toBe('')
  })

  it('[5] 같은 카드가 요청 중이면 다시 끌어 놓아도 무시한다', async () => {
    await mountBoard()
    await dragTo('카드 2', 'BID')

    await dragTo('카드 2', 'NOTICE')

    expect(moveStage).toHaveBeenCalledTimes(1)
    expect(titles(column('BID'))).toEqual(['카드 2', '카드 5'])
  })

  it('[9] 결과 칸에 카드가 들어오면 빈 안내가 사라지고 실패해 돌아가면 다시 보인다 (결과 입력은 없다)', async () => {
    await mountBoard()
    expect(column('RESULT').find('.board-result-empty').exists()).toBe(true)

    await dragTo('카드 5', 'RESULT')
    expect(column('RESULT').find('.board-result-empty').exists()).toBe(false)
    expect(titles(column('RESULT'))).toEqual(['카드 5'])
    expect(column('RESULT').text()).not.toMatch(/낙찰|유찰/)

    moves[0].reject(new Error('Network Error'))
    await flushPromises()
    expect(column('RESULT').find('.board-result-empty').exists()).toBe(true)
    expect(titles(column('BID'))).toEqual(['카드 5'])
  })
})

describe('PlanBoardView 카드 옮기기 (FR-PLAN-01.10) 360', () => {
  it('[6] 360(탭)에서는 draggable이 아니다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })

    const wrappers = wrapper.findAll('[data-testid="plan-draggable"]')
    expect(wrappers).toHaveLength(3)
    wrappers.forEach((w) => expect(w.attributes('draggable')).not.toBe('true'))
  })

  it('[8][2] 선택(PlanCard move)으로 옮기면 moveStage가 불리고 탭 숫자가 바로 바뀐다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    expect(tabs().map((t) => t.attributes('aria-label'))).toEqual([
      '사전규격 0건',
      '공고 1건',
      '준비 3건',
      '투찰 1건',
      '결과 0건',
    ])

    planCardOf('카드 2').vm.$emit('move', ITEMS[2], 'BID')
    await flushPromises()

    expect(moveStage).toHaveBeenCalledWith(2, 'BID')
    expect(tabs().map((t) => t.attributes('aria-label'))).toEqual([
      '사전규격 0건',
      '공고 1건',
      '준비 2건',
      '투찰 2건',
      '결과 0건',
    ])
    expect(titles(wrapper)).toEqual(['카드 1', '카드 3'])
    expect(getBoard).toHaveBeenCalledTimes(1)
  })

  it('[11] 탭 접근 이름이 「준비 3건」이고 보이는 글자는 이름 위·건수 아래 그대로다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })

    const prep = tabs().find((t) => t.attributes('aria-label') === '준비 3건')
    expect(prep).toBeDefined()
    expect(norm(prep.text())).toBe('준비3')
    const spans = prep.findAll('.d-flex > span')
    expect(spans.map((s) => s.text())).toEqual(['준비', '3'])
  })

  it('[3][4] 360에서 실패하면 되돌아와 그 카드 안에 문구가 보이고 탭 숫자도 복원된다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })

    planCardOf('카드 2').vm.$emit('move', ITEMS[2], 'BID')
    await flushPromises()
    moves[0].reject(new ApiError({ code: 'WATCH_NOT_FOUND', message: 'x', status: 404 }))
    await flushPromises()

    expect(titles(wrapper)).toEqual(['카드 1', '카드 2', '카드 3'])
    expect(tabs().find((t) => t.attributes('aria-label') === '준비 3건')).toBeDefined()
    expect(planCardOf('카드 2').find('[data-testid="plan-message"]').text()).toBe(
      '찾을 수 없는 카드입니다',
    )
  })

  it('[9] 결과 탭은 카드가 들어오면 빈 안내가 사라진다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })
    planCardOf('카드 2').vm.$emit('move', ITEMS[2], 'RESULT')
    await flushPromises()

    await tabs()
      .find((t) => t.attributes('aria-label') === '결과 1건')
      .trigger('click')
    await flushPromises()

    expect(wrapper.find('.board-result-empty').exists()).toBe(false)
    expect(titles(wrapper)).toEqual(['카드 2'])
  })
})
