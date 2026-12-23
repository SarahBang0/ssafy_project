// FR-BID-02.27 (배포 검수 1.5차 S1): 금액 · 마감일이 한 칸 안 두 입력(UiRangeField)이 되고 금액은 1,000 단위 쉼표로 보이며,
// 이름표는 칸 위(분류 · 수요기관 · 금액 (원) · 마감일), 분류 자리 글자 「중분류」, 두 체크 칸은 토글 칩(UiToggleChip, 안에 진짜 체크박스)으로 바뀌었다.
// 그래서 칸 글자(쉼표) · 이름표 · 자리 글자 기대값을 고치고, 금액 형식 오류는 칸마다의 .v-messages 대신 금액 칸 아래 한 줄 + 그 입력의 aria-invalid로 본다.
// 체크 칸 확인은 VCheckbox 대신 토글 칩 안 체크박스로 본다. 값 · 적용 · 바로 적용 동작 검사는 그대로다.
// FR-BID-02.33: 마감일 두 칸이 브라우저 달력(type=date) 대신 읽기 전용 글자 칸 + 사이트 모양 달력이 되었다.
// 그래서 [3]의 칸 종류 기대값(date → text · readonly)을 고치고, 마감일 값을 setValue로 넣던 [2] · [8] · [9]는 달력에서 날을 고르는 pickDate로 바꿨다 (시작 > 끝 오류 · canApply · 값 기대는 그대로).
import { afterEach, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'

import SearchFilterPanel from '@/components/SearchFilterPanel.vue'

// FR-BID-02.12 필터 패널: 입력 칸·칸별 검증 (체크리스트 1~9)
// FR-BID-02.24: 예산 형식 오류 문구가 하십시오체 「숫자만 입력하십시오」로 바뀌어 기대 글자만 고침.
// 아래 02.13 항목의 번호는 02.13 체크리스트 번호다.
const APPLIED = {
  agency: '조달청',
  minPrice: 1000,
  maxPrice: 5000,
  closeFrom: '2026-12-03',
  closeTo: '2026-12-10',
  category: '정보통신',
}
const CATEGORIES = ['정보통신', '건설']

// jsdom에는 visualViewport가 없다. 분류 목록(메뉴)을 열 때 Vuetify가 읽으므로 빈 구현으로 채운다.
globalThis.visualViewport ??= {
  width: 1024,
  height: 768,
  offsetLeft: 0,
  offsetTop: 0,
  scale: 1,
  addEventListener() {},
  removeEventListener() {},
}

const wrappers = []
function mountPanel(props = {}) {
  const wrapper = mount(SearchFilterPanel, {
    props: { categories: CATEGORIES, ...props },
    attachTo: document.body,
  })
  wrappers.push(wrapper)
  return wrapper
}
afterEach(() => {
  while (wrappers.length) wrappers.pop().unmount()
})

const input = (wrapper, id) => wrapper.find(`input#${id}`)
const fieldValues = (wrapper) => ({
  agency: input(wrapper, 'filter-agency').element.value,
  minPrice: input(wrapper, 'filter-min-price').element.value,
  maxPrice: input(wrapper, 'filter-max-price').element.value,
  closeFrom: input(wrapper, 'filter-close-from').element.value,
  closeTo: input(wrapper, 'filter-close-to').element.value,
})
// FR-BID-02.33: 마감일 칸은 읽기 전용 글자 칸 + 달력이라 setValue 대신 칸을 눌러 달력에서 날을 고른다.
// 달력은 칸에 들어 있는 날의 달을 처음에 보여 주므로, 고르는 날과 같은 달(2026-12)의 값을 처음 값으로 둔다.
async function pickDate(wrapper, id, iso) {
  const settle = async () => {
    await nextTick()
    await new Promise((resolve) => setTimeout(resolve, 0))
    await nextTick()
  }
  await input(wrapper, id).trigger('click')
  await settle()
  document.body.querySelector(`.v-overlay--active [data-v-date="${iso}"] button`).click()
  await settle()
}
const DEC_10 = { closeFrom: '2026-12-10', closeTo: '2026-12-10' }
const select = (wrapper) => wrapper.findComponent({ name: 'VAutocomplete' })

describe('SearchFilterPanel (FR-BID-02.12)', () => {
  it('[1] filter 값이 칸의 처음 값이다 (예산은 1,000 단위 쉼표, 읽은 값은 쉼표 없는 숫자)', () => {
    const wrapper = mountPanel({ filter: APPLIED })

    expect(fieldValues(wrapper)).toStrictEqual({
      agency: '조달청',
      minPrice: '1,000',
      maxPrice: '5,000',
      closeFrom: '2026-12-03',
      closeTo: '2026-12-10',
    })
    expect(select(wrapper).props('modelValue')).toBe('정보통신')
    expect(wrapper.vm.values).toStrictEqual(APPLIED)
  })

  it('[1] filter가 {}이거나 없으면 모든 칸이 비어 있다', () => {
    for (const props of [{ filter: {} }, {}]) {
      const wrapper = mountPanel(props)

      expect(fieldValues(wrapper)).toStrictEqual({
        agency: '',
        minPrice: '',
        maxPrice: '',
        closeFrom: '',
        closeTo: '',
      })
      expect(wrapper.vm.values).toStrictEqual({})
    }
  })

  it('[1] filter 속성이 바뀌면 칸을 그 값으로 다시 채운다', async () => {
    const wrapper = mountPanel({ filter: APPLIED })
    await input(wrapper, 'filter-agency').setValue('입력 중')

    await wrapper.setProps({ filter: { agency: '행정안전부', minPrice: 2000000 } })

    expect(fieldValues(wrapper)).toMatchObject({
      agency: '행정안전부',
      minPrice: '2,000,000',
      maxPrice: '',
      closeFrom: '',
    })
    expect(select(wrapper).props('modelValue')).toBeNull()
  })

  it('[2] 칸을 바꿔도 패널이 올리는 이벤트가 없다', async () => {
    const wrapper = mountPanel({
      filter: { ...APPLIED, closeFrom: '2026-12-10', closeTo: '2026-12-10' },
    })

    await input(wrapper, 'filter-agency').setValue('행정안전부')
    await input(wrapper, 'filter-min-price').setValue('abc')
    await pickDate(wrapper, 'filter-close-to', '2026-12-01')
    select(wrapper).vm.$emit('update:modelValue', '건설')
    await wrapper.vm.$nextTick()

    // 패널 자신이 올린 이벤트만 센다 (자식 컴포넌트 이벤트는 따로 기록된다)
    const own = Object.keys(wrapper.emitted()).filter(
      (name) => !['input', 'change', 'focus', 'blur', 'click'].includes(name),
    )
    expect(own).toStrictEqual([])
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  // FR-BID-02.22(12/08): 확정 시안 B1에 맞춰 제목 「필터」 → 「조건 검색」, 「예산 범위 (원)」 → 「금액 (원)」,
  // 금액 자리 표시 「최소」·「최대」 → 「최소 금액」·「최대 금액」, 마감일 두 칸은 가로로 놓고 「~」로 잇는다 (구조 · 문구만 고침).
  // FR-BID-02.23 (디자인 시안 v2 377:4160): 칸 이름 「금액 (원)」 → 「금액」(단위는 자리 글자로), 자리 글자가 시안 글자로 바뀌어 고침.
  // 공공조달분류 · 수요기관 이름은 화면에서는 감추고 읽기 프로그램용 label로 남는다. maxlength · type · aria-label 확인은 그대로다.
  // FR-BID-01.66 2번(요구사항 변경): 제목 「조건 검색」 → 「상세 검색」
  it('[3] 칸: 제목 「상세 검색」과 칸 이름 4개, 자리 표시, 수요기관 maxlength 100, 마감일 읽기 전용 글자 칸(02.33)', () => {
    const wrapper = mountPanel()
    const text = wrapper.text()

    for (const name of ['상세 검색', '분류', '수요기관', '금액 (원)', '마감일']) {
      expect(text).toContain(name)
    }
    // 이름표는 모두 칸 위에 보이는 글자다 (02.27 S1)
    expect(wrapper.find('label[for="filter-category"]').classes()).toContain('ui-field-label')
    expect(wrapper.find('label[for="filter-agency"]').classes()).toContain('ui-field-label')
    expect(wrapper.find('h2').text()).toBe('상세 검색')
    expect(input(wrapper, 'filter-agency').attributes('placeholder')).toBe('수요기관')
    expect(input(wrapper, 'filter-agency').attributes('maxlength')).toBe('100')
    expect(input(wrapper, 'filter-min-price').attributes('placeholder')).toBe('최소')
    expect(input(wrapper, 'filter-max-price').attributes('placeholder')).toBe('최대')
    expect(input(wrapper, 'filter-min-price').attributes('aria-label')).toBe('예산 최소')
    expect(input(wrapper, 'filter-max-price').attributes('aria-label')).toBe('예산 최대')
    // 02.33: 브라우저 달력(type=date) 대신 읽기 전용 글자 칸 + 사이트 달력
    for (const id of ['filter-close-from', 'filter-close-to']) {
      expect(input(wrapper, id).attributes('type')).toBe('text')
      expect(input(wrapper, id).attributes('readonly')).toBeDefined()
    }
    expect(input(wrapper, 'filter-close-from').attributes('aria-label')).toBe('마감일 시작')
    expect(input(wrapper, 'filter-close-to').attributes('aria-label')).toBe('마감일 끝')
    expect(input(wrapper, 'filter-category').attributes('placeholder')).toBe('중분류')
  })

  // FR-BID-02.33 (PR #1624 변경 요청): 빈 마감일 칸에도 안내 글자가 보인다
  it('[3] 빈 마감일 두 칸에 안내 글자 「시작일」 · 「종료일」이 보인다', () => {
    const wrapper = mountPanel()
    expect(input(wrapper, 'filter-close-from').attributes('placeholder')).toBe('시작일')
    expect(input(wrapper, 'filter-close-to').attributes('placeholder')).toBe('종료일')
  })

  it('[3] 수요기관 칸은 앞뒤 공백을 지운 값을 expose한다', async () => {
    const wrapper = mountPanel()

    await input(wrapper, 'filter-agency').setValue('  행정안전부 ')

    expect(wrapper.vm.values).toStrictEqual({ agency: '행정안전부' })
  })

  // FR-BID-01.66 2차-6: × (clearable) 대신 목록 맨 아래 「선택 지우기」·「닫기」 줄
  it('[4] 분류: 선택지는 두 이름이고 × 없이 목록 아래 줄에 「닫기」가 있다', async () => {
    const wrapper = mountPanel()
    const vselect = select(wrapper)

    expect(vselect.props('items')).toStrictEqual(CATEGORIES)
    expect(vselect.props('clearable')).toBeFalsy()

    // 선택 목록을 열어 두 이름이 보이는지 확인한다 (메뉴는 body로 옮겨 그려진다)
    await vselect.find('.v-field').trigger('mousedown')
    await new Promise((resolve) => setTimeout(resolve, 50))
    const items = [...document.body.querySelectorAll('.v-list-item')].map((el) =>
      el.textContent.trim(),
    )
    expect(items).toStrictEqual(CATEGORIES)
    // 고른 것도 친 글자도 없으면 「선택 지우기」는 없다
    expect(
      [...document.body.querySelectorAll('.ui-category-menu__footer button')].map((el) =>
        el.textContent.trim(),
      ),
    ).toStrictEqual(['닫기'])
  })

  it('[4] 분류를 고르면 값이 이름 문자열이고, 비우면 값에서 빠진다', async () => {
    const wrapper = mountPanel()
    const vselect = select(wrapper)

    vselect.vm.$emit('update:modelValue', '정보통신')
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.values).toStrictEqual({ category: '정보통신' })

    vselect.vm.$emit('update:modelValue', null)
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.values).toStrictEqual({})
  })

  it('[5] 예산 「1,000」은 1000, 「 5 000 」은 5000으로 읽고, 비우면 값도 오류도 없다', async () => {
    const wrapper = mountPanel()

    await input(wrapper, 'filter-min-price').setValue('1,000')
    await input(wrapper, 'filter-max-price').setValue(' 5 000 ')
    expect(wrapper.vm.values).toStrictEqual({ minPrice: 1000, maxPrice: 5000 })

    await input(wrapper, 'filter-min-price').setValue('   ')
    await input(wrapper, 'filter-max-price').setValue('')
    expect(wrapper.vm.values).toStrictEqual({})
    expect(wrapper.text()).not.toContain('숫자만 입력하십시오')
    expect(wrapper.vm.canApply).toBe(true)
  })

  it.each([['abc'], ['-1'], ['1.5']])(
    '[6] 최소 예산 %j → 금액 칸 아래에 「숫자만 입력하십시오」, 최소 입력만 오류 표시',
    async (value) => {
      const wrapper = mountPanel()

      await input(wrapper, 'filter-min-price').setValue(value)

      expect(wrapper.find('#filter-price-error').text()).toBe('숫자만 입력하십시오')
      expect(input(wrapper, 'filter-min-price').attributes('aria-invalid')).toBe('true')
      expect(input(wrapper, 'filter-max-price').attributes('aria-invalid')).toBeUndefined()
    },
  )

  it.each([['abc'], ['-1'], ['1.5']])(
    '[6] 최대 예산 %j → 금액 칸 아래에 「숫자만 입력하십시오」, 최대 입력만 오류 표시',
    async (value) => {
      const wrapper = mountPanel()

      await input(wrapper, 'filter-max-price').setValue(value)

      expect(wrapper.find('#filter-price-error').text()).toBe('숫자만 입력하십시오')
      expect(input(wrapper, 'filter-max-price').attributes('aria-invalid')).toBe('true')
      expect(input(wrapper, 'filter-min-price').attributes('aria-invalid')).toBeUndefined()
    },
  )

  it('[7] 최소 5000 > 최대 1000 → 예산 칸 아래 「최소 금액이 최대 금액보다 큽니다」, 같은 값이면 없다', async () => {
    const wrapper = mountPanel()
    await input(wrapper, 'filter-min-price').setValue('5000')
    await input(wrapper, 'filter-max-price').setValue('1000')

    const error = wrapper.find('.filter-price-error')
    expect(error.text()).toBe('최소 금액이 최대 금액보다 큽니다')
    // 예산 칸 묶음 안, 마감일 묶음보다 앞에 있다
    expect(
      wrapper.find('#filter-max-price').element.compareDocumentPosition(error.element) &
        Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
    expect(
      error.element.compareDocumentPosition(wrapper.find('#filter-close-from').element) &
        Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()

    await input(wrapper, 'filter-max-price').setValue('5000')
    expect(wrapper.find('.filter-price-error').exists()).toBe(false)
  })

  it('[8] 시작 2026-12-10 > 끝 2026-12-03 → 마감일 칸 아래 「시작일이 종료일보다 늦습니다」, 같은 날이면 없다', async () => {
    const wrapper = mountPanel({ filter: DEC_10 })
    await pickDate(wrapper, 'filter-close-to', '2026-12-03')

    const error = wrapper.find('.filter-date-error')
    expect(error.text()).toBe('시작일이 종료일보다 늦습니다')
    expect(
      wrapper.find('#filter-close-to').element.compareDocumentPosition(error.element) &
        Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
    expect(
      // 02.22에서 분류 칸이 맨 앞으로 옮겨 가 「다음 칸」을 협상 토글로 본다 (위치만 고침)
      error.element.compareDocumentPosition(wrapper.find('#filter-negotiation').element) &
        Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()

    await pickDate(wrapper, 'filter-close-from', '2026-12-03')
    expect(wrapper.find('.filter-date-error').exists()).toBe(false)
  })

  it('[9] 오류가 있으면 canApply false, 칸을 고쳐 오류가 모두 없어지면 true (expose)', async () => {
    const wrapper = mountPanel({ filter: DEC_10 })
    expect(wrapper.vm.canApply).toBe(true)

    await input(wrapper, 'filter-min-price').setValue('abc')
    await pickDate(wrapper, 'filter-close-to', '2026-12-03')
    expect(wrapper.vm.canApply).toBe(false)

    await input(wrapper, 'filter-min-price').setValue('1000')
    expect(wrapper.vm.canApply).toBe(false)

    await pickDate(wrapper, 'filter-close-to', '2026-12-10')
    expect(wrapper.vm.canApply).toBe(true)
    expect(wrapper.vm.values).toStrictEqual({
      minPrice: 1000,
      closeFrom: '2026-12-10',
      closeTo: '2026-12-10',
    })
  })
})

// FR-BID-02.13 필터 패널 동작: 적용·초기화·포함 토글·접기 (체크리스트 1~8)
const originalWidth = window.innerWidth

// Vuetify display는 창 너비와 resize 이벤트를 따른다 (AppHeader.spec.js와 같은 방식).
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

const MOBILE = 360
const PC = 1280

async function mountAt(width, props = {}) {
  await setWidth(width)
  return mountPanel(props)
}

const button = (wrapper, name) => wrapper.findAll('button').find((el) => el.text() === name)
const negotiation = (wrapper) => wrapper.find('input#filter-negotiation')
const includeClosed = (wrapper) => wrapper.find('input#filter-include-closed')
const emptyForm = {
  agency: '',
  minPrice: '',
  maxPrice: '',
  closeFrom: '',
  closeTo: '',
}

describe('SearchFilterPanel (FR-BID-02.13)', () => {
  afterEach(async () => {
    await setWidth(originalWidth)
  })

  // FR-BID-02.23 (디자인 시안 v2): 「마감 지난 공고 포함」이 스위치에서 체크 칸으로 바뀌어 VSwitch 확인을 VCheckbox 두 개로 고침. 기본값 확인은 그대로다.
  it('[1] 협상 · 마감 지난 공고 포함 토글 칩(안에 체크박스)이 있고 기본은 꺼짐이다', async () => {
    const wrapper = await mountAt(PC)

    expect(negotiation(wrapper).element.closest('label').textContent.trim()).toBe(
      '제안서로 평가하는 공고만',
    )
    expect(includeClosed(wrapper).element.closest('label').textContent.trim()).toBe(
      '마감 지난 공고 포함',
    )
    expect(wrapper.findAllComponents({ name: 'UiToggleChip' })).toHaveLength(2)
    expect(wrapper.findComponent({ name: 'VSwitch' }).exists()).toBe(false)
    expect(negotiation(wrapper).element.checked).toBe(false)
    expect(includeClosed(wrapper).element.checked).toBe(false)
  })

  it('[1] filter의 negotiation·includeClosed가 true면 켜짐이다', async () => {
    const wrapper = await mountAt(PC, { filter: { negotiation: true, includeClosed: true } })

    expect(negotiation(wrapper).element.checked).toBe(true)
    expect(includeClosed(wrapper).element.checked).toBe(true)

    const onlyOne = await mountAt(PC, { filter: { negotiation: true, includeClosed: false } })
    expect(negotiation(onlyOne).element.checked).toBe(true)
    expect(includeClosed(onlyOne).element.checked).toBe(false)
  })

  // FR-BID-02.24: 체크 칸은 누르면 바로 올라가게 바뀌어 [2]는 칸 글자만 본다. 체크 칸은 아래 「체크 칸 바로 적용」에서 본다.
  it('[2] 칸을 입력해도 apply가 없다', async () => {
    const wrapper = await mountAt(PC)

    await input(wrapper, 'filter-agency').setValue('행정안전부')
    await input(wrapper, 'filter-min-price').setValue('1000')

    expect(wrapper.emitted('apply')).toBeUndefined()
  })

  // FR-BID-02.24: 체크 칸을 누르면 그때 바로 apply가 올라가므로, 켜진 체크 칸은 적용한 필터로 받아 「적용」 한 번만 센다.
  it('[3] 「적용」을 누르면 칸·토글 값을 담아 apply가 정확히 한 번, 검색어·정렬·쪽 없이 올라온다', async () => {
    const wrapper = await mountAt(PC, { filter: { includeClosed: true } })
    await input(wrapper, 'filter-agency').setValue('행정안전부')
    await input(wrapper, 'filter-min-price').setValue('1000')
    select(wrapper).vm.$emit('update:modelValue', 'SW 및 시스템 개발')

    await button(wrapper, '적용').trigger('click')

    expect(wrapper.emitted('apply')).toHaveLength(1)
    expect(wrapper.emitted('apply')[0]).toStrictEqual([
      {
        agency: '행정안전부',
        minPrice: 1000,
        category: 'SW 및 시스템 개발',
        negotiation: false,
        includeClosed: true,
      },
    ])
  })

  // FR-BID-02.24: 협상을 켠 상태는 적용한 필터로 받는다 (누르면 바로 올라가 「적용」 결과가 두 번째가 되므로)
  it('[3] 협상 토글을 켜면 negotiation이 true, 칸이 모두 비어도 두 토글은 늘 들어간다', async () => {
    const wrapper = await mountAt(PC, { filter: { negotiation: true } })

    await button(wrapper, '적용').trigger('click')

    expect(wrapper.emitted('apply')).toStrictEqual([[{ negotiation: true, includeClosed: false }]])
  })

  it('[4] 최소 예산이 숫자가 아니면 「적용」이 비활성이고 눌러도 apply가 없다', async () => {
    const wrapper = await mountAt(PC)
    await input(wrapper, 'filter-min-price').setValue('abc')

    const apply = button(wrapper, '적용')
    expect(apply.attributes('disabled')).toBeDefined()
    await apply.trigger('click')

    expect(wrapper.emitted('apply')).toBeUndefined()

    await input(wrapper, 'filter-min-price').setValue('1000')
    expect(button(wrapper, '적용').attributes('disabled')).toBeUndefined()
  })

  it('[5] 「초기화」는 칸을 비우고 토글을 끄고 빈 필터 apply를 한 번 올린다', async () => {
    const wrapper = await mountAt(PC, {
      filter: { ...APPLIED, negotiation: true, includeClosed: true },
    })
    await input(wrapper, 'filter-agency').setValue('입력 중')

    await button(wrapper, '초기화').trigger('click')

    expect(fieldValues(wrapper)).toStrictEqual(emptyForm)
    expect(select(wrapper).props('modelValue')).toBeNull()
    expect(negotiation(wrapper).element.checked).toBe(false)
    expect(includeClosed(wrapper).element.checked).toBe(false)
    expect(wrapper.emitted('apply')).toHaveLength(1)
    expect(wrapper.emitted('apply')[0]).toStrictEqual([
      { negotiation: false, includeClosed: false },
    ])
  })

  it('[5] 이미 비어 있어도 「초기화」는 apply를 한 번 올린다 (오류가 있어도 누를 수 있다)', async () => {
    const wrapper = await mountAt(PC)
    await button(wrapper, '초기화').trigger('click')

    expect(wrapper.emitted('apply')).toHaveLength(1)
    expect(wrapper.emitted('apply')[0]).toStrictEqual([
      { negotiation: false, includeClosed: false },
    ])

    await input(wrapper, 'filter-min-price').setValue('abc')
    await button(wrapper, '초기화').trigger('click')

    expect(wrapper.emitted('apply')).toHaveLength(2)
    expect(input(wrapper, 'filter-min-price').element.value).toBe('')
    expect(wrapper.text()).not.toContain('숫자만 입력하십시오')
  })

  it('[6] filter 속성이 바뀌면 칸과 토글이 그 값으로 다시 채워진다', async () => {
    const wrapper = await mountAt(PC, { filter: { negotiation: true, includeClosed: true } })
    await input(wrapper, 'filter-agency').setValue('입력 중')
    await negotiation(wrapper).setValue(false)

    await wrapper.setProps({
      filter: { agency: '행정안전부', category: '건설', negotiation: true },
    })

    expect(input(wrapper, 'filter-agency').element.value).toBe('행정안전부')
    expect(select(wrapper).props('modelValue')).toBe('건설')
    expect(negotiation(wrapper).element.checked).toBe(true)
    expect(includeClosed(wrapper).element.checked).toBe(false)

    await wrapper.setProps({ filter: {} })

    expect(fieldValues(wrapper)).toStrictEqual(emptyForm)
    expect(negotiation(wrapper).element.checked).toBe(false)
  })

  // FR-BID-02.22(12/08): 접기가 md 미만 「필터」 버튼에서 모든 폭의 「조건 검색 접기/펼치기」로 바뀌어 [7]·[8]을 새 동작으로 고쳤다.
  // 그대로 보는 것: aria-expanded · aria-controls, 적용 성공 · 초기화 뒤 접힘, 오류로 막히면 펼친 채.
  // 바뀐 것: 처음 상태(적용 조건이 없으면 펼침, 있으면 접힘), 버튼 글자 「접기」/「펼치기」, PC도 접힌다.
  describe('조건 검색 접기 (모든 폭)', () => {
    const toggle = (wrapper) =>
      wrapper.findAll('button[aria-controls]').find((el) => ['접기', '펼치기'].includes(el.text()))

    it('[7] 적용한 조건이 없으면 처음에 펼쳐 있고 버튼은 「접기」, aria-expanded=true·aria-controls가 칸 묶음을 가리킨다', async () => {
      const wrapper = await mountAt(PC)

      expect(toggle(wrapper).text()).toBe('접기')
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('true')
      expect(wrapper.find('input#filter-agency').isVisible()).toBe(true)
      const controls = toggle(wrapper).attributes('aria-controls')
      expect(
        wrapper.find(`#${controls}`).element.contains(input(wrapper, 'filter-agency').element),
      ).toBe(true)
    })

    it.each([[MOBILE], [PC]])(
      '[7] 폭 %i에서 적용한 조건이 있으면 처음에 접혀 있고 버튼은 「펼치기」다',
      async (width) => {
        const wrapper = await mountAt(width, { filter: APPLIED })

        expect(toggle(wrapper).text()).toBe('펼치기')
        expect(toggle(wrapper).attributes('aria-expanded')).toBe('false')
        expect(wrapper.find('input#filter-agency').isVisible()).toBe(false)
        expect(button(wrapper, '적용').isVisible()).toBe(false)
      },
    )

    it('[7] 「접기」를 누르면 접히고(false) 「펼치기」를 누르면 다시 펼쳐진다', async () => {
      const wrapper = await mountAt(MOBILE)

      await toggle(wrapper).trigger('click')
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('false')
      expect(wrapper.find('input#filter-agency').isVisible()).toBe(false)

      await toggle(wrapper).trigger('click')
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('true')
      expect(wrapper.find('input#filter-agency').isVisible()).toBe(true)
    })

    it('[7] 제목 h2 「상세 검색」은 하나이고 버튼은 그 밖에 있다', async () => {
      const wrapper = await mountAt(MOBILE)

      const headings = wrapper.findAll('h2')
      expect(headings).toHaveLength(1)
      expect(headings[0].text()).toBe('상세 검색')
      expect(headings[0].element.contains(toggle(wrapper).element)).toBe(false)
    })

    // FR-BID-02.24: 「적용」 · 「초기화」를 눌러도 접지 않고 「접기」만 접는다 (적용 성공 · 초기화 뒤 접힘 → 펼친 채로 고침)
    it.each([[MOBILE], [PC]])('[7] 폭 %i에서 적용이 성공해도 펼친 채로 있다', async (width) => {
      const wrapper = await mountAt(width)
      await input(wrapper, 'filter-agency').setValue('행정안전부')

      await button(wrapper, '적용').trigger('click')

      expect(wrapper.emitted('apply')).toHaveLength(1)
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('true')
      expect(wrapper.find('input#filter-agency').isVisible()).toBe(true)
    })

    it('[7] 초기화 뒤에도 펼친 채로 있다', async () => {
      const wrapper = await mountAt(MOBILE)

      await button(wrapper, '초기화').trigger('click')

      expect(wrapper.emitted('apply')).toHaveLength(1)
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('true')
      expect(wrapper.find('input#filter-agency').isVisible()).toBe(true)
    })

    it('[7] 적용 뒤 부모가 새 필터를 내려 줘도 펼친 채이고, 「접기」를 눌러야 접혀 칩이 보인다', async () => {
      const wrapper = await mountAt(PC)
      await input(wrapper, 'filter-agency').setValue('행정안전부')
      await button(wrapper, '적용').trigger('click')

      await wrapper.setProps({ filter: { agency: '행정안전부' } })
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('true')
      expect(wrapper.find('[data-testid="filter-chips"]').exists()).toBe(false)

      await toggle(wrapper).trigger('click')
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('false')
      expect(wrapper.find('[data-testid="filter-chips"]').text()).toContain('수요기관: 행정안전부')
    })

    it('[7] 오류로 적용이 막히면 펼친 채로 있다', async () => {
      const wrapper = await mountAt(MOBILE)
      await input(wrapper, 'filter-min-price').setValue('abc')

      await button(wrapper, '적용').trigger('click')

      expect(wrapper.emitted('apply')).toBeUndefined()
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('true')
      expect(wrapper.find('input#filter-agency').isVisible()).toBe(true)
    })
  })

  // FR-BID-02.24 [1]: 체크 칸은 누르면 바로 apply. 값은 지금 적용한 필터에 그 칸만 바꾼 것이고, 적용 안 한 칸 글자는 보내지도 지우지도 않는다.
  describe('체크 칸 바로 적용 (FR-BID-02.24)', () => {
    it.each([
      ['제안서로 평가하는 공고만', negotiation, { negotiation: true, includeClosed: false }],
      ['마감 지난 공고 포함', includeClosed, { negotiation: false, includeClosed: true }],
    ])('[1] 「%s」를 누르면 apply가 바로 한 번 올라온다', async (_, checkbox, toggles) => {
      const wrapper = await mountAt(PC)

      await checkbox(wrapper).setValue(true)

      expect(wrapper.emitted('apply')).toStrictEqual([[toggles]])
    })

    it('[1] 적용한 조건은 그대로 담고, 적용하지 않은 칸 글자는 보내지 않는다', async () => {
      const wrapper = await mountAt(PC, { filter: { agency: '조달청', includeClosed: true } })
      await input(wrapper, 'filter-agency').setValue('행정안전부')
      await input(wrapper, 'filter-min-price').setValue('1000')

      await negotiation(wrapper).setValue(true)

      expect(wrapper.emitted('apply')).toStrictEqual([
        [{ agency: '조달청', negotiation: true, includeClosed: true }],
      ])
    })

    it('[1] 부모가 체크 칸만 바뀐 필터를 내려 줘도 적용하지 않은 칸 글자는 지워지지 않는다', async () => {
      const wrapper = await mountAt(PC, { filter: { agency: '조달청' } })
      await input(wrapper, 'filter-agency').setValue('행정안전부')
      await input(wrapper, 'filter-min-price').setValue('1000')
      await includeClosed(wrapper).setValue(true)

      await wrapper.setProps({ filter: { agency: '조달청', includeClosed: true } })

      expect(input(wrapper, 'filter-agency').element.value).toBe('행정안전부')
      expect(input(wrapper, 'filter-min-price').element.value).toBe('1,000')
      expect(includeClosed(wrapper).element.checked).toBe(true)
    })

    it('[1] 체크 칸을 끄면 false로 바로 올라온다', async () => {
      const wrapper = await mountAt(PC, { filter: { negotiation: true } })

      await negotiation(wrapper).setValue(false)

      expect(wrapper.emitted('apply')).toStrictEqual([
        [{ negotiation: false, includeClosed: false }],
      ])
    })

    it('[1] 다른 칸에 오류가 있어도 체크 칸은 적용한 값으로 바로 올라온다', async () => {
      const wrapper = await mountAt(PC)
      await input(wrapper, 'filter-min-price').setValue('abc')

      await includeClosed(wrapper).setValue(true)

      expect(wrapper.emitted('apply')).toStrictEqual([
        [{ negotiation: false, includeClosed: true }],
      ])
      expect(input(wrapper, 'filter-min-price').element.value).toBe('abc')
    })

    it('[2] 체크 칸을 눌러도 조건 칸은 접히지 않는다', async () => {
      const wrapper = await mountAt(MOBILE)

      await negotiation(wrapper).setValue(true)

      expect(wrapper.find('input#filter-agency').isVisible()).toBe(true)
    })
  })

  // FR-BID-02.22 [3]: 접혀 있을 때 적용한 조건 칩, ×는 그 조건만 뺀 필터를 apply로 올린다
  describe('적용한 조건 칩 (FR-BID-02.22)', () => {
    const chips = (wrapper) => wrapper.find('[data-testid="filter-chips"]')
    const chipTexts = (wrapper) =>
      chips(wrapper)
        .findAll('.ui-chip')
        .map((el) => el.text().replace('×', '').trim())
    const removeButton = (wrapper, label) => wrapper.find(`button[aria-label="${label} 조건 빼기"]`)

    it('[3] 접혀 있으면 적용한 조건이 분류 · 수요기관 · 금액 · 마감일 · 토글 순 칩으로 보인다', async () => {
      const wrapper = await mountAt(PC, {
        filter: { ...APPLIED, negotiation: true, includeClosed: true },
      })

      expect(chipTexts(wrapper)).toEqual([
        '분류: 정보통신',
        '수요기관: 조달청',
        '금액: 1,000원 ~ 5,000원',
        '마감일: 12/03 ~ 12/10',
        '제안서로 평가하는 공고만',
        '마감 지난 공고 포함',
      ])
    })

    it('[3] 펼쳐 있으면 칩 줄이 없다', async () => {
      const wrapper = await mountAt(PC)

      expect(chips(wrapper).exists()).toBe(false)
    })

    it('[3] 수요기관 칩의 ×를 누르면 수요기관만 뺀 필터로 apply가 한 번 올라온다', async () => {
      const wrapper = await mountAt(PC, { filter: APPLIED })

      await removeButton(wrapper, '수요기관: 조달청').trigger('click')

      expect(wrapper.emitted('apply')).toStrictEqual([
        [
          {
            minPrice: 1000,
            maxPrice: 5000,
            closeFrom: '2026-12-03',
            closeTo: '2026-12-10',
            category: '정보통신',
            negotiation: false,
            includeClosed: false,
          },
        ],
      ])
    })

    it('[3] 금액 칩의 ×는 최소 · 최대를 함께 빼고, 협상 칩의 ×는 negotiation을 false로 올린다', async () => {
      const wrapper = await mountAt(PC, { filter: { minPrice: 1000, negotiation: true } })

      await removeButton(wrapper, '금액: 1,000원 ~').trigger('click')
      await removeButton(wrapper, '제안서로 평가하는 공고만').trigger('click')

      expect(wrapper.emitted('apply')).toStrictEqual([
        [{ negotiation: true, includeClosed: false }],
        [{ minPrice: 1000, negotiation: false, includeClosed: false }],
      ])
    })
  })
})

// FR-BID-02.21 분류 선택지: 대분류 제목 줄(고를 수 없음)과 「이름 (건수)」 선택지를 받아도 값은 이름 문자열
// 02.12 [4]의 이름 문자열 배열 테스트는 그대로 둔다.
const CATEGORY_ITEMS = [
  { type: 'subheader', title: '용역' },
  { title: 'SW 및 시스템 개발 (2)', value: 'SW 및 시스템 개발' },
  { title: '교육서비스 (1)', value: '교육서비스' },
  { type: 'subheader', title: '기타' },
  { title: '임대 (0)', value: '임대' },
]

async function openCategoryMenu(wrapper) {
  await select(wrapper).find('.v-field').trigger('mousedown')
  await new Promise((resolve) => setTimeout(resolve, 50))
}
const menuTexts = (selector) =>
  [...document.body.querySelectorAll(selector)].map((el) => el.textContent.trim())

describe('SearchFilterPanel (FR-BID-02.21)', () => {
  it('[7] 분류 목록을 열면 제목 줄 「용역」·「기타」가 보이지만 고를 수 없고, 「SW 및 시스템 개발 (2)」가 보인다', async () => {
    const wrapper = mountPanel({ categories: CATEGORY_ITEMS })

    await openCategoryMenu(wrapper)

    expect(menuTexts('.v-list-subheader')).toStrictEqual(['용역', '기타'])
    expect(menuTexts('.v-list-item')).toContain('SW 및 시스템 개발 (2)')
    // 제목 줄은 고르는 칸(list-item)이 아니다
    expect(menuTexts('.v-list-item')).not.toContain('용역')
    expect(menuTexts('.v-list-item')).not.toContain('기타')
    // 제목 줄을 눌러도 값이 바뀌지 않는다
    document.body.querySelector('.v-list-subheader').click()
    await new Promise((resolve) => setTimeout(resolve, 50))
    expect(wrapper.vm.values).toStrictEqual({})
  })

  it('[9] 분류 목록은 묶음 제목을 꾸미는 class 안에 그려진다 (FR-BID-02.26 1번)', async () => {
    const wrapper = mountPanel({ categories: CATEGORY_ITEMS })

    await openCategoryMenu(wrapper)

    expect(menuTexts('.ui-category-menu .v-list-subheader')).toStrictEqual(['용역', '기타'])
  })

  it('[8] 「SW 및 시스템 개발 (2)」를 고르고 「적용」하면 값은 이름만이고, 칸에도 「(2)」 없이 이름만 보인다', async () => {
    const wrapper = mountPanel({ categories: CATEGORY_ITEMS })
    await openCategoryMenu(wrapper)
    const target = [...document.body.querySelectorAll('.v-list-item')].find(
      (el) => el.textContent.trim() === 'SW 및 시스템 개발 (2)',
    )
    expect(target, '「SW 및 시스템 개발 (2)」 선택지가 있어야 한다').toBeDefined()
    target.click()
    await new Promise((resolve) => setTimeout(resolve, 50))

    await button(wrapper, '적용').trigger('click')

    expect(wrapper.emitted('apply')).toHaveLength(1)
    expect(wrapper.emitted('apply')[0][0]).toMatchObject({ category: 'SW 및 시스템 개발' })
    const shown = wrapper.find('.v-autocomplete__selection').text()
    expect(shown).toBe('SW 및 시스템 개발')
    expect(shown).not.toContain('(2)')
  })
})

describe('SearchFilterPanel 배치 (#978)', () => {
  // FR-BID-02.23 (디자인 시안 v2 377:4160): 「마감 지난 공고 포함」이 스위치에서 체크 칸으로 바뀌어 고침.
  // 예전 확인(#978 스위치가 체크박스 글자와 겹치지 않게 왼쪽 여백)은 스위치가 없어져 「두 칸 모두 체크 칸」 확인으로 바꾼다. 값 · 적용 동작 테스트는 그대로다.
  it('「제안서로 평가하는 공고만」과 「마감 지난 공고 포함」은 둘 다 토글 칩(안에 체크박스)이다', () => {
    const wrapper = mountPanel()

    const closed = wrapper.find('#filter-include-closed').element
    expect(closed.getAttribute('type')).toBe('checkbox')
    expect(closed.closest('.ui-toggle-chip')).not.toBeNull()
    expect(wrapper.find('.v-switch').exists()).toBe(false)
    expect(wrapper.findAll('.ui-toggle-chip input[type="checkbox"]')).toHaveLength(2)
  })
})

describe('SearchFilterPanel 분류 글자 찾기 (FR-BID-01.66 1번)', () => {
  const type = async (wrapper, text) => {
    await input(wrapper, 'filter-category').setValue(text)
    await new Promise((resolve) => setTimeout(resolve, 50))
  }

  it('친 글자가 이름에 든 분류만 남기고 빈 대분류 제목은 숨기며, 건수 숫자로는 찾지 않는다', async () => {
    const wrapper = mountPanel({ categories: CATEGORY_ITEMS })
    await openCategoryMenu(wrapper)

    await type(wrapper, 'sw')
    expect(menuTexts('.ui-category-menu .v-list-item')).toStrictEqual(['SW 및 시스템 개발 (2)'])
    expect(menuTexts('.ui-category-menu .v-list-subheader')).toStrictEqual(['용역'])

    await type(wrapper, '2')
    expect(menuTexts('.ui-category-menu .v-list-item')).not.toContain('SW 및 시스템 개발 (2)')
  })

  it('[2차-6] 입력칸 Tab은 아래 줄로 가고, 「선택 지우기」는 목록을 연 채 비우며 「닫기」는 목록을 닫는다', async () => {
    const wrapper = mountPanel({
      categories: CATEGORY_ITEMS,
      filter: { category: '교육서비스' },
    })
    const footerButtons = () => [
      ...document.body.querySelectorAll('.ui-category-menu__footer button'),
    ]
    const press = async (label) => {
      footerButtons()
        .find((el) => el.textContent.trim() === label)
        .click()
      await new Promise((resolve) => setTimeout(resolve, 50))
    }
    const field = input(wrapper, 'filter-category')
    // 고른 분류가 있으면 패널이 접혀 시작하므로 먼저 편다
    await wrapper.find('.filter-panel__toggle').trigger('click')
    await openCategoryMenu(wrapper)

    await field.trigger('keydown', { key: 'Tab' })
    expect(footerButtons().map((el) => el.textContent.trim())).toStrictEqual([
      '선택 지우기',
      '닫기',
    ])

    expect(document.activeElement).toBe(footerButtons()[0])
    expect(footerButtons().map((el) => el.type)).toStrictEqual(['button', 'button'])

    await press('선택 지우기')
    expect(wrapper.vm.values.category).toBeUndefined()
    expect(document.activeElement).toBe(field.element)
    expect(select(wrapper).props('menu')).toBe(true)

    await press('닫기')
    expect(select(wrapper).props('menu')).toBe(false)
    expect(document.activeElement).toBe(field.element)
  })

  it('맞는 분류가 없으면 「맞는 분류가 없습니다」를 보인다', async () => {
    const wrapper = mountPanel({ categories: CATEGORY_ITEMS })
    await openCategoryMenu(wrapper)

    await type(wrapper, '없는 분류')

    expect(document.body.querySelector('.ui-category-menu').textContent).toContain(
      '맞는 분류가 없습니다',
    )
    // 2차-6: 결과가 없어도 아래 줄이 있고, 친 글자만 있어도 「선택 지우기」가 보인다
    expect(document.body.querySelector('.ui-category-menu__footer').textContent).toMatch(
      /선택 지우기\s*닫기/,
    )
  })
})

describe('SearchFilterPanel 문구 자리 · 못 쓰는 칸 (FR-BID-01.72)', () => {
  const head = (wrapper) => wrapper.find('.filter-panel__head')
  const chipRow = (wrapper) => wrapper.find('[data-testid="filter-chips"]')
  const NONE = '적용한 조건이 없습니다'

  it('접혀 있고 조건이 없으면 문구가 머리 줄에 있고 칩 줄이 없다. 조건이 있으면 칩 줄이 있고 문구가 없다', async () => {
    const wrapper = mountPanel()
    expect(wrapper.text()).not.toContain(NONE) // 펼친 동안에는 없다

    await wrapper.find('.filter-panel__toggle').trigger('click')
    expect(head(wrapper).find('.filter-panel__heading .filter-panel__none').text()).toBe(NONE)
    expect(head(wrapper).find('h2').text()).toBe('상세 검색')
    expect(head(wrapper).classes()).toContain('filter-panel__head--none')
    expect(chipRow(wrapper).exists()).toBe(false)

    await wrapper.setProps({ filter: { agency: '조달청' } })
    expect(chipRow(wrapper).text()).toContain('수요기관: 조달청')
    expect(wrapper.text()).not.toContain(NONE)
    expect(head(wrapper).classes()).not.toContain('filter-panel__head--none')
  })

  it('못 쓰는 모양 클래스는 preSpec일 때만 분류 칸 · 협상 칩 · 분류 이름표에 붙는다', async () => {
    const wrapper = mountPanel()
    const off = () =>
      ['filter-panel__category--off', 'filter-panel__off-chip', 'filter-panel__label--off'].map(
        (name) => wrapper.findAll(`.${name}`).length,
      )
    expect(off()).toEqual([0, 0, 0])

    await wrapper.setProps({ preSpec: true })
    expect(off()).toEqual([1, 1, 1])

    await wrapper.setProps({ preSpec: false })
    expect(off()).toEqual([0, 0, 0])
  })
})

describe('SearchFilterPanel 휴대폰 폭 (FR-BID-01.73)', () => {
  it('「초기화」와 「적용」은 한 묶음 안에 이 순서로 있다', () => {
    const buttons = mountPanel().findAll('.filter-panel__buttons button')
    expect(buttons.map((button) => button.text())).toEqual(['초기화', '적용'])
  })

  it('폭 600 미만에서 접힌 문구는 「적용한 조건 없음」이다', async () => {
    const wrapper = await mountAt(599)
    await wrapper.find('.filter-panel__toggle').trigger('click')
    expect(wrapper.find('.filter-panel__none').text()).toBe('적용한 조건 없음')
  })
})
