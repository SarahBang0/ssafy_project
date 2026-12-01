import { afterEach, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import SearchFilterPanel from '@/components/SearchFilterPanel.vue'

// FR-BID-02.12 필터 패널: 입력 칸·칸별 검증 (체크리스트 1~9)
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
const select = (wrapper) => wrapper.findComponent({ name: 'VSelect' })

describe('SearchFilterPanel (FR-BID-02.12)', () => {
  it('[1] filter 값이 칸의 처음 값이다 (예산은 쉼표 없이 글자로)', () => {
    const wrapper = mountPanel({ filter: APPLIED })

    expect(fieldValues(wrapper)).toStrictEqual({
      agency: '조달청',
      minPrice: '1000',
      maxPrice: '5000',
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
      minPrice: '2000000',
      maxPrice: '',
      closeFrom: '',
    })
    expect(select(wrapper).props('modelValue')).toBeNull()
  })

  it('[2] 칸을 바꿔도 패널이 올리는 이벤트가 없다', async () => {
    const wrapper = mountPanel({ filter: APPLIED })

    await input(wrapper, 'filter-agency').setValue('행정안전부')
    await input(wrapper, 'filter-min-price').setValue('abc')
    await input(wrapper, 'filter-close-to').setValue('2026-12-01')
    select(wrapper).vm.$emit('update:modelValue', '건설')
    await wrapper.vm.$nextTick()

    // 패널 자신이 올린 이벤트만 센다 (자식 컴포넌트 이벤트는 따로 기록된다)
    const own = Object.keys(wrapper.emitted()).filter(
      (name) => !['input', 'change', 'focus', 'blur', 'click'].includes(name),
    )
    expect(own).toStrictEqual([])
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  it('[3] 칸: 제목 「필터」와 칸 이름 4개, 자리 표시, 수요기관 maxlength 100, 마감일 type=date', () => {
    const wrapper = mountPanel()
    const text = wrapper.text()

    for (const name of ['필터', '수요기관', '예산 범위 (원)', '마감일', '공공조달분류']) {
      expect(text).toContain(name)
    }
    expect(wrapper.find('h2').text()).toBe('필터')
    expect(input(wrapper, 'filter-agency').attributes('placeholder')).toBe('기관 이름')
    expect(input(wrapper, 'filter-agency').attributes('maxlength')).toBe('100')
    expect(input(wrapper, 'filter-min-price').attributes('placeholder')).toBe('최소')
    expect(input(wrapper, 'filter-max-price').attributes('placeholder')).toBe('최대')
    expect(input(wrapper, 'filter-close-from').attributes('type')).toBe('date')
    expect(input(wrapper, 'filter-close-to').attributes('type')).toBe('date')
    // 마감일 두 칸은 위아래로 쌓고 접두어로 시작·끝을 보인다 (「~」 없음)
    const prefixes = wrapper.findAll('.v-text-field__prefix').map((el) => el.text())
    expect(prefixes).toStrictEqual(['시작', '끝'])
    expect(wrapper.text()).not.toContain('마감일~')
    expect(input(wrapper, 'filter-category').attributes('placeholder')).toBe('중분류 선택')
  })

  it('[3] 이번 범위 밖(적용·초기화·토글)은 만들지 않는다', () => {
    const wrapper = mountPanel()

    expect(wrapper.find('button').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('적용')
    expect(wrapper.text()).not.toContain('초기화')
  })

  it('[3] 수요기관 칸은 앞뒤 공백을 지운 값을 expose한다', async () => {
    const wrapper = mountPanel()

    await input(wrapper, 'filter-agency').setValue('  행정안전부 ')

    expect(wrapper.vm.values).toStrictEqual({ agency: '행정안전부' })
  })

  it('[4] 분류: 선택지는 두 이름이고 비울 수 있다 (clearable)', async () => {
    const wrapper = mountPanel()
    const vselect = select(wrapper)

    expect(vselect.props('items')).toStrictEqual(CATEGORIES)
    expect(vselect.props('clearable')).toBe(true)

    // 선택 목록을 열어 두 이름이 보이는지 확인한다 (메뉴는 body로 옮겨 그려진다)
    await vselect.find('.v-field').trigger('mousedown')
    await new Promise((resolve) => setTimeout(resolve, 50))
    const items = [...document.body.querySelectorAll('.v-list-item')].map((el) =>
      el.textContent.trim(),
    )
    expect(items).toStrictEqual(CATEGORIES)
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
    expect(wrapper.text()).not.toContain('숫자만 입력해 주세요')
    expect(wrapper.vm.canApply).toBe(true)
  })

  it.each([['abc'], ['-1'], ['1.5']])(
    '[6] 최소 예산 %j → 최소 칸 아래에 「숫자만 입력해 주세요」',
    async (value) => {
      const wrapper = mountPanel()

      await input(wrapper, 'filter-min-price').setValue(value)

      const messages = wrapper.findAll('.v-input')[1].find('.v-messages').text()
      expect(messages).toBe('숫자만 입력해 주세요')
      expect(wrapper.findAll('.v-input')[2].find('.v-messages__message').exists()).toBe(false)
    },
  )

  it.each([['abc'], ['-1'], ['1.5']])(
    '[6] 최대 예산 %j → 최대 칸 아래에 「숫자만 입력해 주세요」',
    async (value) => {
      const wrapper = mountPanel()

      await input(wrapper, 'filter-max-price').setValue(value)

      expect(wrapper.findAll('.v-input')[2].find('.v-messages').text()).toBe('숫자만 입력해 주세요')
      expect(wrapper.findAll('.v-input')[1].find('.v-messages__message').exists()).toBe(false)
    },
  )

  it('[7] 최소 5000 > 최대 1000 → 예산 칸 아래 「최소 금액이 최대 금액보다 커요」, 같은 값이면 없다', async () => {
    const wrapper = mountPanel()
    await input(wrapper, 'filter-min-price').setValue('5000')
    await input(wrapper, 'filter-max-price').setValue('1000')

    const error = wrapper.find('.filter-price-error')
    expect(error.text()).toBe('최소 금액이 최대 금액보다 커요')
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

  it('[8] 시작 2026-12-10 > 끝 2026-12-03 → 마감일 칸 아래 「시작일이 종료일보다 늦어요」, 같은 날이면 없다', async () => {
    const wrapper = mountPanel()
    await input(wrapper, 'filter-close-from').setValue('2026-12-10')
    await input(wrapper, 'filter-close-to').setValue('2026-12-03')

    const error = wrapper.find('.filter-date-error')
    expect(error.text()).toBe('시작일이 종료일보다 늦어요')
    expect(
      wrapper.find('#filter-close-to').element.compareDocumentPosition(error.element) &
        Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
    expect(
      error.element.compareDocumentPosition(wrapper.find('#filter-category').element) &
        Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()

    await input(wrapper, 'filter-close-from').setValue('2026-12-03')
    expect(wrapper.find('.filter-date-error').exists()).toBe(false)
  })

  it('[9] 오류가 있으면 canApply false, 칸을 고쳐 오류가 모두 없어지면 true (expose)', async () => {
    const wrapper = mountPanel()
    expect(wrapper.vm.canApply).toBe(true)

    await input(wrapper, 'filter-min-price').setValue('abc')
    await input(wrapper, 'filter-close-from').setValue('2026-12-10')
    await input(wrapper, 'filter-close-to').setValue('2026-12-03')
    expect(wrapper.vm.canApply).toBe(false)

    await input(wrapper, 'filter-min-price').setValue('1000')
    expect(wrapper.vm.canApply).toBe(false)

    await input(wrapper, 'filter-close-to').setValue('2026-12-10')
    expect(wrapper.vm.canApply).toBe(true)
    expect(wrapper.vm.values).toStrictEqual({
      minPrice: 1000,
      closeFrom: '2026-12-10',
      closeTo: '2026-12-10',
    })
  })
})
