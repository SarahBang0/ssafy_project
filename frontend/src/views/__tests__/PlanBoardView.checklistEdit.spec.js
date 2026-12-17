import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import {
  addChecklistItem,
  deleteChecklistItem,
  getBoard,
  getChecklist,
  updateChecklistItem,
} from '@/api/plans'
import PlanBoardView from '@/views/PlanBoardView.vue'

// FR-PLAN-01.13(3차 시안 C-1): 대화상자는 줄 본체 누르기가 아니라 「⋯ → 메모」로 연다 (열기 helper만 고쳤고 기대값은 그대로다).
// FR-PLAN-02.9 보드에서 항목 추가·삭제가 카드 n/m과 대화상자 진행률에 바로 반영된다 (체크리스트 9번).
// getBoard·getChecklist·add·delete는 목, 카드는 실제 PlanCard다. 대화상자는 body 쪽 오버레이라 wrapper를 문서에 붙인다.
vi.mock('@/api/plans', () => ({
  getBoard: vi.fn(),
  moveStage: vi.fn(),
  getChecklist: vi.fn(),
  updateChecklistItem: vi.fn(),
  addChecklistItem: vi.fn(),
  deleteChecklistItem: vi.fn(),
}))

const PC_WIDTH = 1280
const originalWidth = window.innerWidth

const planCard = (id) => ({
  watchId: id,
  stage: 'PREP',
  targetType: 'BID',
  bidNoticeNo: `R26BK${String(id).padStart(8, '0')}`,
  preSpecNo: null,
  title: `카드 ${id}`,
  demandAgencyName: '○○광역시 ○○구',
  closeAt: '2099-12-31T17:00:00+09:00',
  closed: false,
  canceled: false,
  checklistDone: 1,
  checklistTotal: 4,
})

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
let adds
let deletes
let wrapper

async function mountBoard() {
  window.innerWidth = PC_WIDTH
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
  const blank = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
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
  adds = []
  deletes = []
  vi.mocked(getBoard).mockReset()
  vi.mocked(getBoard).mockResolvedValue({ items: [planCard(1), planCard(2)], collectedAt: null })
  vi.mocked(getChecklist).mockReset()
  vi.mocked(getChecklist).mockImplementation(() => {
    const pending = deferred()
    loads.push(pending)
    return pending.promise
  })
  vi.mocked(updateChecklistItem).mockReset()
  vi.mocked(addChecklistItem).mockReset()
  vi.mocked(addChecklistItem).mockImplementation(() => {
    const pending = deferred()
    adds.push(pending)
    return pending.promise
  })
  vi.mocked(deleteChecklistItem).mockReset()
  vi.mocked(deleteChecklistItem).mockImplementation(() => {
    const pending = deferred()
    deletes.push(pending)
    return pending.promise
  })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
  window.innerWidth = originalWidth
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
const openAndLoad = async (id = 1) => {
  await pressMemo(id)
  await flushPromises()
  loads.at(-1).resolve({ items: CHECKLIST })
  await flushPromises()
}
const addButton = () =>
  [...dialog().querySelectorAll('button')].find((b) => b.textContent.trim() === '추가')
const addItem = async (text) => {
  const field = dialog().querySelector('input[aria-label="직접 항목 추가"]')
  field.value = text
  field.dispatchEvent(new Event('input', { bubbles: true }))
  await flushPromises()
  await click(addButton())
}
const remove = (title) => click(dialog().querySelector(`button[aria-label="${title} 삭제"]`))

describe('PlanBoardView 항목 추가·삭제 → 카드 n/m (FR-PLAN-02.9)', () => {
  it('[9] 추가 성공이면 그 카드의 전체가 +1 (완료는 그대로)이고 대화상자 진행률도 같이 바뀐다', async () => {
    await mountBoard()
    await openAndLoad(1)
    expect(cardProgress(1)).toBe('체크리스트 2/3')

    await addItem('새 항목')
    expect(cardProgress(1)).toBe('체크리스트 2/3')
    adds[0].resolve({ itemId: 21, title: '새 항목', done: false, sortOrder: 3 })
    await flushPromises()

    expect(cardProgress(1)).toBe('체크리스트 2/4')
    expect(dialogMeta()).toContain('진행률 2/4')
    expect(cardProgress(2)).toBe('체크리스트 1/4')
  })

  it('[9] 안 한 항목을 지우면 전체만 −1, 완료한 항목을 지우면 완료도 −1이다', async () => {
    await mountBoard()
    await openAndLoad(1)

    await remove('가격 결정')
    deletes[0].resolve(null)
    await flushPromises()
    expect(cardProgress(1)).toBe('체크리스트 2/2')
    expect(dialogMeta()).toContain('진행률 2/2')

    await remove('서류 확인')
    deletes[1].resolve(null)
    await flushPromises()
    expect(cardProgress(1)).toBe('체크리스트 1/1')
    expect(dialogMeta()).toContain('진행률 1/1')
  })

  it('[9] 추가·삭제가 실패하면 카드 n/m은 그대로다', async () => {
    await mountBoard()
    await openAndLoad(1)

    await addItem('새 항목')
    adds[0].reject(apiError(500))
    await flushPromises()
    await remove('서류 확인')
    deletes[0].reject(apiError(500))
    await flushPromises()

    expect(cardProgress(1)).toBe('체크리스트 2/3')
    expect(dialogMeta()).toContain('진행률 2/3')
  })

  it('[9] 대화상자를 닫은 뒤 끝난 추가·삭제 성공도 카드 n/m에 반영된다', async () => {
    await mountBoard()
    await openAndLoad(1)
    await addItem('새 항목')
    await remove('제안서')
    await click(dialog().querySelector('button[aria-label="닫기"]'))
    await vi.waitFor(() => expect(isOpen()).toBe(false))

    adds[0].resolve({ itemId: 21, title: '새 항목', done: false, sortOrder: 3 })
    deletes[0].resolve(null)
    await flushPromises()

    expect(cardProgress(1)).toBe('체크리스트 1/3')
  })

  it('[9] 요청을 시작한 뒤 같은 카드의 불러오기가 n/m을 서버값으로 다시 맞췄다면 카드 n/m을 또 바꾸지 않는다', async () => {
    await mountBoard()
    await openAndLoad(1)
    await addItem('새 항목')
    await click(dialog().querySelector('button[aria-label="닫기"]'))
    await vi.waitFor(() => expect(isOpen()).toBe(false))
    await openAndLoad(1)
    expect(cardProgress(1)).toBe('체크리스트 2/3')

    adds[0].resolve({ itemId: 21, title: '새 항목', done: false, sortOrder: 3 })
    await flushPromises()

    expect(cardProgress(1)).toBe('체크리스트 2/3')
  })
})
