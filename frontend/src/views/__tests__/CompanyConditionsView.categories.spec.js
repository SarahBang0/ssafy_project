// FR-MATCH-02.6 M4(1.5차): 분류 칸 자리표시자를 「중분류 선택」 → 「중분류」로 바꿔 기대 글자만 고침
// FR-USER-03.15(12/08): 맞춤 조건이 먼저 보기 화면이 되어, 입력 칸을 보는 테스트는 대표로 로그인해(빈 조건이면 바로 입력) 「맞춤 조건 수정하기」를 누른 뒤 확인한다 (openConditionsEditor). 보기 화면의 맞춤 공고 건수 API는 가짜로 둔다. 기대값과 문구(「~어요」→하십시오체)만 맞췄다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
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

// 관심 분류 칸·협상 체크박스 (04.10 5~11)와 칸 순서(12).
const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}
const GROUPS = {
  groups: [
    {
      largeName: '소프트웨어',
      categories: [
        { name: '응용소프트웨어', count: 12 },
        { name: '시스템소프트웨어', count: 3 },
      ],
    },
    { largeName: '정보통신', categories: [{ name: '네트워크장비', count: 7 }] },
  ],
  collectedAt: '2026-12-02T09:00:00+09:00',
}

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

async function mountWith(conditions = {}) {
  vi.mocked(getConditions).mockResolvedValue({ ...EMPTY, ...conditions })
  const w = mount(CompanyConditionsView, { attachTo: document.body })
  await flushPromises()
  await openConditionsEditor(w)
  return w
}

const select = (w) => w.findComponent({ name: 'VSelect' })
const selectInput = (w) => w.find('#conditions-category')
const chips = (w) => {
  const wrap = selectInput(w).element.closest('div.v-input').parentElement
  return [...wrap.querySelectorAll('.v-chip__content')].map((el) => el.textContent.trim())
}
const fullNote = (w) => w.find('#conditions-category-full')
const retryButton = (w) => w.findAll('button').find((b) => b.text() === '다시 시도')
// 선택 칸에서 항목을 고른 것과 같다 (v-select가 내보내는 값)
async function pick(w, name) {
  select(w).vm.$emit('update:modelValue', name)
  await flushPromises()
}
const names = (count) => Array.from({ length: count }, (_, i) => `분류${i + 1}`)

describe('CompanyConditionsView 관심 분류 (FR-USER-04.10)', () => {
  beforeEach(() => {
    vi.mocked(getConditions).mockReset()
    vi.mocked(getCategories).mockReset()
    vi.mocked(getCategories).mockResolvedValue(GROUPS)
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('[5] 라벨이 선택 칸과 연결되고 자리표시자가 「중분류」이며 저장된 분류가 응답 순서 칩(이름만)이다', async () => {
    const w = await mountWith({ categories: ['네트워크장비', '응용소프트웨어'] })

    const label = w.findAll('label').find((l) => l.text() === '관심 분류 (공공조달 중분류)')
    expect(label.attributes('for')).toBe('conditions-category')
    expect(selectInput(w).element.tagName).toBe('INPUT')
    expect(selectInput(w).attributes('placeholder')).toBe('중분류')
    expect(chips(w)).toEqual(['네트워크장비', '응용소프트웨어'])
    w.unmount()
  })

  it('[6] 조건 응답을 기다리지 않고 들어오자마자 getCategories를 한 번 부른다', async () => {
    vi.mocked(getConditions).mockReturnValue(deferred().promise)

    const w = mount(CompanyConditionsView)
    await flushPromises()
    await openConditionsEditor(w)

    expect(getConditions).toHaveBeenCalledTimes(1)
    expect(getCategories).toHaveBeenCalledTimes(1)
    w.unmount()
  })

  it('[6] 조건 불러오기 「다시 시도」는 getCategories를 다시 부르지 않는다', async () => {
    vi.mocked(getConditions)
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
      .mockResolvedValueOnce(EMPTY)
    const w = mount(CompanyConditionsView)
    await flushPromises()
    await openConditionsEditor(w)

    await retryButton(w).trigger('click')
    await flushPromises()

    expect(getConditions).toHaveBeenCalledTimes(2)
    expect(getCategories).toHaveBeenCalledTimes(1)
    w.unmount()
  })

  it('[6] 부르는 동안 선택 칸은 로딩·비활성이고, 끝나면 toCategoryItems 선택지(묶음 제목 + 「이름 (건수)」, 값은 이름)가 된다', async () => {
    const pending = deferred()
    vi.mocked(getCategories).mockReturnValue(pending.promise)
    const w = await mountWith()

    expect(select(w).props('loading')).toBe(true)
    expect(select(w).props('disabled')).toBe(true)
    expect(selectInput(w).attributes('disabled')).toBeDefined()

    pending.resolve(GROUPS)
    await flushPromises()

    expect(select(w).props('loading')).toBe(false)
    expect(select(w).props('disabled')).toBe(false)
    expect(select(w).props('items')).toEqual([
      { type: 'subheader', title: '소프트웨어' },
      { title: '응용소프트웨어 (12)', value: '응용소프트웨어' },
      { title: '시스템소프트웨어 (3)', value: '시스템소프트웨어' },
      { type: 'subheader', title: '정보통신' },
      { title: '네트워크장비 (7)', value: '네트워크장비' },
    ])
    w.unmount()
  })

  it('[7] 고르면 맨 뒤 칩으로 더해지고 선택 칸은 비어 자리표시자가 보인다', async () => {
    const w = await mountWith({ categories: ['네트워크장비'] })

    await pick(w, '응용소프트웨어')

    expect(chips(w)).toEqual(['네트워크장비', '응용소프트웨어'])
    expect(select(w).props('modelValue')).toBeNull()
    expect(selectInput(w).element.value).toBe('')
    expect(selectInput(w).attributes('placeholder')).toBe('중분류')
    w.unmount()
  })

  it('[7] 이미 고른 분류는 선택지에서 비활성(props.disabled)이고 묶음 제목·안 고른 항목은 그대로다', async () => {
    const w = await mountWith({ categories: ['시스템소프트웨어'] })

    const items = select(w).props('items')

    expect(items).toEqual([
      { type: 'subheader', title: '소프트웨어' },
      { title: '응용소프트웨어 (12)', value: '응용소프트웨어' },
      { title: '시스템소프트웨어 (3)', value: '시스템소프트웨어', props: { disabled: true } },
      { type: 'subheader', title: '정보통신' },
      { title: '네트워크장비 (7)', value: '네트워크장비' },
    ])
    await pick(w, '응용소프트웨어')
    expect(select(w).props('items')[1].props).toEqual({ disabled: true })
    w.unmount()
  })

  it('[7] 열린 메뉴에서도 이미 고른 항목은 비활성으로 보인다', async () => {
    // jsdom에는 visualViewport가 없어 Vuetify 메뉴가 못 열린다
    vi.stubGlobal('visualViewport', {
      width: 1024,
      height: 768,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener() {},
      removeEventListener() {},
    })
    const w = await mountWith({ categories: ['시스템소프트웨어'] })

    await select(w).find('.v-field').trigger('mousedown')
    await flushPromises()

    const rows = [...document.body.querySelectorAll('.v-list-item')]
    const disabledTitles = rows
      .filter((el) => el.classList.contains('v-list-item--disabled'))
      .map((el) => el.textContent.trim())
    expect(rows.length).toBe(3)
    expect(disabledTitles).toEqual(['시스템소프트웨어 (3)'])
    w.unmount()
  })

  it('[7] 선택 칸에서 글자 키를 눌러도 묶음 제목(대분류)은 칩이 되지 않는다', async () => {
    const w = await mountWith({ categories: ['네트워크장비'] })

    // v-select는 글자 키로 그 글자로 시작하는 첫 줄을 고른다. 묶음 제목 「소프트웨어」가 첫 줄이다
    await selectInput(w).trigger('keydown', { key: '소' })
    await flushPromises()
    await pick(w, '정보통신')

    expect(chips(w)).toEqual(['네트워크장비'])
    w.unmount()
  })

  it('[7] 같은 값이 다시 들어와도 칩은 하나 그대로고 안내는 없다', async () => {
    const w = await mountWith({ categories: ['응용소프트웨어'] })

    await pick(w, '응용소프트웨어')

    expect(chips(w)).toEqual(['응용소프트웨어'])
    expect(w.text()).not.toContain('이미')
    w.unmount()
  })

  it('[8] 분류가 20개면 선택 칸이 비활성이고 「관심 분류는 20개까지 넣을 수 있습니다」가 보인다', async () => {
    const w = await mountWith({ categories: names(20) })

    expect(select(w).props('disabled')).toBe(true)
    expect(fullNote(w).text()).toBe('관심 분류는 20개까지 넣을 수 있습니다')
    expect(selectInput(w).attributes('aria-describedby')).toBe('conditions-category-full')
    w.unmount()
  })

  it('[8] 20개일 때 더 들어오는 값은 무시하고, 19개면 활성이며 문구가 없다', async () => {
    const w = await mountWith({ categories: names(20) })
    await pick(w, '응용소프트웨어')
    expect(chips(w)).toHaveLength(20)

    await w.find('button[aria-label="분류1 삭제"]').trigger('click')

    expect(chips(w)).toHaveLength(19)
    expect(select(w).props('disabled')).toBe(false)
    expect(fullNote(w).exists()).toBe(false)
    w.unmount()
  })

  it.each([
    ['500', new ApiError({ code: 'INTERNAL_ERROR', status: 500 })],
    ['NETWORK_ERROR', new ApiError({ code: 'NETWORK_ERROR' })],
    ['UNKNOWN_ERROR', new ApiError({ code: 'UNKNOWN_ERROR' })],
  ])(
    '[9] %s로 실패하면 분류 칸 아래 안내와 「다시 시도」가 보이고 선택 칸은 비활성이다. 누르면 getCategories만 다시 부르고 그 동안 누를 수 없다',
    async (_label, error) => {
      const second = deferred()
      vi.mocked(getCategories).mockRejectedValueOnce(error).mockReturnValueOnce(second.promise)
      const w = await mountWith()

      expect(w.text()).toContain('분류를 불러오지 못했습니다')
      expect(select(w).props('disabled')).toBe(true)
      expect(w.find('[role="alert"]').exists()).toBe(false)

      await retryButton(w).trigger('click')
      expect(getCategories).toHaveBeenCalledTimes(2)
      expect(getConditions).toHaveBeenCalledTimes(1)
      expect(retryButton(w).attributes('disabled')).toBeDefined()
      await retryButton(w).trigger('click')
      expect(getCategories).toHaveBeenCalledTimes(2)

      second.resolve(GROUPS)
      await flushPromises()
      expect(w.text()).not.toContain('불러오지 못했어요')
      expect(retryButton(w)).toBeUndefined()
      expect(select(w).props('disabled')).toBe(false)
      expect(select(w).props('items')).toHaveLength(5)
      w.unmount()
    },
  )

  it('[9] 실패 중에도 저장된 분류 칩(목록에 없는 것 포함)이 보이고 ×로 지울 수 있다', async () => {
    vi.mocked(getCategories).mockRejectedValue(new ApiError({ code: 'NETWORK_ERROR' }))
    const w = await mountWith({ categories: ['네트워크장비', '이제없는분류'] })
    expect(chips(w)).toEqual(['네트워크장비', '이제없는분류'])

    await w.find('button[aria-label="이제없는분류 삭제"]').trigger('click')

    expect(chips(w)).toEqual(['네트워크장비'])
    w.unmount()
  })

  it('[10] 칩 × 버튼의 접근 이름은 「<분류> 삭제」이고 누르면 그 칩이 지워진다', async () => {
    const w = await mountWith({
      categories: ['네트워크장비', '응용소프트웨어', '시스템소프트웨어'],
    })

    const close = w.find('button[aria-label="응용소프트웨어 삭제"]')
    expect(close.exists()).toBe(true)
    await close.trigger('click')

    expect(chips(w)).toEqual(['네트워크장비', '시스템소프트웨어'])
    expect(w.find('button[aria-label="응용소프트웨어 삭제"]').exists()).toBe(false)
    w.unmount()
  })

  it.each([
    [true, true],
    [false, false],
  ])(
    '[11] 협상 체크박스 「제안서로 평가하는 공고만 보기」의 처음 값이 응답 %s면 %s고, 누르면 바뀐다',
    async (initial) => {
      const w = await mountWith({ negotiationOnly: initial })

      const label = w.findAll('label').find((l) => l.text() === '제안서로 평가하는 공고만 보기')
      const box = w.find(`#${label.attributes('for')}`)
      expect(box.element.checked).toBe(initial)

      await box.setValue(!initial)

      expect(box.element.checked).toBe(!initial)
      w.unmount()
    },
  )

  it('[12] 칸 순서는 관심 키워드 → 제외 키워드 → 예산 → 관심 분류 → 협상이다', async () => {
    const w = await mountWith()

    const anchors = [
      '#conditions-include-keyword',
      '#conditions-exclude-keyword',
      '#conditions-budget-min',
      '#conditions-category',
      'input[type="checkbox"]',
    ].map((selector) => w.find(selector).element)

    const inOrder = anchors.every(
      (el, i) =>
        i === 0 || anchors[i - 1].compareDocumentPosition(el) & Node.DOCUMENT_POSITION_FOLLOWING,
    )
    expect(inOrder).toBe(true)
    expect(w.find('form').exists()).toBe(true)
    w.unmount()
  })

  const follows = (before, after) =>
    Boolean(before.compareDocumentPosition(after) & Node.DOCUMENT_POSITION_FOLLOWING)
  const chipRow = (w) => w.find('.v-chip').element.parentElement

  it('20개면 선택 칸 → 칩 줄 → 「20개까지」 안내 순서이고 사이가 8px씩이다 (FR-MYPAGE-01.36)', async () => {
    const w = await mountWith({ categories: names(20) })

    expect(follows(selectInput(w).element, chipRow(w))).toBe(true)
    expect(follows(chipRow(w), fullNote(w).element)).toBe(true)
    expect(chipRow(w).classList).toContain('mt-2')
    expect(fullNote(w).classes()).toContain('mt-2')
    w.unmount()
  })

  it('불러오기에 실패하면 선택 칸 → 칩 줄 → 실패 안내 · 「다시 시도」 순서다 (FR-MYPAGE-01.36)', async () => {
    vi.mocked(getCategories).mockRejectedValue(new ApiError({ code: 'NETWORK_ERROR' }))
    const w = await mountWith({ categories: ['네트워크장비'] })
    const failNote = w.findAll('p').find((p) => p.text() === '분류를 불러오지 못했습니다')

    expect(follows(selectInput(w).element, chipRow(w))).toBe(true)
    expect(follows(chipRow(w), failNote.element)).toBe(true)
    expect(follows(failNote.element, retryButton(w).element)).toBe(true)
    w.unmount()
  })
})
