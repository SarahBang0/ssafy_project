// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-USER-03.15(12/08): 맞춤 조건이 먼저 보기 화면이 되어, 입력 칸을 보는 테스트는 대표로 로그인해(빈 조건이면 바로 입력) 「맞춤 조건 수정하기」를 누른 뒤 확인한다 (openConditionsEditor). 보기 화면의 맞춤 공고 건수 API는 가짜로 둔다. 기대값과 문구(「~어요」→하십시오체)만 맞췄다.
// FR-MATCH-02.6 M4(1.5차): 예산 칸이 공고 검색 금액(02.27)과 같은 한 칸(UiRangeField)이 되어 기대값을 고침.
//   칸 글자는 1,000 단위 쉼표로 보인다([1] 처음 값). 칸 아래 글자 줄은 칸마다 감싸는 div가 없어져 입력 id + '-note'로 찾는다(도우미 noteOf · noteClass).
//   도움 · 오류 · 역전 오류 · aria 검사는 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { getCategories } from '@/api/categories'
import { getConditions } from '@/api/companies'
import CompanyConditionsView from '@/views/CompanyConditionsView.vue'
import { useAuthStore } from '@/stores/auth'
import { openConditionsEditor } from './companyTestHelpers'

vi.mock('@/api/companies')
vi.mock('@/api/recommended')
vi.mock('@/api/categories')

// 03.15: 입력 화면은 대표만 연다 (테스트마다 로그인을 바꾸면 그 값이 이긴다)
beforeEach(() => {
  useAuthStore().setLogin({ accessToken: 'owner', member: { name: '대표', role: 'OWNER' } })
})

// 예산 칸 (04.10 1~4). 칸은 접근 이름으로 찾는다.
const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}

const RANGE_ERROR = '최소 금액이 최대 금액보다 큽니다'
const FORMAT_ERROR = '숫자만 입력해 주십시오'

async function mountWith(conditions = {}) {
  vi.mocked(getConditions).mockResolvedValue({ ...EMPTY, ...conditions })
  const w = mount(CompanyConditionsView, { attachTo: document.body })
  await flushPromises()
  await openConditionsEditor(w)
  return w
}

const minInput = (w) => w.find('input[aria-label="예산 최소"]')
const maxInput = (w) => w.find('input[aria-label="예산 최대"]')

// 칸 아래 글자 줄 (입력 id + '-note')
const noteEl = (input) => document.getElementById(`${input.attributes('id')}-note`)
const noteOf = (input) => noteEl(input)?.textContent.trim() ?? null
const noteClass = (input) => noteEl(input)?.className ?? ''
const rangeNote = (w) => w.find('#conditions-budget-range')

async function type(input, value) {
  await input.setValue(value)
  await flushPromises()
}
async function blur(input) {
  await input.trigger('blur')
  await flushPromises()
}

describe('CompanyConditionsView 예산 칸 (FR-USER-04.10)', () => {
  beforeEach(() => {
    vi.mocked(getConditions).mockReset()
    vi.mocked(getCategories).mockReset()
    vi.mocked(getCategories).mockResolvedValue({ groups: [], collectedAt: null })
  })

  it('[1] 묶음 라벨·칸 접근 이름·자리표시자·inputmode가 있고 처음 값은 응답 숫자(1,000 단위 쉼표)다', async () => {
    const w = await mountWith({ budgetMin: 50000000, budgetMax: 120000000 })

    const label = w.find('#conditions-budget-label')
    expect(label.text()).toBe('예산 범위 (원)')
    const group = w.find('[role="group"]')
    expect(group.attributes('aria-labelledby')).toBe('conditions-budget-label')
    expect(group.find('input[aria-label="예산 최소"]').exists()).toBe(true)
    expect(group.find('input[aria-label="예산 최대"]').exists()).toBe(true)
    expect(minInput(w).attributes('placeholder')).toBe('최소')
    expect(maxInput(w).attributes('placeholder')).toBe('최대')
    expect(minInput(w).attributes('inputmode')).toBe('numeric')
    expect(maxInput(w).attributes('inputmode')).toBe('numeric')
    expect(minInput(w).element.value).toBe('50,000,000')
    expect(maxInput(w).element.value).toBe('120,000,000')
    w.unmount()
  })

  it('[1] 응답 예산이 null이면 두 칸 모두 빈 칸이다', async () => {
    const w = await mountWith()

    expect(minInput(w).element.value).toBe('')
    expect(maxInput(w).element.value).toBe('')
    w.unmount()
  })

  it('[2] 처음 값의 읽기 도움 글자가 칸 아래 보이고, 빈 칸은 줄이 없다', async () => {
    const w = await mountWith({ budgetMin: 50000000 })

    expect(noteOf(minInput(w))).toBe('5,000만원')
    expect(noteClass(minInput(w))).toContain('text-medium-emphasis')
    expect(noteOf(maxInput(w))).toBeNull()
    w.unmount()
  })

  it.each([
    ['50000000', '5,000만원'],
    ['500000000', '5억원'],
    ['0', '0원'],
    ['', null],
    ['abc', null],
  ])('[2] 최소 칸에 「%s」를 쓰면 도움 글자는 %s다 (blur 없이 바로)', async (typed, expected) => {
    const w = await mountWith()

    await type(minInput(w), typed)

    expect(noteOf(minInput(w))).toBe(expected)
    w.unmount()
  })

  it('[2] 최대 칸도 같은 도움 글자를 칸 아래에 보이고, 고치면 바로 바뀐다', async () => {
    const w = await mountWith({ budgetMax: 500000000 })
    expect(noteOf(maxInput(w))).toBe('5억원')

    await type(maxInput(w), '50000000')

    expect(noteOf(maxInput(w))).toBe('5,000만원')
    w.unmount()
  })

  it('[3] 입력만 하면 오류가 없고, 칸을 떠나면 그 칸 아래 「숫자만 입력해 주십시오」가 도움 글자 대신 보인다', async () => {
    const w = await mountWith({ budgetMax: 500000000 })

    await type(minInput(w), 'abc')
    expect(noteOf(minInput(w))).toBeNull()
    expect(minInput(w).attributes('aria-invalid')).not.toBe('true')

    await blur(minInput(w))

    expect(noteOf(minInput(w))).toBe(FORMAT_ERROR)
    expect(noteClass(minInput(w))).toContain('text-error')
    expect(minInput(w).attributes('aria-invalid')).toBe('true')
    const describedBy = minInput(w).attributes('aria-describedby')
    expect(w.find(`#${describedBy}`).text()).toBe(FORMAT_ERROR)
    // 다른 칸은 그대로 (도움 글자 유지, 오류 아님)
    expect(noteOf(maxInput(w))).toBe('5억원')
    expect(maxInput(w).attributes('aria-invalid')).not.toBe('true')
    expect(rangeNote(w).exists()).toBe(false)
    w.unmount()
  })

  it('[3] 그 칸을 고치면 그 칸 형식 오류가 지워지고 도움 글자가 돌아온다 (다른 칸 형식 오류는 남는다)', async () => {
    const w = await mountWith()
    await type(minInput(w), 'abc')
    await type(maxInput(w), 'xyz')
    await blur(maxInput(w))
    expect(noteOf(minInput(w))).toBe(FORMAT_ERROR)
    expect(noteOf(maxInput(w))).toBe(FORMAT_ERROR)

    await type(minInput(w), '1000')

    expect(noteOf(minInput(w))).toBe('1,000원')
    expect(minInput(w).attributes('aria-invalid')).not.toBe('true')
    expect(minInput(w).attributes('aria-describedby')).toBe('conditions-budget-min-note')
    expect(noteOf(maxInput(w))).toBe(FORMAT_ERROR)
    expect(maxInput(w).attributes('aria-invalid')).toBe('true')
    w.unmount()
  })

  it.each([
    ['최소 칸', minInput],
    ['최대 칸', maxInput],
  ])('[4] 최소 1000·최대 999에서 %s만 떠나도 묶음 아래 역전 오류가 보인다', async (_n, blurred) => {
    const w = await mountWith({ budgetMin: 1000, budgetMax: 999 })
    expect(rangeNote(w).exists()).toBe(false)

    await blur(blurred(w))

    expect(rangeNote(w).text()).toBe(RANGE_ERROR)
    expect(rangeNote(w).classes()).toContain('text-error')
    for (const input of [minInput(w), maxInput(w)]) {
      expect(input.attributes('aria-invalid')).toBe('true')
      expect(input.attributes('aria-describedby')).toContain('conditions-budget-range')
    }
    w.unmount()
  })

  it.each([
    ['최소 칸', minInput, '500'],
    ['최대 칸', maxInput, '5000'],
  ])('[4] %s을 고치면 역전 오류가 지워진다', async (_n, edited, value) => {
    const w = await mountWith({ budgetMin: 1000, budgetMax: 999 })
    await blur(minInput(w))
    expect(rangeNote(w).exists()).toBe(true)

    await type(edited(w), value)

    expect(rangeNote(w).exists()).toBe(false)
    for (const input of [minInput(w), maxInput(w)]) {
      expect(input.attributes('aria-invalid')).not.toBe('true')
      expect(input.attributes('aria-describedby') ?? '').not.toContain('conditions-budget-range')
    }
    w.unmount()
  })

  it('[4] 한 칸이라도 형식 오류면 역전 오류는 없다', async () => {
    const w = await mountWith({ budgetMin: 1000 })
    await type(maxInput(w), 'abc')

    await blur(maxInput(w))

    expect(noteOf(maxInput(w))).toBe(FORMAT_ERROR)
    expect(rangeNote(w).exists()).toBe(false)
    w.unmount()
  })

  it('[4] 같음·한쪽만 있는 경우는 오류가 없다', async () => {
    const w = await mountWith({ budgetMin: 1000, budgetMax: 1000 })
    await blur(minInput(w))
    expect(rangeNote(w).exists()).toBe(false)

    await type(maxInput(w), '')
    await blur(maxInput(w))

    expect(rangeNote(w).exists()).toBe(false)
    w.unmount()
  })
})
