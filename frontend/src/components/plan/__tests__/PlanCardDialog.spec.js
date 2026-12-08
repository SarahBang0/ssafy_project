// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getChecklist, updateChecklistItem } from '@/api/plans'
import PlanCardDialog from '@/components/plan/PlanCardDialog.vue'

// FR-PLAN-02.8 카드 대화상자 (체크리스트 2·3·5·6·7·8·9번). getChecklist·updateChecklistItem은 목이다.
// v-dialog는 body 쪽 오버레이로 옮겨 그려지므로 컴포넌트는 문서에 붙이고, 창 안은 document.body에서 찾는다 (ConfirmDialog.spec.js와 같다).
vi.mock('@/api/plans', () => ({ getChecklist: vi.fn(), updateChecklistItem: vi.fn() }))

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
  checklistDone: 2,
  checklistTotal: 4,
  ...overrides,
})

const ITEMS = [
  { itemId: 11, title: '서류 확인', done: true, sortOrder: 0 },
  { itemId: 12, title: '제안서', done: true, sortOrder: 1 },
  { itemId: 13, title: '가격 결정', done: false, sortOrder: 2 },
  { itemId: 14, title: '투찰', done: false, sortOrder: 3 },
]

let wrapper
let loads // getChecklist 호출마다 하나씩 쌓이는 deferred
let updates // updateChecklistItem 호출마다 { itemId, patch, ...deferred }

async function mountDialog({ card = bidCard(), modelValue = true, answerLoad = true } = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/bids/:bidNo', component: { render: () => null } }],
  })
  await router.push('/bids/x')
  await router.isReady()
  wrapper = mount(PlanCardDialog, {
    props: { modelValue, card, now: NOW },
    attachTo: document.body,
    global: { plugins: [router], stubs: { transition: false } },
  })
  await flushPromises()
  if (answerLoad && modelValue) await answerLoadAt(0)
  return wrapper
}

async function answerLoadAt(index, items = ITEMS) {
  loads[index].resolve({ items })
  await flushPromises()
}

const apiError = (status = 500) => new ApiError({ code: 'X', message: '오류', status })
const dialog = () => document.body.querySelector('[role="dialog"]')
const dialogText = () => (dialog()?.textContent ?? '').replace(/\s+/g, ' ').trim()
const checkboxes = () => [...(dialog()?.querySelectorAll('input[type="checkbox"]') ?? [])]
const checkbox = (title) =>
  checkboxes().find((input) => input.closest('li')?.textContent.includes(title))
const messageOf = (title) =>
  checkbox(title).closest('li').querySelector('[data-testid="checklist-message"]')
const button = (text) =>
  [...(dialog()?.querySelectorAll('button') ?? [])].find((b) => b.textContent.trim() === text)
const isOpen = () => Boolean(dialog()?.classList.contains('v-overlay--active'))
const click = async (element) => {
  element.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }))
  await flushPromises()
}

beforeEach(() => {
  // jsdom에는 visualViewport가 없다. v-dialog가 열릴 때 위치를 계산하며 쓰므로 빈 구현으로 채운다.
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
  vi.mocked(getChecklist).mockReset()
  vi.mocked(getChecklist).mockImplementation(() => {
    const pending = deferred()
    loads.push(pending)
    return pending.promise
  })
  vi.mocked(updateChecklistItem).mockReset()
  vi.mocked(updateChecklistItem).mockImplementation((itemId, patch) => {
    const pending = deferred()
    updates.push({ itemId, patch, ...pending })
    return pending.promise
  })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

describe('PlanCardDialog 머리 (FR-PLAN-02.8)', () => {
  it('[2] 제목·D-day 칩·「준비 단계 · 마감 … · 진행률 2/4」를 카드 데이터로 바로 그린다 (불러오기 전에도)', async () => {
    await mountDialog({ answerLoad: false })

    expect(dialog().querySelector('[data-testid="dialog-title"]').textContent.trim()).toBe(
      '2026년 스마트 민원 안내 시스템 구축 용역',
    )
    expect(dialog().querySelector('[data-testid="dday-chip"]').textContent.trim()).toBe('D-1')
    expect(dialog().querySelector('[data-testid="dialog-meta"]').textContent.trim()).toBe(
      '준비 단계 · 마감 12/03 (목) 17:00 · 진행률 2/4',
    )
    expect(dialog().querySelector('[data-testid="dialog-chip"]')).toBeNull()
  })

  it('[2] 사전규격 카드는 「사전규격 단계 · 의견 마감 …」과 「의견 D-1」 칩이고, 항목이 0개면 「진행률 없음」이다', async () => {
    await mountDialog({
      card: bidCard({
        stage: 'PRE_SPEC',
        targetType: 'PRE_SPEC',
        bidNoticeNo: null,
        preSpecNo: 'R26BD00000002',
        checklistDone: 0,
        checklistTotal: 0,
      }),
      answerLoad: false,
    })

    expect(dialog().querySelector('[data-testid="dday-chip"]').textContent.trim()).toBe('의견 D-1')
    expect(dialog().querySelector('[data-testid="dialog-meta"]').textContent.trim()).toBe(
      '사전규격 단계 · 의견 마감 12/03 (목) · 진행률 없음',
    )
  })

  it('[2][1] 취소된 카드는 「취소됨」 칩만 있고 D-day 칩이 없다 (열린다)', async () => {
    await mountDialog({ card: bidCard({ canceled: true }), answerLoad: false })

    expect(isOpen()).toBe(true)
    const chips = [...dialog().querySelectorAll('[data-testid="dialog-chip"]')]
    expect(chips.map((chip) => chip.textContent.trim())).toEqual(['취소됨'])
    expect(dialog().querySelector('[data-testid="dday-chip"]')).toBeNull()
  })

  it('[2][1] 마감 지난 카드는 「마감 지남」 칩과 회색 「마감」 칩이 있다 (열린다)', async () => {
    await mountDialog({
      card: bidCard({ closed: true, closeAt: '2026-12-01T17:00:00+09:00' }),
      answerLoad: false,
    })

    expect(isOpen()).toBe(true)
    const chips = [...dialog().querySelectorAll('[data-testid="dialog-chip"]')]
    expect(chips.map((chip) => chip.textContent.trim())).toEqual(['마감 지남'])
    expect(dialog().querySelector('[data-testid="dday-chip"]').textContent.trim()).toBe('마감')
  })

  it('[9] 대화상자 이름은 제목이다 (aria-labelledby)', async () => {
    await mountDialog({ answerLoad: false })

    const labelledBy = dialog().getAttribute('aria-labelledby')
    expect(labelledBy).toBeTruthy()
    expect(document.getElementById(labelledBy).textContent.trim()).toBe(
      '2026년 스마트 민원 안내 시스템 구축 용역',
    )
  })
})

describe('PlanCardDialog 불러오기 (FR-PLAN-02.8)', () => {
  it('[3] 열면 getChecklist(watchId)를 한 번 부르고, 기다리는 동안 스켈레톤이 보인다', async () => {
    await mountDialog({ answerLoad: false })

    expect(getChecklist).toHaveBeenCalledTimes(1)
    expect(getChecklist).toHaveBeenCalledWith(7)
    expect(dialog().querySelector('[data-testid="checklist-skeleton"]')).not.toBeNull()
    expect(checkboxes()).toHaveLength(0)
  })

  it('[3] 불러오면 항목이 서버 순서대로 체크 상태와 함께 보인다', async () => {
    await mountDialog()

    expect(dialog().querySelector('[data-testid="checklist-skeleton"]')).toBeNull()
    expect(checkboxes().map((input) => input.closest('li').textContent.trim())).toEqual([
      '서류 확인',
      '제안서',
      '가격 결정',
      '투찰',
    ])
    expect(checkboxes().map((input) => input.checked)).toEqual([true, true, false, false])
  })

  it('[3] 닫았다 다시 열면 getChecklist를 또 부른다', async () => {
    await mountDialog()

    await wrapper.setProps({ modelValue: false })
    await flushPromises()
    await wrapper.setProps({ modelValue: true })
    await flushPromises()

    expect(getChecklist).toHaveBeenCalledTimes(2)
  })

  it('[3] 항목이 0개면 「체크리스트 없음」이 보인다', async () => {
    await mountDialog({ answerLoad: false })
    await answerLoadAt(0, [])

    expect(dialogText()).toContain('체크리스트 없음')
    expect(checkboxes()).toHaveLength(0)
  })

  it('[3] 실패하면 다시 시도 안내가 보이고, 누르면 다시 부른다', async () => {
    await mountDialog({ answerLoad: false })
    loads[0].reject(apiError(500))
    await flushPromises()

    expect(dialogText()).toContain('체크리스트를 불러오지 못했습니다')
    await click(button('다시 시도'))

    expect(getChecklist).toHaveBeenCalledTimes(2)
    await answerLoadAt(1)
    expect(checkboxes()).toHaveLength(4)
  })

  it('[3] 404면 다시 시도 없이 「찾을 수 없는 카드입니다」만 보인다', async () => {
    await mountDialog({ answerLoad: false })
    loads[0].reject(apiError(404))
    await flushPromises()

    expect(dialogText()).toContain('찾을 수 없는 카드입니다')
    expect(button('다시 시도')).toBeUndefined()
    expect(dialogText()).not.toContain('불러오지 못했어요')
  })

  it('[4] 불러오면 완료 수·전체 수를 counts 이벤트로 알린다', async () => {
    await mountDialog()

    expect(wrapper.emitted('counts')).toEqual([[7, 2, 4]])
  })
})

describe('PlanCardDialog 체크 (FR-PLAN-02.8)', () => {
  it('[5] 체크하면 바로 바뀌고 updateChecklistItem(itemId, { done })을 보내며 done-change(+1)를 알린다', async () => {
    await mountDialog()

    await click(checkbox('가격 결정'))

    expect(checkbox('가격 결정').checked).toBe(true)
    expect(updateChecklistItem).toHaveBeenCalledTimes(1)
    expect(updateChecklistItem).toHaveBeenCalledWith(13, { done: true })
    expect(wrapper.emitted('done-change')).toEqual([[7, 1]])
  })

  it('[5] 체크를 풀면 done: false를 보내고 done-change(-1)를 알린다', async () => {
    await mountDialog()

    await click(checkbox('서류 확인'))

    expect(checkbox('서류 확인').checked).toBe(false)
    expect(updateChecklistItem).toHaveBeenCalledWith(11, { done: false })
    expect(wrapper.emitted('done-change')).toEqual([[7, -1]])
  })

  it('[5] 성공해도 다시 불러오지 않고 체크가 그대로다', async () => {
    await mountDialog()
    await click(checkbox('가격 결정'))

    updates[0].resolve({ itemId: 13, title: '가격 결정', done: true, sortOrder: 2 })
    await flushPromises()

    expect(getChecklist).toHaveBeenCalledTimes(1)
    expect(checkbox('가격 결정').checked).toBe(true)
    expect(messageOf('가격 결정').textContent.trim()).toBe('')
  })

  it('[6] 실패하면 체크와 카드 값을 되돌리고 그 항목 옆에 「저장하지 못했습니다」가 뜬다', async () => {
    await mountDialog()
    await click(checkbox('가격 결정'))

    updates[0].reject(apiError(500))
    await flushPromises()

    expect(checkbox('가격 결정').checked).toBe(false)
    expect(wrapper.emitted('done-change')).toEqual([
      [7, 1],
      [7, -1],
    ])
    expect(messageOf('가격 결정').textContent.trim()).toBe('저장하지 못했습니다')
    expect(messageOf('가격 결정').getAttribute('aria-live')).toBe('polite')
    expect(messageOf('투찰').textContent.trim()).toBe('')
  })

  it('[6] 404면 「찾을 수 없는 항목입니다」, 네트워크 오류 같은 기타는 「저장하지 못했습니다」다', async () => {
    await mountDialog()
    await click(checkbox('가격 결정'))
    await click(checkbox('투찰'))

    updates[0].reject(apiError(404))
    updates[1].reject(new Error('network'))
    await flushPromises()

    expect(messageOf('가격 결정').textContent.trim()).toBe('찾을 수 없는 항목입니다')
    expect(messageOf('투찰').textContent.trim()).toBe('저장하지 못했습니다')
  })

  it('[6] 그 항목을 다시 누르면 그 항목 문구만 사라지고 다른 항목 문구는 남는다', async () => {
    await mountDialog()
    await click(checkbox('가격 결정'))
    await click(checkbox('투찰'))
    updates[0].reject(apiError(500))
    updates[1].reject(apiError(404))
    await flushPromises()

    await click(checkbox('가격 결정'))

    expect(messageOf('가격 결정').textContent.trim()).toBe('')
    expect(messageOf('투찰').textContent.trim()).toBe('찾을 수 없는 항목입니다')
  })

  it('[7] 같은 항목이 요청 중이면 다시 눌러도 요청도 상태 변화도 없다', async () => {
    await mountDialog()
    await click(checkbox('가격 결정'))

    // 한 번만 더 누른다: 막지 않으면 브라우저가 체크 모양만 풀어 버린다
    await click(checkbox('가격 결정'))

    expect(updateChecklistItem).toHaveBeenCalledTimes(1)
    expect(checkbox('가격 결정').checked).toBe(true)
    expect(wrapper.emitted('done-change')).toEqual([[7, 1]])
  })

  it('[7] 다른 항목은 동시에 누를 수 있다', async () => {
    await mountDialog()

    await click(checkbox('가격 결정'))
    await click(checkbox('투찰'))

    expect(updateChecklistItem).toHaveBeenCalledTimes(2)
    expect(updateChecklistItem).toHaveBeenNthCalledWith(1, 13, { done: true })
    expect(updateChecklistItem).toHaveBeenNthCalledWith(2, 14, { done: true })
  })

  it('[7] 요청이 끝나면(성공·실패) 다시 누를 수 있다', async () => {
    await mountDialog()
    await click(checkbox('가격 결정'))
    await click(checkbox('투찰'))
    updates[0].resolve({})
    updates[1].reject(apiError(500))
    await flushPromises()

    await click(checkbox('가격 결정'))
    await click(checkbox('투찰'))

    expect(updateChecklistItem).toHaveBeenCalledTimes(4)
    expect(updateChecklistItem).toHaveBeenNthCalledWith(3, 13, { done: false })
    expect(updateChecklistItem).toHaveBeenNthCalledWith(4, 14, { done: true })
  })
})

describe('PlanCardDialog 공고 상세·닫기 (FR-PLAN-02.8)', () => {
  it('[8] 공고 찜이면 「공고 상세 보기 →」가 /bids/{bidNoticeNo} 링크다', async () => {
    await mountDialog()

    const link = [...dialog().querySelectorAll('a')].find((a) =>
      a.textContent.includes('공고 상세 보기'),
    )
    expect(link.textContent.trim()).toBe('공고 상세 보기 →')
    expect(link.getAttribute('href')).toBe('/bids/R26BK00000007')
  })

  it('[8] 사전규격 찜은 「공고 상세 보기」 링크가 없다', async () => {
    await mountDialog({
      card: bidCard({ targetType: 'PRE_SPEC', bidNoticeNo: null, preSpecNo: 'R26BD00000002' }),
    })

    expect(dialogText()).not.toContain('공고 상세 보기')
    expect(dialog().querySelector('a')).toBeNull()
  })

  it('[9] × 버튼(「닫기」)을 누르면 update:modelValue(false)를 보낸다', async () => {
    await mountDialog()

    await click(dialog().querySelector('button[aria-label="닫기"]'))

    expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([false])
  })

  it('[9] Esc를 누르면 update:modelValue(false)를 보낸다', async () => {
    await mountDialog()

    dialog()
      .querySelector('.v-overlay__content')
      .dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
    await flushPromises()

    expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([false])
  })

  it('[9] 열리면 포커스가 대화상자 안으로 들어가고, 닫히면 연 요소로 돌아간다', async () => {
    const opener = document.createElement('button')
    opener.textContent = '카드 본체'
    document.body.append(opener)
    opener.focus()
    await mountDialog({ modelValue: false })

    await wrapper.setProps({ modelValue: true })
    await vi.waitFor(() => expect(dialog()?.contains(document.activeElement)).toBe(true))
    await wrapper.setProps({ modelValue: false })
    await vi.waitFor(() => expect(document.activeElement).toBe(opener))

    opener.remove()
  })
})
