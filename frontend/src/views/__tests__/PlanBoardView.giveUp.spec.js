// FR-PLAN-01.13(3차 시안 C-1): 대화상자는 줄 본체 누르기가 아니라 「⋯ → 메모」로 연다. 칸 제목 건수(h2)는 탭 건수로, 줄 순서는 「전체」 탭의 서버 순서로 고쳤다. 포기 동작 기대값은 그대로다.
// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MYPAGE-01.8(12/08): 확정 시안 C2 · C3에 맞춰 문구만 고쳤다 (「입찰 과정 보드」→「입찰 진행 보드」, 「마감 가까운 순 · N건」→「찜한 공고 N건」, 「~어요」→하십시오체). 동작 기대값은 그대로.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getBoard, getChecklist, giveUp, moveStage } from '@/api/plans'
import PlanCard from '@/components/plan/PlanCard.vue'
import PlanBoardView from '@/views/PlanBoardView.vue'

// FR-PLAN-01.11 보드 쪽 포기 (화면). getBoard·giveUp·moveStage·getChecklist는 목, 카드·확인 창·대화상자는 실제 컴포넌트다.
// 확인 창과 대화상자는 body 쪽 오버레이라 wrapper는 문서에 붙이고, 창 안은 document.body에서 찾는다.
vi.mock('@/api/plans', () => ({
  getBoard: vi.fn(),
  giveUp: vi.fn(),
  moveStage: vi.fn(),
  getChecklist: vi.fn(),
  updateChecklistItem: vi.fn(),
}))

const PC_WIDTH = 1280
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
  closeAt: '2099-12-05T17:00:00+09:00',
  closed: false,
  canceled: false,
  checklistDone: 1,
  checklistTotal: 4,
})

// PREP = 1·2·3, NOTICE = 4
const ITEMS = [planCard(1, 'PREP'), planCard(4, 'NOTICE'), planCard(2, 'PREP'), planCard(3, 'PREP')]

let giveUps
let wrapper

async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

async function mountBoard() {
  await setWidth(PC_WIDTH)
  const blank = { render: () => null }
  const router = createRouter({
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
  giveUps = []
  vi.mocked(getBoard).mockReset()
  vi.mocked(getBoard).mockImplementation(() =>
    Promise.resolve({ items: ITEMS.map((c) => ({ ...c })), collectedAt: null }),
  )
  vi.mocked(getChecklist).mockReset()
  vi.mocked(getChecklist).mockResolvedValue({ items: [] })
  vi.mocked(moveStage).mockReset()
  vi.mocked(moveStage).mockImplementation(() => new Promise(() => {}))
  vi.mocked(giveUp).mockReset()
  vi.mocked(giveUp).mockImplementation(() => {
    const pending = deferred()
    giveUps.push(pending)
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
const overlays = () => [...document.body.querySelectorAll('[role="dialog"].v-overlay--active')]
const cardDialog = () => overlays().find((d) => d.querySelector('[data-testid="dialog-title"]'))
const confirmWindow = () => overlays().find((d) => d.textContent.includes('보드에서 빼시겠습니까?'))
const buttonIn = (root, text) =>
  [...root.querySelectorAll('button')].find((b) => b.textContent.trim() === text)
const click = async (element) => {
  element.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }))
  await flushPromises()
}
const pressEscape = async (root) => {
  root
    .querySelector('.v-overlay__content')
    .dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
  await flushPromises()
}
const titles = () =>
  wrapper.findAllComponents(PlanCard).map((c) => c.find('[data-testid="plan-title"]').text())
const planCardOf = (title) =>
  wrapper
    .findAllComponents(PlanCard)
    .find((c) => c.find('[data-testid="plan-title"]').text() === title)
const cardMessage = (title) => planCardOf(title).find('[data-testid="plan-message"]').text()
// 탭 이름 + 건수 (칸 제목 건수를 대신한다)
const headings = () =>
  wrapper.findAll('[role="tab"]').map((t) => t.text().replace(/\s+/g, ' ').trim())
// 화면이 갱신되기를 기다렸다가 요소를 돌려준다. flushPromises 한 번에 기대면 느린 CI에서 아직 안 그려진 요소를 찾는다.
const waitForElement = (find) =>
  vi.waitFor(
    () => {
      const element = find()
      expect(element).toBeTruthy()
      return element
    },
    { timeout: 3000 },
  )
const confirmShown = () => waitForElement(confirmWindow)
// 카드 메뉴에서 「포기」: 실제 「…」 메뉴를 연다. 메뉴가 열려 「포기」 항목이 보일 때까지 기다리고, 눌러서 확인 창이 뜰 때까지 기다린다.
const giveUpFromMenu = async (title) => {
  await planCardOf(title).find('button[aria-label="카드 메뉴"]').trigger('click')
  const item = await waitForElement(() =>
    [...document.body.querySelectorAll('.v-overlay--active .v-list-item')].find(
      (el) => el.textContent.trim() === '포기',
    ),
  )
  await click(item)
  await confirmShown()
}
// 「⋯ → 메모」로 카드 대화상자를 연다
const openCardDialog = async (title) => {
  await planCardOf(title).find('button[aria-label="카드 메뉴"]').trigger('click')
  const item = await waitForElement(() =>
    [...document.body.querySelectorAll('.v-overlay--active .v-list-item')].find(
      (el) => el.textContent.trim() === '메모 · 체크리스트',
    ),
  )
  await click(item)
  await waitForElement(cardDialog)
}
const giveUpFromDialog = async () => {
  const dialog = await waitForElement(cardDialog)
  await click(buttonIn(dialog, '포기 (보드에서 빼기)'))
  await confirmShown()
}
const confirmGiveUp = async () => {
  const confirm = await confirmShown()
  await click(buttonIn(confirm, '포기'))
}

describe('PlanBoardView 보드 쪽 포기 (FR-PLAN-01.11)', () => {
  it('[1] 카드 「…」 메뉴의 「포기」를 누르면 확인 창이 뜨고 아직 요청은 없다', async () => {
    await mountBoard()

    await giveUpFromMenu('카드 2')

    const confirm = confirmWindow()
    expect(confirm).toBeTruthy()
    expect(confirm.querySelector('h2').textContent.trim()).toBe('보드에서 빼시겠습니까?')
    expect(confirm.textContent).toContain('보드에서 뺍니다. 찜한 공고에서 되돌릴 수 있습니다')
    expect(buttonIn(confirm, '포기')).toBeTruthy()
    expect(buttonIn(confirm, '취소')).toBeTruthy()
    expect(giveUp).not.toHaveBeenCalled()
  })

  it('[2] 대화상자 왼편에 「포기 (보드에서 빼기)」(error 글자 버튼)가 있고 누르면 같은 확인 창이 뜬다', async () => {
    await mountBoard()
    await openCardDialog('카드 2')

    const buttons = [...cardDialog().querySelectorAll('.v-card-actions .v-btn')].map((b) =>
      b.textContent.trim(),
    )
    expect(buttons).toEqual(['포기 (보드에서 빼기)', '공고 상세 보기 →'])
    const giveUpButton = buttonIn(cardDialog(), '포기 (보드에서 빼기)')
    expect(giveUpButton.classList.contains('text-error')).toBe(true)
    expect(giveUpButton.classList.contains('v-btn--variant-text')).toBe(true)

    await giveUpFromDialog()

    expect(confirmWindow().querySelector('h2').textContent.trim()).toBe('보드에서 빼시겠습니까?')
    expect(giveUp).not.toHaveBeenCalled()
  })

  it.each([
    ['「취소」', (root) => click(buttonIn(root, '취소'))],
    ['Esc', (root) => pressEscape(root)],
  ])(
    '[3] %s를 누르면 요청 없이 확인 창만 닫히고 카드·대화상자는 그대로다',
    async (_name, dismiss) => {
      await mountBoard()
      await openCardDialog('카드 2')
      await giveUpFromDialog()
      const confirm = confirmWindow()
      // Vuetify가 맨 위 창을 정하는 것은 한 틱 뒤다 (사람이 Esc를 누르기 전에 끝나 있다)
      await new Promise((resolve) => setTimeout(resolve, 0))

      await dismiss(confirm)

      await vi.waitFor(() => expect(confirmWindow()).toBeUndefined())
      expect(giveUp).not.toHaveBeenCalled()
      expect(titles()).toContain('카드 2')
      expect(cardDialog()).toBeTruthy()
    },
  )

  it('[4] 메뉴에서 확인하면 확인 창이 바로 닫히고 giveUp 한 번, 성공하면 카드가 빠지고 탭 건수가 준다', async () => {
    await mountBoard()
    expect(headings()).toEqual(['전체 4', '사전규격 0', '공고 1', '준비 3', '투찰 0', '결과 0'])
    await giveUpFromMenu('카드 2')

    await confirmGiveUp()

    expect(giveUp).toHaveBeenCalledTimes(1)
    expect(giveUp).toHaveBeenCalledWith(2)
    await vi.waitFor(() => expect(confirmWindow()).toBeUndefined())
    expect(titles()).toContain('카드 2')

    giveUps[0].resolve(null)
    await flushPromises()

    expect(titles()).toEqual(['카드 1', '카드 4', '카드 3'])
    expect(headings()).toEqual(['전체 3', '사전규격 0', '공고 1', '준비 2', '투찰 0', '결과 0'])
    expect(getBoard).toHaveBeenCalledTimes(1)
  })

  it('[4] 대화상자에서 확인해 성공하면 카드가 빠지고 열려 있던 대화상자도 닫힌다', async () => {
    await mountBoard()
    await openCardDialog('카드 2')
    await giveUpFromDialog()

    await confirmGiveUp()
    giveUps[0].resolve(null)
    await flushPromises()

    expect(giveUp).toHaveBeenCalledWith(2)
    expect(titles()).not.toContain('카드 2')
    await vi.waitFor(() => expect(cardDialog()).toBeUndefined())
  })

  it.each([
    ['404', apiError(404), '찾을 수 없는 카드입니다'],
    ['500', apiError(500), '포기하지 못했습니다'],
    ['네트워크 오류', new Error('Network Error'), '포기하지 못했습니다'],
  ])(
    '[5] 메뉴에서 한 포기가 %s로 실패하면 카드는 그대로고 그 카드 안에만 문구가 보인다',
    async (_name, failure, expected) => {
      await mountBoard()
      await giveUpFromMenu('카드 2')
      await confirmGiveUp()

      giveUps[0].reject(failure)
      await flushPromises()

      expect(titles()).toEqual(['카드 1', '카드 4', '카드 2', '카드 3'])
      expect(cardMessage('카드 2')).toBe(expected)
      expect(cardMessage('카드 1')).toBe('')
      expect(headings()).toContain('준비 3')
    },
  )

  it('[5] 대화상자에서 한 포기가 실패하면 대화상자 안(액션 근처)에 문구가 보이고 카드·대화상자는 그대로다', async () => {
    await mountBoard()
    await openCardDialog('카드 2')
    await giveUpFromDialog()
    await confirmGiveUp()

    giveUps[0].reject(apiError(500))
    await flushPromises()

    const message = cardDialog().querySelector('[data-testid="give-up-message"]')
    expect(message.textContent.trim()).toBe('포기하지 못했습니다')
    expect(message.getAttribute('aria-live')).toBe('polite')
    expect(message.classList.contains('text-error')).toBe(true)
    expect(titles()).toContain('카드 2')
    expect(cardMessage('카드 2')).toBe('')
  })

  it('[5] 대화상자에서 포기한 뒤 요청 중에 대화상자를 닫고 실패하면 문구는 카드 안에 보인다', async () => {
    await mountBoard()
    await openCardDialog('카드 2')
    await giveUpFromDialog()
    await confirmGiveUp()
    await click(cardDialog().querySelector('button[aria-label="닫기"]'))
    await vi.waitFor(() => expect(cardDialog()).toBeUndefined())

    giveUps[0].reject(apiError(500))
    await flushPromises()

    expect(cardMessage('카드 2')).toBe('포기하지 못했습니다')
  })

  it('[6] 요청 중에는 대화상자 버튼이 loading이고, 같은 카드를 다시 포기해도 요청은 한 번이다', async () => {
    await mountBoard()
    await openCardDialog('카드 2')
    await giveUpFromDialog()
    await confirmGiveUp()
    expect(cardDialog().querySelector('button.v-btn--loading')).toBeTruthy()

    await giveUpFromMenu('카드 2')
    await confirmGiveUp()

    expect(giveUp).toHaveBeenCalledTimes(1)

    giveUps[0].reject(apiError(500))
    await flushPromises()
    expect(cardDialog().querySelector('button.v-btn--loading')).toBeNull()
  })

  it('[7] 실패 문구는 그 카드를 다시 포기하기 시작하면 지워진다', async () => {
    await mountBoard()
    await giveUpFromMenu('카드 2')
    await confirmGiveUp()
    giveUps[0].reject(apiError(500))
    await flushPromises()
    expect(cardMessage('카드 2')).toBe('포기하지 못했습니다')

    await giveUpFromMenu('카드 2')
    await confirmGiveUp()

    expect(giveUp).toHaveBeenCalledTimes(2)
    expect(cardMessage('카드 2')).toBe('')
  })

  it('[7] 실패 문구는 그 카드를 옮기기 시작하면 지워진다', async () => {
    await mountBoard()
    await giveUpFromMenu('카드 2')
    await confirmGiveUp()
    giveUps[0].reject(apiError(404))
    await flushPromises()
    expect(cardMessage('카드 2')).toBe('찾을 수 없는 카드입니다')

    planCardOf('카드 2').vm.$emit('move', ITEMS[2], 'BID')
    await flushPromises()

    expect(moveStage).toHaveBeenCalledWith(2, 'BID')
    expect(cardMessage('카드 2')).toBe('')
  })

  it('[8] 보드에도 대화상자에도 「되돌리기」 글자가 없다', async () => {
    await mountBoard()
    await openCardDialog('카드 2')

    expect(wrapper.text()).not.toContain('되돌리기')
    expect(cardDialog().textContent).not.toContain('되돌리기')
    await giveUpFromDialog()
    expect(confirmWindow().textContent).not.toContain('되돌리기')
  })
})
