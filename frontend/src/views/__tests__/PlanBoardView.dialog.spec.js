// FR-PLAN-01.13(3차 시안 C-1): 대화상자는 줄 본체 누르기(·Enter·Space)가 아니라 「⋯ → 메모」로 연다. 열기 helper · 초점 돌아오는 곳(「⋯」 버튼) 기대값만 고쳤고 대화상자 안 동작 기대값은 그대로다.
// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getBoard, getChecklist, updateChecklistItem } from '@/api/plans'
import PlanBoardView from '@/views/PlanBoardView.vue'

// FR-PLAN-02.8 보드에서 카드 대화상자 열기·체크 (체크리스트 1·3·4·5·6·9번).
// getBoard·getChecklist·updateChecklistItem은 목, 카드는 실제 PlanCard, 창 너비는 resize로 바꾼다.
// 대화상자는 body 쪽 오버레이라 wrapper는 문서에 붙이고, 창 안은 document.body에서 찾는다.
vi.mock('@/api/plans', () => ({
  getBoard: vi.fn(),
  moveStage: vi.fn(),
  getChecklist: vi.fn(),
  updateChecklistItem: vi.fn(),
}))

const PC_WIDTH = 1280
const MOBILE_WIDTH = 360
const originalWidth = window.innerWidth

const planCard = (id, stage, overrides = {}) => ({
  watchId: id,
  stage,
  targetType: 'BID',
  bidNoticeNo: `R26BK${String(id).padStart(8, '0')}`,
  preSpecNo: null,
  title: `카드 ${id}`,
  demandAgencyName: '○○광역시 ○○구',
  closeAt: '2099-12-05T17:00:00+09:00',
  closed: false,
  canceled: false,
  checklistDone: 1,
  checklistTotal: 4,
  ...overrides,
})

// PREP = 1·2·3
const ITEMS = [
  planCard(1, 'PREP'),
  planCard(2, 'PREP', { canceled: true }),
  planCard(3, 'PREP', { closed: true, closeAt: '2020-01-01T00:00:00+09:00' }),
]

// 서버가 준 체크리스트: 카드의 값(1/4)과 다른 2/3이다
const CHECKLIST = [
  { itemId: 11, title: '서류 확인', done: true, sortOrder: 0 },
  { itemId: 12, title: '제안서', done: true, sortOrder: 1 },
  { itemId: 13, title: '가격 결정', done: false, sortOrder: 2 },
]

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

let loads
let updates
let router
let wrapper

async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

async function mountBoard({ width = PC_WIDTH } = {}) {
  await setWidth(width)
  const blank = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/bids', component: blank },
      { path: '/bids/:bidNo', component: blank },
      { path: '/plans', component: PlanBoardView },
    ],
  })
  await router.push('/plans')
  await router.isReady()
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
  loads = []
  updates = []
  vi.mocked(getBoard).mockReset()
  vi.mocked(getBoard).mockResolvedValue({ items: ITEMS, collectedAt: null })
  vi.mocked(getChecklist).mockReset()
  vi.mocked(getChecklist).mockImplementation(() => {
    const pending = deferred()
    loads.push(pending)
    return pending.promise
  })
  vi.mocked(updateChecklistItem).mockReset()
  vi.mocked(updateChecklistItem).mockImplementation(() => {
    const pending = deferred()
    updates.push(pending)
    return pending.promise
  })
})

afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
  await setWidth(originalWidth)
})

const apiError = (status = 500) => new ApiError({ code: 'X', message: '오류', status })
const dialog = () => document.body.querySelector('[role="dialog"]')
const isOpen = () => Boolean(dialog()?.classList.contains('v-overlay--active'))
// FR-PLAN-01.13: 줄 본체를 눌러 여는 길이 없어지고 「⋯ → 메모」로 연다. cardBody는 그 카드의 줄(.plan-card)이다.
const cardBody = (id) =>
  wrapper.findAll('.plan-card').find((row) => row.text().includes(`카드 ${id}`))
const menuButtonOf = (id) => cardBody(id).find('button[aria-label="카드 메뉴"]')
const cardProgress = (id) => cardBody(id).find('[data-testid="plan-checklist"]').text()
const dialogMeta = () => dialog().querySelector('[data-testid="dialog-meta"]').textContent.trim()
const checkbox = (title) =>
  [...dialog().querySelectorAll('input[type="checkbox"]')].find((input) =>
    input.closest('li').textContent.includes(title),
  )
const click = async (element) => {
  element.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }))
  await flushPromises()
}
// 「⋯ → 메모」: 실제 메뉴를 열어 「메모」 항목을 누른다
const pressMemo = async (id) => {
  await menuButtonOf(id).trigger('click')
  const item = await vi.waitFor(() => {
    const found = [...document.body.querySelectorAll('.v-overlay--active .v-list-item')].find(
      (el) => el.textContent.trim() === '메모 · 체크리스트',
    )
    expect(found).toBeTruthy()
    return found
  })
  await click(item)
}
const openCard = async (id) => {
  await pressMemo(id)
  await flushPromises()
}
const answerLoad = async (index = 0, items = CHECKLIST) => {
  loads[index].resolve({ items })
  await flushPromises()
}

describe('PlanBoardView 카드 대화상자 PC (FR-PLAN-02.8)', () => {
  it('[1] 「⋯ → 메모」를 누르면 대화상자가 열리고 그 카드의 getChecklist를 부른다', async () => {
    await mountBoard()
    expect(dialog()).toBeNull()

    await openCard(1)

    expect(isOpen()).toBe(true)
    expect(dialog().querySelector('[data-testid="dialog-title"]').textContent.trim()).toBe('카드 1')
    expect(getChecklist).toHaveBeenCalledTimes(1)
    expect(getChecklist).toHaveBeenCalledWith(1)
  })

  it('[1] 줄 본체를 눌러서는 열리지 않는다 (제목 링크는 상세로 가는 길이다)', async () => {
    await mountBoard()

    await cardBody(1).trigger('click')
    await cardBody(1).trigger('keydown', { key: 'Enter' })
    await flushPromises()

    expect(isOpen()).toBe(false)
    expect(getChecklist).not.toHaveBeenCalled()
  })

  it('[1] 취소된 카드·마감 지난 카드도 열린다', async () => {
    await mountBoard()

    await openCard(2)
    expect(isOpen()).toBe(true)
    expect(dialog().querySelector('[data-testid="dialog-title"]').textContent.trim()).toBe('카드 2')
    await click(dialog().querySelector('button[aria-label="닫기"]'))
    await vi.waitFor(() => expect(isOpen()).toBe(false))

    await openCard(3)
    expect(isOpen()).toBe(true)
    expect(dialog().querySelector('[data-testid="dialog-title"]').textContent.trim()).toBe('카드 3')
  })

  it('[3] 닫았다 다시 열면 getChecklist를 또 부른다', async () => {
    await mountBoard()
    await openCard(1)
    await click(dialog().querySelector('button[aria-label="닫기"]'))
    await vi.waitFor(() => expect(isOpen()).toBe(false))

    await openCard(1)

    expect(getChecklist).toHaveBeenCalledTimes(2)
  })

  it('[4] 불러오면 보드 카드의 n/m이 불러온 값(완료 수·전체 수)으로 맞춰진다', async () => {
    await mountBoard()
    expect(cardProgress(1)).toBe('체크리스트 1/4')
    await openCard(1)

    await answerLoad()

    expect(cardProgress(1)).toBe('체크리스트 2/3')
    expect(cardProgress(2)).toBe('체크리스트 1/4')
    expect(dialogMeta()).toContain('진행률 2/3')
  })

  it('[5] 체크하면 대화상자 진행률과 보드 카드 n/m이 같이 바로 늘고, 풀면 줄어든다', async () => {
    await mountBoard()
    await openCard(1)
    await answerLoad()

    await click(checkbox('가격 결정'))
    expect(cardProgress(1)).toBe('체크리스트 3/3')
    expect(dialogMeta()).toContain('진행률 3/3')

    await click(checkbox('서류 확인'))
    expect(cardProgress(1)).toBe('체크리스트 2/3')
    expect(dialogMeta()).toContain('진행률 2/3')
    expect(getChecklist).toHaveBeenCalledTimes(1)
  })

  it('[6] 체크가 실패하면 대화상자 진행률·보드 카드 n/m·체크가 모두 되돌아가고 항목 옆 문구가 뜬다', async () => {
    await mountBoard()
    await openCard(1)
    await answerLoad()
    await click(checkbox('가격 결정'))

    updates[0].reject(apiError(500))
    await flushPromises()

    expect(cardProgress(1)).toBe('체크리스트 2/3')
    expect(dialogMeta()).toContain('진행률 2/3')
    expect(checkbox('가격 결정').checked).toBe(false)
    expect(
      checkbox('가격 결정').closest('li').querySelector('[data-testid="checklist-message"]')
        .textContent,
    ).toContain('저장하지 못했습니다')
  })

  it('[6] 대화상자를 닫은 뒤 체크 요청이 실패해도 보드 카드 n/m은 되돌아간다', async () => {
    await mountBoard()
    await openCard(1)
    await answerLoad()
    await click(checkbox('가격 결정'))
    expect(cardProgress(1)).toBe('체크리스트 3/3')
    await click(dialog().querySelector('button[aria-label="닫기"]'))
    await vi.waitFor(() => expect(isOpen()).toBe(false))

    updates[0].reject(apiError(500))
    await flushPromises()

    expect(cardProgress(1)).toBe('체크리스트 2/3')
  })

  it('[9] 닫으면 연 줄의 「⋯」 버튼으로 포커스가 돌아온다', async () => {
    await mountBoard()
    menuButtonOf(1).element.focus()
    await openCard(1)
    await vi.waitFor(() => expect(dialog().contains(document.activeElement)).toBe(true))

    await click(dialog().querySelector('button[aria-label="닫기"]'))

    await vi.waitFor(() => expect(document.activeElement).toBe(menuButtonOf(1).element))
  })

  // FR-PLAN-01.14 (5차 검수 S22): 줄 가운데 체크리스트 진행 부분 버튼으로도 같은 창이 열린다
  it('[01.14] 체크리스트 진행 버튼을 누르면 같은 창이 열리고, 닫으면 초점이 그 버튼으로 돌아온다', async () => {
    await mountBoard()
    const button = cardBody(1).get('button[aria-label="카드 1 메모 · 체크리스트 열기"]')
    button.element.focus()
    await click(button.element)

    expect(isOpen()).toBe(true)
    expect(dialog().querySelector('[data-testid="dialog-title"]').textContent.trim()).toBe('카드 1')
    expect(getChecklist).toHaveBeenCalledWith(1)
    await vi.waitFor(() => expect(dialog().contains(document.activeElement)).toBe(true))

    await click(dialog().querySelector('button[aria-label="닫기"]'))
    await vi.waitFor(() => expect(document.activeElement).toBe(button.element))
  })

  it('[8] 대화상자의 「공고 상세 보기 →」는 /bids/{bidNoticeNo}로 간다', async () => {
    await mountBoard()
    await openCard(1)
    await answerLoad()

    const link = [...dialog().querySelectorAll('a')].find((a) =>
      a.textContent.includes('공고 상세 보기'),
    )

    expect(link.getAttribute('href')).toBe('/bids/R26BK00000001')
  })
})

describe('PlanBoardView 카드 대화상자 360 (FR-PLAN-02.8)', () => {
  it('[1] 360에서도 「⋯ → 메모」를 누르면 대화상자가 열리고 체크하면 카드 n/m이 같이 바뀐다', async () => {
    await mountBoard({ width: MOBILE_WIDTH })

    await openCard(1)
    await answerLoad()
    await click(checkbox('가격 결정'))

    expect(isOpen()).toBe(true)
    expect(getChecklist).toHaveBeenCalledWith(1)
    expect(cardProgress(1)).toBe('체크리스트 3/3')
    expect(dialogMeta()).toContain('진행률 3/3')
  })
})
