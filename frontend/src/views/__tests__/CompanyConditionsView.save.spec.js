// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-USER-03.15(12/08): 맞춤 조건이 먼저 보기 화면이 되어, 입력 칸을 보는 테스트는 대표로 로그인해(빈 조건이면 바로 입력) 「맞춤 조건 수정하기」를 누른 뒤 확인한다 (openConditionsEditor). 보기 화면의 맞춤 공고 건수 API는 가짜로 둔다. 기대값과 문구(「~어요」→하십시오체)만 맞췄다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getCategories } from '@/api/categories'
import { getConditions, saveConditions } from '@/api/companies'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import CompanyConditionsView from '@/views/CompanyConditionsView.vue'
import { openConditionsEditor } from './companyTestHelpers'

vi.mock('@/api/companies')
vi.mock('@/api/recommended')
vi.mock('@/api/categories')

// 03.15: 입력 화면은 대표만 연다 (테스트마다 로그인을 바꾸면 그 값이 이긴다)
beforeEach(() => {
  useAuthStore().setLogin({ accessToken: 'owner', member: { name: '대표', role: 'OWNER' } })
})

// 저장하고 맞춤 목록 보기 (FR-USER-04.11 1~11). 칸은 id·접근 이름으로 찾고, 라우터는 push만 감시한다
// (/recommended 라우트는 MATCH-01에서 생긴다).
const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}

const LEFTOVER = 'Enter를 눌러 키워드를 추가해 주십시오'
const FORMAT_ERROR = '숫자만 입력해 주십시오'
const RANGE_ERROR = '최소 금액이 최대 금액보다 큽니다'
const OVERLAP = '같은 키워드를 관심과 제외에 둘 다 넣을 수 없습니다'
const DUPLICATE = '이미 넣은 키워드입니다'
const FORBIDDEN = '대표만 수정할 수 있습니다'
const INVALID = '입력한 내용을 다시 확인해 주십시오'
const TRY_LATER = '잠시 후 다시 시도해 주십시오'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

let router
let push

async function mountWith(conditions = {}) {
  vi.mocked(getConditions).mockResolvedValue({ ...EMPTY, ...conditions })
  const w = mount(CompanyConditionsView, {
    attachTo: document.body,
    global: { plugins: [router] },
  })
  await flushPromises()
  await openConditionsEditor(w)
  return w
}

const includeInput = (w) => w.find('#conditions-include-keyword')
const excludeInput = (w) => w.find('#conditions-exclude-keyword')
const minInput = (w) => w.find('input[aria-label="예산 최소"]')
const maxInput = (w) => w.find('input[aria-label="예산 최대"]')
const saveButton = (w) => w.findAll('button').find((b) => b.text() === '저장하고 맞춤 공고 보기')
const formAlert = (w) => w.find('form [role="alert"]')
const select = (w) => w.findComponent({ name: 'VSelect' })
const checkbox = (w) => w.find('input[type="checkbox"]')
const closeButton = (w, name) => w.find(`button[aria-label="${name} 삭제"]`)
const isFocused = (input) => document.activeElement === input.element

async function clickSave(w) {
  await saveButton(w).trigger('click')
  await flushPromises()
}

// 칸에 글자를 넣고 Enter (키워드 칸 칩 더하기)
async function press(input, value) {
  await input.setValue(value)
  const event = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true })
  input.element.dispatchEvent(event)
  await flushPromises()
  return event
}

// 글자만 넣는다 (Enter 없이 남긴 글자)
async function type(input, value) {
  await input.setValue(value)
  await flushPromises()
}

// 칸에 Enter keydown만 보낸다 (init으로 isComposing 등)
function enter(input, init = {}) {
  const event = new KeyboardEvent('keydown', {
    key: 'Enter',
    bubbles: true,
    cancelable: true,
    ...init,
  })
  input.element.dispatchEvent(event)
  return event
}

// 선택 칸에서 항목을 고른 것과 같다
async function pick(w, name) {
  select(w).vm.$emit('update:modelValue', name)
  await flushPromises()
}

// 칸 아래 문구 (키워드 칸 id 바탕 + -error)
const keywordError = (w, kind) => w.find(`#conditions-${kind}-keyword-error`)

// 저장을 한 번 실패시켜 폼 오류를 띄운다
async function showFormError(w) {
  vi.mocked(saveConditions).mockRejectedValueOnce(
    new ApiError({ code: 'INTERNAL_ERROR', status: 500 }),
  )
  await clickSave(w)
  expect(formAlert(w).text()).toBe(TRY_LATER)
}

describe('CompanyConditionsView 저장하고 맞춤 공고 보기 (FR-USER-04.11)', () => {
  beforeEach(() => {
    vi.mocked(getConditions).mockReset()
    vi.mocked(saveConditions).mockReset()
    vi.mocked(getCategories).mockReset()
    vi.mocked(getCategories).mockResolvedValue({ groups: [], collectedAt: null })
    vi.mocked(saveConditions).mockResolvedValue(EMPTY)
    router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: { render: () => null } }],
    })
    push = vi.spyOn(router, 'push').mockResolvedValue(undefined)
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('[1] 폼 맨 아래에 「저장하고 맞춤 공고 보기」 버튼이 있고 어두운 회색, 오른쪽 정렬이다', async () => {
    const w = await mountWith()

    const button = saveButton(w)
    expect(button.exists()).toBe(true)
    // 브라우저 폼 제출을 쓰지 않는다 ([10] 폼 제출 테스트)
    expect(button.attributes('type')).toBe('button')
    expect(button.classes()).toContain('bg-grey-darken-4')
    expect(button.element.closest('form')).toBe(w.find('form').element)
    // 협상 체크박스 다음, 폼 맨 끝에 온다
    expect(
      checkbox(w).element.compareDocumentPosition(button.element) &
        Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
    expect(button.element.closest('div.justify-end')).not.toBeNull()
    expect(button.classes()).not.toContain('v-btn--block')
    w.unmount()
  })

  it('[1] 360px(sm 미만)에서는 가로 꽉 찬 버튼이다', async () => {
    const original = window.innerWidth
    window.innerWidth = 360
    window.dispatchEvent(new Event('resize'))
    await flushPromises()
    const w = await mountWith()

    expect(saveButton(w).classes()).toContain('v-btn--block')

    w.unmount()
    window.innerWidth = original
    window.dispatchEvent(new Event('resize'))
    await flushPromises()
  })

  // #471 리뷰: 예산 칸에 쓴 채 바로 버튼을 누르면 칸 blur로 오류 줄이 생겨 버튼이 밀리고 첫 누름이 사라졌다.
  // jsdom은 버튼이 밀리는 것을 재현하지 못해, 누를 때 포커스가 옮겨 가지 않는지(기본 동작 막힘)만 본다.
  it('[2] 저장 버튼을 마우스로 누를 때 기본 동작을 막아 입력 칸 포커스가 그대로다', async () => {
    const w = await mountWith()

    const event = new MouseEvent('mousedown', { bubbles: true, cancelable: true })
    saveButton(w).element.dispatchEvent(event)

    expect(event.defaultPrevented).toBe(true)
    w.unmount()
  })

  it('[2] 관심 칸에 남은 글자가 있으면 요청 없이 그 칸 아래 문구와 aria 연결, 포커스가 보인다', async () => {
    const w = await mountWith()
    await type(includeInput(w), '클라우드')

    await clickSave(w)

    expect(saveConditions).not.toHaveBeenCalled()
    expect(keywordError(w, 'include').text()).toBe(LEFTOVER)
    expect(keywordError(w, 'include').classes()).toContain('text-error')
    expect(includeInput(w).attributes('aria-invalid')).toBe('true')
    expect(includeInput(w).attributes('aria-describedby')).toBe('conditions-include-keyword-error')
    expect(keywordError(w, 'exclude').exists()).toBe(false)
    expect(isFocused(includeInput(w))).toBe(true)
    w.unmount()
  })

  it('[2] 제외 칸만 남은 글자가 있으면 제외 칸에 문구와 포커스가 간다', async () => {
    const w = await mountWith()
    await type(excludeInput(w), '해킹')

    await clickSave(w)

    expect(saveConditions).not.toHaveBeenCalled()
    expect(keywordError(w, 'exclude').text()).toBe(LEFTOVER)
    expect(keywordError(w, 'include').exists()).toBe(false)
    expect(isFocused(excludeInput(w))).toBe(true)
    w.unmount()
  })

  it('[2] 정리하면 비는 글자(공백만)는 남은 글자가 아니라 통과한다', async () => {
    const w = await mountWith()
    await type(includeInput(w), ' 　\t ')
    await type(excludeInput(w), '   ')

    await clickSave(w)

    expect(keywordError(w, 'include').exists()).toBe(false)
    expect(keywordError(w, 'exclude').exists()).toBe(false)
    expect(saveConditions).toHaveBeenCalledTimes(1)
    w.unmount()
  })

  it('[2] 남은 글자 문구는 그 칸 입력을 고치면 지워지고 다른 칸 문구는 그대로다', async () => {
    const w = await mountWith()
    await type(includeInput(w), '클라우드')
    await type(excludeInput(w), '해킹')
    await clickSave(w)
    expect(keywordError(w, 'include').exists()).toBe(true)
    expect(keywordError(w, 'exclude').exists()).toBe(true)

    await type(includeInput(w), '클라우드x')

    expect(keywordError(w, 'include').exists()).toBe(false)
    expect(includeInput(w).attributes('aria-invalid')).not.toBe('true')
    expect(includeInput(w).attributes('aria-describedby')).toBeUndefined()
    expect(keywordError(w, 'exclude').text()).toBe(LEFTOVER)
    w.unmount()
  })

  it('[2] Enter로 칩을 만들면 남은 글자 문구가 지워지고 요청이 간다', async () => {
    const w = await mountWith()
    await type(includeInput(w), '클라우드')
    await clickSave(w)
    expect(keywordError(w, 'include').exists()).toBe(true)

    await press(includeInput(w), '클라우드')
    expect(keywordError(w, 'include').exists()).toBe(false)
    await clickSave(w)

    expect(saveConditions).toHaveBeenCalledWith(
      expect.objectContaining({ includeKeywords: ['클라우드'] }),
    )
    w.unmount()
  })

  it('[2] 04.9 거절 문구도 같은 자리를 쓰고 그대로 동작한다 (중복)', async () => {
    const w = await mountWith({ includeKeywords: ['보안'] })

    await press(includeInput(w), '보안')

    expect(keywordError(w, 'include').text()).toBe(DUPLICATE)
    expect(includeInput(w).attributes('aria-describedby')).toBe('conditions-include-keyword-error')
    w.unmount()
  })

  it('[3] blur 없이 예산 최소에 abc를 쓰고 저장하면 요청 없이 그 칸 오류와 포커스가 보인다', async () => {
    const w = await mountWith()
    await type(minInput(w), 'abc')

    await clickSave(w)

    expect(saveConditions).not.toHaveBeenCalled()
    expect(w.find('#conditions-budget-min-note').text()).toBe(FORMAT_ERROR)
    expect(minInput(w).attributes('aria-invalid')).toBe('true')
    expect(isFocused(minInput(w))).toBe(true)
    w.unmount()
  })

  it('[3] blur 오류를 고쳐 지운 뒤 다시 틀리게 써도 저장 때 새로 읽어 오류를 보인다', async () => {
    const w = await mountWith()
    await type(minInput(w), 'abc')
    await minInput(w).trigger('blur')
    await type(minInput(w), '12')
    expect(w.find('#conditions-budget-min-note').text()).toBe('12원')
    await type(maxInput(w), '-5')

    await clickSave(w)

    expect(saveConditions).not.toHaveBeenCalled()
    expect(w.find('#conditions-budget-max-note').text()).toBe(FORMAT_ERROR)
    expect(isFocused(maxInput(w))).toBe(true)
    w.unmount()
  })

  it('[4] 최소 > 최대이면 묶음 아래 오류가 보이고 포커스는 최소 칸이다', async () => {
    const w = await mountWith()
    await type(minInput(w), '200')
    await type(maxInput(w), '100')

    await clickSave(w)

    expect(saveConditions).not.toHaveBeenCalled()
    expect(w.find('#conditions-budget-range').text()).toBe(RANGE_ERROR)
    expect(isFocused(minInput(w))).toBe(true)
    w.unmount()
  })

  it('[4] 최대 칸만 형식 오류이면 포커스는 최대 칸이다', async () => {
    const w = await mountWith()
    await type(minInput(w), '100')
    await type(maxInput(w), '1.5')

    await clickSave(w)

    expect(w.find('#conditions-budget-max-note').text()).toBe(FORMAT_ERROR)
    expect(isFocused(maxInput(w))).toBe(true)
    w.unmount()
  })

  it('[4] 오류가 여러 곳이면 모두 동시에 보이고 포커스는 화면 순서의 첫 오류 칸(관심)이다', async () => {
    const w = await mountWith()
    await type(includeInput(w), '클라우드')
    await type(excludeInput(w), '해킹')
    await type(minInput(w), 'abc')
    await type(maxInput(w), 'xyz')

    await clickSave(w)

    expect(saveConditions).not.toHaveBeenCalled()
    expect(keywordError(w, 'include').text()).toBe(LEFTOVER)
    expect(keywordError(w, 'exclude').text()).toBe(LEFTOVER)
    expect(w.find('#conditions-budget-min-note').text()).toBe(FORMAT_ERROR)
    expect(w.find('#conditions-budget-max-note').text()).toBe(FORMAT_ERROR)
    expect(isFocused(includeInput(w))).toBe(true)
    w.unmount()
  })

  it('[4] 제외 칸과 예산 오류가 함께 있으면 포커스는 제외 칸이고 예산 오류도 보인다', async () => {
    const w = await mountWith()
    await type(excludeInput(w), '해킹')
    await type(minInput(w), '200')
    await type(maxInput(w), '100')

    await clickSave(w)

    expect(keywordError(w, 'exclude').text()).toBe(LEFTOVER)
    expect(w.find('#conditions-budget-range').text()).toBe(RANGE_ERROR)
    expect(isFocused(excludeInput(w))).toBe(true)
    w.unmount()
  })

  it('[4] 예산 오류가 둘 다 형식이면 포커스는 최소 칸이다', async () => {
    const w = await mountWith()
    await type(minInput(w), 'a')
    await type(maxInput(w), 'b')

    await clickSave(w)

    expect(isFocused(minInput(w))).toBe(true)
    w.unmount()
  })

  it('[5] 6키만 한 번 보낸다: 칩은 순서 그대로, 예산은 숫자, 분류 이름, 체크 값', async () => {
    const w = await mountWith({
      includeKeywords: ['클라우드', 'AI 보안'],
      excludeKeywords: ['해킹'],
      budgetMin: 50000000,
      budgetMax: 120000000,
      categories: ['응용소프트웨어', '네트워크장비'],
      negotiationOnly: true,
    })
    await press(includeInput(w), '  데이터   분석 ')

    await clickSave(w)

    expect(saveConditions).toHaveBeenCalledTimes(1)
    const body = vi.mocked(saveConditions).mock.calls[0][0]
    expect(Object.keys(body).sort()).toEqual([
      'budgetMax',
      'budgetMin',
      'categories',
      'excludeKeywords',
      'includeKeywords',
      'negotiationOnly',
    ])
    expect(body).toEqual({
      includeKeywords: ['클라우드', 'AI 보안', '데이터 분석'],
      excludeKeywords: ['해킹'],
      budgetMin: 50000000,
      budgetMax: 120000000,
      categories: ['응용소프트웨어', '네트워크장비'],
      negotiationOnly: true,
    })
    w.unmount()
  })

  it('[5] 예산 0은 0으로, 빈 칸은 null로 보낸다 (쉼표·공백 글자는 읽은 숫자로)', async () => {
    const w = await mountWith()
    await type(minInput(w), '0')
    await type(maxInput(w), '')

    await clickSave(w)

    expect(saveConditions).toHaveBeenLastCalledWith(
      expect.objectContaining({ budgetMin: 0, budgetMax: null }),
    )

    await type(minInput(w), '')
    await type(maxInput(w), '0')
    await clickSave(w)

    expect(saveConditions).toHaveBeenLastCalledWith(
      expect.objectContaining({ budgetMin: null, budgetMax: 0 }),
    )

    await type(minInput(w), ' 1,000 ')
    await type(maxInput(w), '2 000')
    await clickSave(w)

    expect(saveConditions).toHaveBeenLastCalledWith(
      expect.objectContaining({ budgetMin: 1000, budgetMax: 2000 }),
    )
    w.unmount()
  })

  it('[5] 바뀐 것이 없어도 보낸다', async () => {
    const saved = {
      ...EMPTY,
      includeKeywords: ['클라우드'],
      budgetMin: 100,
      categories: ['네트워크장비'],
    }
    const w = await mountWith(saved)

    await clickSave(w)

    expect(saveConditions).toHaveBeenCalledTimes(1)
    expect(saveConditions).toHaveBeenCalledWith(saved)
    w.unmount()
  })

  it('[5] 모두 비워도 6키 빈 값으로 보낸다', async () => {
    const w = await mountWith()

    await clickSave(w)

    expect(saveConditions).toHaveBeenCalledTimes(1)
    expect(saveConditions).toHaveBeenCalledWith(EMPTY)
    w.unmount()
  })

  it('[6] 요청 중에는 버튼 로딩, 칸 읽기 전용, 칩 ×·분류 선택·체크가 막히고 연타해도 요청은 한 번이다', async () => {
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    const w = await mountWith({
      includeKeywords: ['클라우드'],
      excludeKeywords: ['해킹'],
      categories: ['네트워크장비'],
    })

    await clickSave(w)

    expect(saveButton(w).classes()).toContain('v-btn--loading')
    expect(includeInput(w).attributes('readonly')).toBeDefined()
    expect(excludeInput(w).attributes('readonly')).toBeDefined()
    expect(minInput(w).attributes('readonly')).toBeDefined()
    expect(maxInput(w).attributes('readonly')).toBeDefined()
    expect(closeButton(w, '클라우드').attributes('disabled')).toBeDefined()
    expect(closeButton(w, '해킹').attributes('disabled')).toBeDefined()
    expect(closeButton(w, '네트워크장비').attributes('disabled')).toBeDefined()
    expect(select(w).props('disabled')).toBe(true)
    expect(checkbox(w).attributes('disabled')).toBeDefined()

    await clickSave(w)
    enter(minInput(w))
    enter(maxInput(w))
    await flushPromises()
    expect(saveConditions).toHaveBeenCalledTimes(1)

    pending.resolve(EMPTY)
    await flushPromises()
    w.unmount()
  })

  it('[6] 요청 중 키워드 칸 Enter는 칩을 더하지 않는다', async () => {
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    const w = await mountWith({ includeKeywords: ['클라우드'] })
    await clickSave(w)

    const event = await press(includeInput(w), '새키워드')

    expect(event.defaultPrevented).toBe(true)
    expect(closeButton(w, '새키워드').exists()).toBe(false)
    expect(keywordError(w, 'include').exists()).toBe(false)

    pending.resolve(EMPTY)
    await flushPromises()
    w.unmount()
  })

  it('[6] 요청 중 칩 ×·분류 선택이 들어와도 값은 그대로다', async () => {
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    const w = await mountWith({ includeKeywords: ['클라우드'], categories: ['네트워크장비'] })
    await clickSave(w)

    await closeButton(w, '클라우드').trigger('click')
    await closeButton(w, '네트워크장비').trigger('click')
    await pick(w, '응용소프트웨어')

    expect(closeButton(w, '클라우드').exists()).toBe(true)
    expect(closeButton(w, '네트워크장비').exists()).toBe(true)
    expect(closeButton(w, '응용소프트웨어').exists()).toBe(false)

    pending.resolve(EMPTY)
    await flushPromises()
    w.unmount()
  })

  it('[7] 성공하면 /recommended로 이동하고 푼다', async () => {
    const w = await mountWith({ includeKeywords: ['클라우드'] })

    await clickSave(w)

    expect(push).toHaveBeenCalledTimes(1)
    expect(push).toHaveBeenCalledWith('/recommended')
    expect(formAlert(w).exists()).toBe(false)
    w.unmount()
  })

  it('[FR-BID-01.64 4-1] 저장에 성공하면 토스트 「맞춤 조건이 저장되었습니다」가 뜨고 /recommended로 이동한다 (실패하면 안 뜬다)', async () => {
    const w = await mountWith({ includeKeywords: ['클라우드'] })
    await showFormError(w)
    expect(useToastStore().message).toBe('')

    await clickSave(w)

    expect(useToastStore().message).toBe('맞춤 조건이 저장되었습니다')
    expect(push).toHaveBeenCalledWith('/recommended')
    w.unmount()
  })

  it('[7] 요청 중에 화면을 떠나면(언마운트) 이동하지 않고 경고도 없다. 저장 요청은 그대로 갔다', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    const w = await mountWith()
    await clickSave(w)

    w.unmount()
    pending.resolve(EMPTY)
    await flushPromises()

    expect(saveConditions).toHaveBeenCalledTimes(1)
    expect(push).not.toHaveBeenCalled()
    expect(warn).not.toHaveBeenCalled()
  })

  it('[7] 요청 중에 화면을 떠난 뒤 실패해도 경고 없이 끝난다', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    const w = await mountWith()
    await clickSave(w)

    w.unmount()
    pending.reject(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
    await flushPromises()

    expect(push).not.toHaveBeenCalled()
    expect(warn).not.toHaveBeenCalled()
  })

  it.each([
    [
      '403 FORBIDDEN',
      new ApiError({ code: 'FORBIDDEN', status: 403, message: '서버문구' }),
      FORBIDDEN,
    ],
    [
      '400 INVALID_INPUT',
      new ApiError({ code: 'INVALID_INPUT', status: 400, message: '서버문구' }),
      INVALID,
    ],
    ['500', new ApiError({ code: 'INTERNAL_ERROR', status: 500, message: '서버문구' }), TRY_LATER],
    ['NETWORK_ERROR', new ApiError({ code: 'NETWORK_ERROR', message: '서버문구' }), TRY_LATER],
    [
      'UNKNOWN_ERROR',
      new ApiError({ code: 'UNKNOWN_ERROR', status: 200, message: '서버문구' }),
      TRY_LATER,
    ],
    ['403인데 다른 코드', new ApiError({ code: 'OTHER', status: 403 }), TRY_LATER],
  ])(
    '[8] %s로 실패하면 버튼 위 role=alert 한 줄 문구가 보이고 입력은 그대로, 이동 없음, 다시 누를 수 있다',
    async (_label, error, expected) => {
      vi.mocked(saveConditions).mockRejectedValueOnce(error)
      const w = await mountWith({ includeKeywords: ['클라우드'], budgetMin: 100 })

      await clickSave(w)

      expect(formAlert(w).text()).toBe(expected)
      expect(formAlert(w).text()).not.toContain('서버문구')
      expect(formAlert(w).classes()).toContain('text-error')
      // 버튼 위에 있다
      expect(
        formAlert(w).element.compareDocumentPosition(saveButton(w).element) &
          Node.DOCUMENT_POSITION_FOLLOWING,
      ).toBeTruthy()
      expect(push).not.toHaveBeenCalled()
      expect(closeButton(w, '클라우드').exists()).toBe(true)
      expect(minInput(w).element.value).toBe('100')
      expect(saveButton(w).classes()).not.toContain('v-btn--loading')
      expect(includeInput(w).attributes('readonly')).toBeUndefined()
      expect(closeButton(w, '클라우드').attributes('disabled')).toBeUndefined()

      await clickSave(w)

      expect(saveConditions).toHaveBeenCalledTimes(2)
      expect(push).toHaveBeenCalledWith('/recommended')
      expect(formAlert(w).exists()).toBe(false)
      w.unmount()
    },
  )

  it('[8] 재발급 뒤에도 남은 401(로그인 상태 그대로)은 「잠시 후 다시 시도해 주십시오」다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: { name: '홍길동', role: 'OWNER' } })
    vi.mocked(saveConditions).mockRejectedValueOnce(
      new ApiError({ code: 'UNAUTHORIZED', status: 401 }),
    )
    const w = await mountWith()

    await clickSave(w)

    expect(auth.isLoggedIn).toBe(true)
    expect(formAlert(w).text()).toBe(TRY_LATER)
    w.unmount()
  })

  it('[8] 401과 함께 로그인 상태가 비워지면 문구 없이 로딩만 풀린다 (인터셉터가 로그인으로 보낸다)', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: { name: '홍길동', role: 'OWNER' } })
    vi.mocked(saveConditions).mockImplementationOnce(() => {
      auth.clear()
      return Promise.reject(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    })
    const w = await mountWith({ includeKeywords: ['클라우드'] })

    await clickSave(w)

    expect(auth.isLoggedIn).toBe(false)
    expect(formAlert(w).exists()).toBe(false)
    expect(push).not.toHaveBeenCalled()
    expect(saveButton(w).classes()).not.toContain('v-btn--loading')
    expect(closeButton(w, '클라우드').exists()).toBe(true)
    w.unmount()
  })

  it('[8] 검사에 걸리면 이전 폼 오류는 지워지고 요청은 가지 않는다', async () => {
    const w = await mountWith()
    await showFormError(w)
    await type(includeInput(w), '클라우드')

    await clickSave(w)

    expect(formAlert(w).exists()).toBe(false)
    expect(saveConditions).toHaveBeenCalledTimes(1)
    w.unmount()
  })

  it('[9] 관심 칸 칩을 더하면 폼 오류가 지워진다', async () => {
    const w = await mountWith()
    await showFormError(w)

    await press(includeInput(w), '클라우드')

    expect(formAlert(w).exists()).toBe(false)
    w.unmount()
  })

  it('[9] 제외 칸 칩을 더하면 폼 오류가 지워진다', async () => {
    const w = await mountWith()
    await showFormError(w)

    await press(excludeInput(w), '해킹')

    expect(formAlert(w).exists()).toBe(false)
    w.unmount()
  })

  it.each([
    ['관심', '클라우드'],
    ['제외', '해킹'],
  ])('[9] %s 칸 칩을 ×로 지우면 폼 오류가 지워진다', async (_kind, keyword) => {
    const w = await mountWith({
      includeKeywords: ['클라우드'],
      excludeKeywords: ['해킹'],
    })
    await showFormError(w)

    await closeButton(w, keyword).trigger('click')

    expect(formAlert(w).exists()).toBe(false)
    w.unmount()
  })

  it.each([
    ['최소', minInput],
    ['최대', maxInput],
  ])('[9] 예산 %s 칸을 고치면 폼 오류가 지워진다', async (_label, input) => {
    const w = await mountWith()
    await showFormError(w)

    await type(input(w), '100')

    expect(formAlert(w).exists()).toBe(false)
    w.unmount()
  })

  it('[9] 분류를 더하거나 지우면 폼 오류가 지워진다', async () => {
    // 분류 칸은 선택지에 있는 값만 받는다 (#468 리뷰)
    vi.mocked(getCategories).mockResolvedValue({
      groups: [{ largeName: '소프트웨어', categories: [{ name: '응용소프트웨어', count: 1 }] }],
      collectedAt: null,
    })
    const w = await mountWith({ categories: ['네트워크장비'] })
    await showFormError(w)

    await pick(w, '응용소프트웨어')
    expect(formAlert(w).exists()).toBe(false)

    await showFormError(w)
    await closeButton(w, '네트워크장비').trigger('click')
    expect(formAlert(w).exists()).toBe(false)
    w.unmount()
  })

  it('[9] 협상 체크를 바꾸면 폼 오류가 지워진다', async () => {
    const w = await mountWith()
    await showFormError(w)

    await checkbox(w).setValue(true)

    expect(formAlert(w).exists()).toBe(false)
    w.unmount()
  })

  it('[9] 입력 중인 글자(Enter 전)만으로는 폼 오류가 지워지지 않는다', async () => {
    const w = await mountWith()
    await showFormError(w)

    await type(includeInput(w), '클라')

    expect(formAlert(w).text()).toBe(TRY_LATER)
    w.unmount()
  })

  it.each([
    ['최소', minInput, 'min'],
    ['최대', maxInput, 'max'],
  ])(
    '[10] 예산 %s 칸 Enter는 저장 버튼과 같다: 검사부터 하고 통과하면 저장한다',
    async (_l, input, key) => {
      const w = await mountWith()
      await type(input(w), 'abc')

      const invalid = enter(input(w))
      await flushPromises()

      expect(invalid.defaultPrevented).toBe(true)
      expect(saveConditions).not.toHaveBeenCalled()
      expect(w.find(`#conditions-budget-${key}-note`).text()).toBe(FORMAT_ERROR)
      expect(isFocused(input(w))).toBe(true)

      await type(input(w), '100')
      enter(input(w))
      await flushPromises()

      expect(saveConditions).toHaveBeenCalledTimes(1)
      expect(push).toHaveBeenCalledWith('/recommended')
      w.unmount()
    },
  )

  it.each([
    ['isComposing', { isComposing: true }],
    ['keyCode 229', { keyCode: 229 }],
  ])('[10] 예산 칸에서 한글 조합 중 Enter(%s)는 저장하지 않는다', async (_l, init) => {
    const w = await mountWith()

    enter(minInput(w), init)
    enter(maxInput(w), init)
    await flushPromises()

    expect(saveConditions).not.toHaveBeenCalled()
    w.unmount()
  })

  it('[10] 브라우저 폼 제출로는 저장하지 않는다 (맥 한글 입력기가 키워드 칸에서 Enter 글자만 보내는 경우)', async () => {
    const w = await mountWith({ includeKeywords: ['보안'] })
    expect(w.find('form button[type="submit"]').exists()).toBe(false)

    await w.find('form').trigger('submit')
    await flushPromises()

    expect(saveConditions).not.toHaveBeenCalled()
    expect(push).not.toHaveBeenCalled()
    w.unmount()
  })

  it.each([
    ['관심', includeInput],
    ['제외', excludeInput],
  ])(
    '[10] %s 키워드 칸 Enter는 칩 더하기·빈 칸·거절 모두 기본 동작을 막아 제출되지 않는다',
    async (_l, input) => {
      const w = await mountWith({ includeKeywords: ['보안'], excludeKeywords: ['해킹'] })

      const added = await press(input(w), '새키워드')
      const empty = await press(input(w), '')
      const rejected = await press(input(w), '보안')
      const composing = new KeyboardEvent('keydown', {
        key: 'Enter',
        isComposing: true,
        bubbles: true,
        cancelable: true,
      })
      input(w).element.dispatchEvent(composing)

      expect(added.defaultPrevented).toBe(true)
      expect(empty.defaultPrevented).toBe(true)
      expect(rejected.defaultPrevented).toBe(true)
      expect(composing.defaultPrevented).toBe(true)
      expect(saveConditions).not.toHaveBeenCalled()
      w.unmount()
    },
  )

  it('[11] ① 다른 칸의 겹친 칩을 ×로 지우면 이 칸의 겹침 문구가 지워진다', async () => {
    const w = await mountWith({ excludeKeywords: ['보안'] })
    await press(includeInput(w), '보안')
    expect(keywordError(w, 'include').text()).toBe(OVERLAP)

    await closeButton(w, '보안').trigger('click')

    expect(keywordError(w, 'include').exists()).toBe(false)
    expect(includeInput(w).attributes('aria-invalid')).not.toBe('true')
    // 칸에 남은 글자는 그대로라 다시 Enter 하면 칩이 된다
    expect(includeInput(w).element.value).toBe('보안')
    w.unmount()
  })

  it('[11] ① 겹침이 남아 있으면(다른 칩을 지움) 겹침 문구는 그대로다', async () => {
    const w = await mountWith({ excludeKeywords: ['보안', '해킹'] })
    await press(includeInput(w), '보안')

    await closeButton(w, '해킹').trigger('click')

    expect(keywordError(w, 'include').text()).toBe(OVERLAP)
    w.unmount()
  })

  it('[11] ① 겹침이 아닌 다른 문구(중복)는 다른 칸 칩이 지워져도 그대로다', async () => {
    const w = await mountWith({ includeKeywords: ['보안'], excludeKeywords: ['해킹'] })
    await press(includeInput(w), '보안')
    expect(keywordError(w, 'include').text()).toBe(DUPLICATE)

    await closeButton(w, '해킹').trigger('click')

    expect(keywordError(w, 'include').text()).toBe(DUPLICATE)
    w.unmount()
  })

  it('[11] ① 겹침 문구 뒤 저장으로 남은 글자 문구로 바뀐 칸은 다른 칸 칩을 지워도 남은 글자 문구가 그대로다', async () => {
    const w = await mountWith({ excludeKeywords: ['보안'] })
    await press(includeInput(w), '보안')
    await clickSave(w)
    expect(keywordError(w, 'include').text()).toBe(LEFTOVER)

    await closeButton(w, '보안').trigger('click')

    expect(keywordError(w, 'include').text()).toBe(LEFTOVER)
    w.unmount()
  })

  it('[11] ② 응답 예산이 처음부터 0이면 칸에 「0」, 도움 글자는 「0원」이다', async () => {
    const w = await mountWith({ budgetMin: 0, budgetMax: 0 })

    expect(minInput(w).element.value).toBe('0')
    expect(maxInput(w).element.value).toBe('0')
    expect(w.find('#conditions-budget-min-note').text()).toBe('0원')
    expect(w.find('#conditions-budget-max-note').text()).toBe('0원')

    await clickSave(w)
    expect(saveConditions).toHaveBeenCalledWith(
      expect.objectContaining({ budgetMin: 0, budgetMax: 0 }),
    )
    w.unmount()
  })

  it('[11] ④ 예산 칸 묶음에 인라인 min-width 스타일이 없다', async () => {
    const w = await mountWith()

    expect(w.find('[role="group"]').html()).not.toContain('style="min-width')
    // FR-MATCH-02.6 M4(1.5차): 두 칸이 한 칸(UiRangeField)이 되어 칸 부품 이름만 고침
    expect(w.find('.ui-range').exists()).toBe(true)
    w.unmount()
  })
})

// [11] ③ 늦게 온 분류 응답 무시. 화면에서는 「다시 시도」가 실패 뒤에만 보여 앞 요청이 끝나기 전에 다시 부를 수 없다.
// 그래도 마지막 요청만 반영하는 가드가 있으므로 분류 칸의 retry 이벤트를 직접 내보내 앞 요청이 끝나기 전에 다시 부른다.
describe('CompanyConditionsView 분류 선택지 늦은 응답 (FR-USER-04.11 11 ③)', () => {
  const FIRST = {
    groups: [{ largeName: '첫번째', categories: [{ name: '첫분류', count: 1 }] }],
    collectedAt: null,
  }
  const SECOND = {
    groups: [{ largeName: '두번째', categories: [{ name: '둘째분류', count: 2 }] }],
    collectedAt: null,
  }
  const titles = (w) =>
    select(w)
      .props('items')
      .map((item) => item.title)

  beforeEach(() => {
    vi.mocked(getConditions).mockReset()
    vi.mocked(getCategories).mockReset()
    vi.mocked(saveConditions).mockReset()
    router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: { render: () => null } }],
    })
    vi.spyOn(router, 'push').mockResolvedValue(undefined)
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  async function mountWithTwoRequests() {
    const first = deferred()
    const second = deferred()
    vi.mocked(getCategories).mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    const w = await mountWith()
    w.findComponent({ name: 'CategoryField' }).vm.$emit('retry')
    await flushPromises()
    expect(getCategories).toHaveBeenCalledTimes(2)
    return { w, first, second }
  }

  it('[11] ③ 앞 요청의 성공 응답이 뒤 요청보다 늦게 와도 뒤 요청 결과를 지키고, 늦은 응답은 무시한다', async () => {
    const { w, first, second } = await mountWithTwoRequests()

    second.resolve(SECOND)
    await flushPromises()
    expect(titles(w)).toEqual(['두번째', '둘째분류 (2)'])

    first.resolve(FIRST)
    await flushPromises()

    expect(titles(w)).toEqual(['두번째', '둘째분류 (2)'])
    expect(w.text()).not.toContain('분류를 불러오지 못했습니다')
    w.unmount()
  })

  it('[11] ③ 앞 요청의 실패 응답이 뒤 요청보다 늦게 와도 오류 상태로 바뀌지 않는다', async () => {
    const { w, first, second } = await mountWithTwoRequests()

    second.resolve(SECOND)
    await flushPromises()
    first.reject(new ApiError({ code: 'NETWORK_ERROR' }))
    await flushPromises()

    expect(w.text()).not.toContain('분류를 불러오지 못했습니다')
    expect(select(w).props('disabled')).toBe(false)
    expect(titles(w)).toEqual(['두번째', '둘째분류 (2)'])
    w.unmount()
  })

  it('[11] ③ 앞 요청이 뒤 요청보다 먼저 와도 뒤 요청이 끝나기 전까지 로딩이 이어지다 뒤 요청 결과가 된다', async () => {
    const { w, first, second } = await mountWithTwoRequests()

    first.resolve(FIRST)
    await flushPromises()
    expect(select(w).props('loading')).toBe(true)
    expect(select(w).props('items')).toEqual([])

    second.resolve(SECOND)
    await flushPromises()

    expect(titles(w)).toEqual(['두번째', '둘째분류 (2)'])
    w.unmount()
  })
})
