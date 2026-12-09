// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import {
  addChecklistItem,
  deleteChecklistItem,
  getChecklist,
  updateChecklistItem,
} from '@/api/plans'
import PlanCardDialog from '@/components/plan/PlanCardDialog.vue'

// FR-PLAN-02.9 카드 대화상자의 항목 추가·삭제 (체크리스트 1·2·3·4·5·6·7·8·9·10·11번). API는 목이다.
// v-dialog는 body 쪽 오버레이라 컴포넌트는 문서에 붙이고, 창 안은 document.body에서 찾는다.
vi.mock('@/api/plans', () => ({
  getChecklist: vi.fn(),
  updateChecklistItem: vi.fn(),
  addChecklistItem: vi.fn(),
  deleteChecklistItem: vi.fn(),
}))

const NOW = new Date('2026-12-02T10:00:00+09:00')

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

const bidCard = (overrides = {}) => ({
  watchId: 7,
  stage: 'PREP',
  targetType: 'BID',
  bidNoticeNo: 'R26BK00000007',
  preSpecNo: null,
  title: '2026년 스마트 민원 안내 시스템 구축 용역',
  demandAgencyName: '○○광역시 ○○구',
  closeAt: '2026-12-03T17:00:00+09:00',
  closed: false,
  canceled: false,
  checklistDone: 1,
  checklistTotal: 2,
  ...overrides,
})

const ITEMS = [
  { itemId: 11, title: '서류 확인', done: true, sortOrder: 0 },
  { itemId: 12, title: '제안서', done: false, sortOrder: 1 },
]

let wrapper
let loads
let adds
let deletes
let updates

async function mountDialog({ items = ITEMS, answerLoad = true } = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/bids/:bidNo', component: { render: () => null } }],
  })
  await router.push('/bids/x')
  await router.isReady()
  wrapper = mount(PlanCardDialog, {
    props: { modelValue: true, card: bidCard(), now: NOW },
    attachTo: document.body,
    global: { plugins: [router], stubs: { transition: false } },
  })
  await flushPromises()
  if (answerLoad) await answerLoadAt(0, items)
  return wrapper
}

async function answerLoadAt(index, items = ITEMS) {
  loads[index].resolve({ items })
  await flushPromises()
}

const apiError = (status = 500) => new ApiError({ code: 'X', message: '오류', status })
const created = (itemId, title) => ({ itemId, title, done: false, sortOrder: 9 })
const dialog = () => document.body.querySelector('[role="dialog"]')
const dialogText = () => (dialog()?.textContent ?? '').replace(/\s+/g, ' ').trim()
const input = () => dialog()?.querySelector('input[aria-label="직접 항목 추가"]') ?? null
const addButton = () =>
  [...(dialog()?.querySelectorAll('button') ?? [])].find((b) => b.textContent.trim() === '추가')
const deleteButton = (title) => dialog()?.querySelector(`button[aria-label="${title} 삭제"]`)
const listTitles = () =>
  [...(dialog()?.querySelectorAll('[data-testid="checklist-item"]') ?? [])].map((li) =>
    li.querySelector('label').textContent.trim(),
  )
const addMessage = () =>
  dialog().querySelector('[data-testid="checklist-add-message"]').textContent.trim()
const itemMessage = (title) =>
  [...dialog().querySelectorAll('[data-testid="checklist-item"]')]
    .find((li) => li.textContent.includes(title))
    .querySelector('[data-testid="checklist-message"]')
    .textContent.trim()
const click = async (element) => {
  element.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }))
  await flushPromises()
}
const type = async (text) => {
  const field = input()
  field.value = text
  field.dispatchEvent(new Event('input', { bubbles: true }))
  await flushPromises()
}
const pressEnter = async (init = {}) => {
  input().dispatchEvent(
    new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true, ...init }),
  )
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
  updates = []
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
  vi.mocked(addChecklistItem).mockReset()
  vi.mocked(addChecklistItem).mockImplementation((watchId, title) => {
    const pending = deferred()
    adds.push({ watchId, title, ...pending })
    return pending.promise
  })
  vi.mocked(deleteChecklistItem).mockReset()
  vi.mocked(deleteChecklistItem).mockImplementation((itemId) => {
    const pending = deferred()
    deletes.push({ itemId, ...pending })
    return pending.promise
  })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

describe('PlanCardDialog 입력 줄 (FR-PLAN-02.9)', () => {
  it('[1] 불러온 뒤 목록 아래에 입력창(placeholder·aria-label 「직접 항목 추가」)과 「추가」 버튼이 있다', async () => {
    await mountDialog()

    expect(input()).not.toBeNull()
    expect(input().getAttribute('placeholder')).toBe('직접 항목 추가')
    expect(addButton()).toBeTruthy()
    const list = dialog().querySelector('[data-testid="checklist"]')
    expect(list.compareDocumentPosition(input()) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
  })

  it('[1] 항목이 0개여도 「체크리스트 없음」과 함께 입력 줄이 보인다', async () => {
    await mountDialog({ items: [] })

    expect(dialogText()).toContain('체크리스트 없음')
    expect(input()).not.toBeNull()
    expect(addButton()).toBeTruthy()
  })

  it('[1] 불러오는 중에는 안 보인다', async () => {
    await mountDialog({ answerLoad: false })

    expect(input()).toBeNull()
    expect(addButton()).toBeUndefined()
  })

  it.each([
    [500, '체크리스트를 불러오지 못했습니다'],
    [404, '찾을 수 없는 카드입니다'],
  ])('[1] 불러오기가 실패(%s)하면 안 보인다', async (status, text) => {
    await mountDialog({ answerLoad: false })
    loads[0].reject(apiError(status))
    await flushPromises()

    expect(dialogText()).toContain(text)
    expect(input()).toBeNull()
    expect(addButton()).toBeUndefined()
  })
})

describe('PlanCardDialog 추가 (FR-PLAN-02.9)', () => {
  it('[2] 「추가」를 누르면 입력값 그대로 addChecklistItem(watchId, 값)을 부르고, 성공하면 맨 뒤에 붙고 입력창이 비워진다', async () => {
    await mountDialog()
    await type('  새 항목  ')

    await click(addButton())
    expect(addChecklistItem).toHaveBeenCalledTimes(1)
    expect(addChecklistItem).toHaveBeenCalledWith(7, '  새 항목  ')
    adds[0].resolve(created(21, '새 항목'))
    await flushPromises()

    expect(listTitles()).toEqual(['서류 확인', '제안서', '새 항목'])
    expect(input().value).toBe('')
  })

  it('[2] Enter로도 추가된다', async () => {
    await mountDialog()
    await type('투찰')

    await pressEnter()
    adds[0].resolve(created(21, '투찰'))
    await flushPromises()

    expect(addChecklistItem).toHaveBeenCalledWith(7, '투찰')
    expect(listTitles()).toEqual(['서류 확인', '제안서', '투찰'])
  })

  it('[2] 「체크리스트 없음」이던 상태에서 추가하면 목록으로 바뀐다', async () => {
    await mountDialog({ items: [] })
    await type('첫 항목')

    await click(addButton())
    adds[0].resolve(created(21, '첫 항목'))
    await flushPromises()

    expect(dialogText()).not.toContain('체크리스트 없음')
    expect(listTitles()).toEqual(['첫 항목'])
  })

  it('[3] 요청 중에는 「추가」가 비활성이고 입력창은 readonly(disabled 아님)이며, Enter·클릭을 여러 번 해도 요청은 1개다', async () => {
    await mountDialog()
    await type('새 항목')
    input().focus()

    await pressEnter()
    await pressEnter()
    await click(addButton())

    expect(addChecklistItem).toHaveBeenCalledTimes(1)
    expect(addButton().disabled).toBe(true)
    expect(input().readOnly).toBe(true)
    expect(input().disabled).toBe(false)
    expect(document.activeElement).toBe(input())

    adds[0].resolve(created(21, '새 항목'))
    await flushPromises()

    expect(addButton().disabled).toBe(false)
    expect(input().readOnly).toBe(false)
  })

  it.each([
    ['isComposing', { isComposing: true }],
    ['keyCode 229', { keyCode: 229 }],
  ])(
    '[4] 한글 조합 중 Enter(%s)는 무시하고, 조합이 끝난 Enter 한 번에만 추가한다',
    async (_name, init) => {
      await mountDialog()
      await type('가나')

      await pressEnter(init)
      expect(addChecklistItem).not.toHaveBeenCalled()

      await pressEnter()
      expect(addChecklistItem).toHaveBeenCalledTimes(1)
    },
  )

  it.each([
    ['빈 글', '', '항목 이름을 입력해 주십시오'],
    ['공백만', ' 　 ', '항목 이름을 입력해 주십시오'],
    ['101자', '가'.repeat(101), '100자까지 쓸 수 있습니다'],
    ['앞뒤 공백 빼고 101자', ` ${'가'.repeat(101)} `, '100자까지 쓸 수 있습니다'],
  ])('[5] %s이면 요청 없이 안내가 뜬다', async (_name, text, message) => {
    await mountDialog()
    await type(text)

    await click(addButton())

    expect(addChecklistItem).not.toHaveBeenCalled()
    expect(addMessage()).toBe(message)
    expect(listTitles()).toHaveLength(2)
  })

  it.each([
    ['100자', '가'.repeat(100)],
    ['이모지 섞인 100 코드포인트', '😀'.repeat(50) + '가'.repeat(50)],
    ['앞뒤 공백 포함 102자인데 뺀 뒤 100자', ` ${'가'.repeat(100)}　`],
  ])('[5] %s는 요청한다', async (_name, text) => {
    await mountDialog()
    await type(text)

    await click(addButton())

    expect(addChecklistItem).toHaveBeenCalledWith(7, text)
    expect(addMessage()).toBe('')
  })

  it('[5] 안내가 뜬 뒤 글자를 고치면 안내가 사라지고, 글자 수 카운터는 없다', async () => {
    await mountDialog()
    await type('가'.repeat(101))
    await click(addButton())
    expect(addMessage()).toBe('100자까지 쓸 수 있습니다')

    await type('가'.repeat(100))

    expect(addMessage()).toBe('')
    expect(dialogText()).not.toMatch(/\d+\s*\/\s*100/)
  })

  it('[5] 안내 자리는 aria-live="polite"이고 text-error다', async () => {
    await mountDialog()

    const message = dialog().querySelector('[data-testid="checklist-add-message"]')

    expect(message.getAttribute('aria-live')).toBe('polite')
    expect(message.classList.contains('text-error')).toBe(true)
  })

  it.each([
    [404, '찾을 수 없는 카드입니다'],
    [500, '항목을 추가하지 못했습니다'],
    [400, '항목을 추가하지 못했습니다'],
  ])('[6] 실패(%s)하면 입력은 그대로이고 입력창 아래에 문구가 뜬다', async (status, message) => {
    await mountDialog()
    await type('새 항목')
    await click(addButton())

    adds[0].reject(apiError(status))
    await flushPromises()

    expect(input().value).toBe('새 항목')
    expect(addMessage()).toBe(message)
    expect(listTitles()).toHaveLength(2)
    expect(addButton().disabled).toBe(false)
  })

  it('[6] 네트워크 오류도 일반 문구다', async () => {
    await mountDialog()
    await type('새 항목')
    await click(addButton())

    adds[0].reject(new Error('network'))
    await flushPromises()

    expect(addMessage()).toBe('항목을 추가하지 못했습니다')
  })

  it('[10] 같은 제목을 두 번 추가하면 두 항목이다', async () => {
    await mountDialog()

    await type('투찰')
    await click(addButton())
    adds[0].resolve(created(21, '투찰'))
    await flushPromises()
    await type('투찰')
    await click(addButton())
    adds[1].resolve(created(22, '투찰'))
    await flushPromises()

    expect(listTitles().filter((title) => title === '투찰')).toHaveLength(2)
  })

  it.each([
    ['버튼 클릭', async () => click(addButton())],
    ['Enter', async () => pressEnter()],
  ])('[11] 성공하면 비워진 입력창에 포커스가 간다 (%s)', async (_name, submit) => {
    await mountDialog()
    await type('새 항목')
    addButton().focus()

    await submit()
    adds[0].resolve(created(21, '새 항목'))
    await flushPromises()

    expect(input().value).toBe('')
    expect(document.activeElement).toBe(input())
  })

  it('[11] 실패하면 입력 그대로이고 포커스를 옮기지 않는다', async () => {
    await mountDialog()
    await type('새 항목')
    addButton().focus()
    await click(addButton())

    adds[0].reject(apiError(500))
    await flushPromises()

    expect(input().value).toBe('새 항목')
    expect(document.activeElement).not.toBe(input())
  })

  // #421 리뷰: Enter로 추가하고 바로 Esc로 닫으면 포커스가 보드 카드로 돌아간 뒤에 성공 응답이 올 수 있다.
  it('[11] 닫은 뒤에 끝난 추가 성공은 포커스를 옮기지 않는다', async () => {
    await mountDialog()
    await type('새 항목')
    const field = input()
    const focusSpy = vi.spyOn(field, 'focus')
    await pressEnter()

    await wrapper.setProps({ modelValue: false })
    adds[0].resolve(created(21, '새 항목'))
    await flushPromises()

    expect(focusSpy).not.toHaveBeenCalled()
  })
})

describe('PlanCardDialog 삭제 (FR-PLAN-02.9)', () => {
  it('[7] 항목마다 「<제목> 삭제」 휴지통 버튼이 있다', async () => {
    await mountDialog()

    const button = deleteButton('제안서')

    expect(button).toBeTruthy()
    expect(button.querySelector('.mdi-delete-outline')).not.toBeNull()
    expect(deleteButton('서류 확인')).toBeTruthy()
  })

  it('[7] 누르면 확인 없이 deleteChecklistItem(itemId)를 부르고, 성공하면 항목이 사라진다', async () => {
    await mountDialog()

    await click(deleteButton('제안서'))
    expect(deleteChecklistItem).toHaveBeenCalledWith(12)
    expect(listTitles()).toEqual(['서류 확인', '제안서'])
    deletes[0].resolve(null)
    await flushPromises()

    expect(listTitles()).toEqual(['서류 확인'])
  })

  it('[7] 마지막 항목을 지우면 「체크리스트 없음」이 보이고 입력 줄은 남는다', async () => {
    await mountDialog({ items: [ITEMS[0]] })

    await click(deleteButton('서류 확인'))
    deletes[0].resolve(null)
    await flushPromises()

    expect(dialogText()).toContain('체크리스트 없음')
    expect(input()).not.toBeNull()
    expect(addButton()).toBeTruthy()
  })

  it('[8] 같은 항목이 요청 중이면 삭제를 다시 눌러도, 체크해도 무시한다', async () => {
    await mountDialog()
    await click(deleteButton('제안서'))

    await click(deleteButton('제안서'))
    const check = [...dialog().querySelectorAll('input[type="checkbox"]')].find((box) =>
      box.closest('li').textContent.includes('제안서'),
    )
    await click(check)

    expect(deleteChecklistItem).toHaveBeenCalledTimes(1)
    expect(updateChecklistItem).not.toHaveBeenCalled()
  })

  it.each([
    [404, '찾을 수 없는 항목입니다'],
    [500, '삭제하지 못했습니다'],
  ])('[8] 실패(%s)하면 항목 그대로이고 그 항목 옆에 문구가 뜬다', async (status, message) => {
    await mountDialog()
    await click(deleteButton('제안서'))

    deletes[0].reject(apiError(status))
    await flushPromises()

    expect(listTitles()).toEqual(['서류 확인', '제안서'])
    expect(itemMessage('제안서')).toBe(message)
    expect(itemMessage('서류 확인')).toBe('')
  })

  it('[8] 실패 뒤 다시 누르면 문구를 지우고 다시 시도한다', async () => {
    await mountDialog()
    await click(deleteButton('제안서'))
    deletes[0].reject(apiError(500))
    await flushPromises()

    await click(deleteButton('제안서'))

    expect(itemMessage('제안서')).toBe('')
    expect(deleteChecklistItem).toHaveBeenCalledTimes(2)
  })
})

describe('PlanCardDialog 카드 n/m 알림 (FR-PLAN-02.9, 체크리스트 9번)', () => {
  const totalChanges = () => wrapper.emitted('total-change') ?? []

  it('[9] 추가 성공은 total-change(7, +1, 0)를 알리고, 실패는 알리지 않는다', async () => {
    await mountDialog()
    await type('실패할 것')
    await click(addButton())
    adds[0].reject(apiError(500))
    await flushPromises()
    expect(totalChanges()).toEqual([])

    await click(addButton())
    adds[1].resolve(created(21, '실패할 것'))
    await flushPromises()

    expect(totalChanges()).toEqual([[7, 1, 0]])
  })

  it('[9] 삭제 성공은 안 한 항목이면 (7, -1, 0), 완료 항목이면 (7, -1, -1)을 알린다', async () => {
    await mountDialog()

    await click(deleteButton('제안서'))
    deletes[0].resolve(null)
    await flushPromises()
    await click(deleteButton('서류 확인'))
    deletes[1].resolve(null)
    await flushPromises()

    expect(totalChanges()).toEqual([
      [7, -1, 0],
      [7, -1, -1],
    ])
  })

  it('[9] 삭제 실패는 알리지 않는다', async () => {
    await mountDialog()
    await click(deleteButton('서류 확인'))

    deletes[0].reject(apiError(500))
    await flushPromises()

    expect(totalChanges()).toEqual([])
  })
})
