import { afterEach, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import SearchFilterPanel from '@/components/SearchFilterPanel.vue'

// FR-BID-02.12 필터 패널: 입력 칸·칸별 검증 (체크리스트 1~9)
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

  it('[1] 협상 체크박스·마감 지난 공고 스위치가 있고 기본은 꺼짐이다', async () => {
    const wrapper = await mountAt(PC)

    expect(wrapper.find('label[for="filter-negotiation"]').text()).toBe('협상에 의한 계약만')
    expect(wrapper.find('label[for="filter-include-closed"]').text()).toBe('마감 지난 공고 포함')
    expect(wrapper.findComponent({ name: 'VCheckbox' }).exists()).toBe(true)
    expect(wrapper.findComponent({ name: 'VSwitch' }).exists()).toBe(true)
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

  it('[2] 칸을 입력하고 토글을 눌러도 apply가 없다', async () => {
    const wrapper = await mountAt(PC)

    await input(wrapper, 'filter-agency').setValue('행정안전부')
    await input(wrapper, 'filter-min-price').setValue('1000')
    await negotiation(wrapper).setValue(true)
    await includeClosed(wrapper).setValue(true)

    expect(negotiation(wrapper).element.checked).toBe(true)
    expect(includeClosed(wrapper).element.checked).toBe(true)
    expect(wrapper.emitted('apply')).toBeUndefined()
  })

  it('[3] 「적용」을 누르면 칸·토글 값을 담아 apply가 정확히 한 번, 검색어·정렬·쪽 없이 올라온다', async () => {
    const wrapper = await mountAt(PC)
    await input(wrapper, 'filter-agency').setValue('행정안전부')
    await input(wrapper, 'filter-min-price').setValue('1000')
    select(wrapper).vm.$emit('update:modelValue', 'SW 및 시스템 개발')
    await includeClosed(wrapper).setValue(true)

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

  it('[3] 협상 토글을 켜면 negotiation이 true, 칸이 모두 비어도 두 토글은 늘 들어간다', async () => {
    const wrapper = await mountAt(PC)
    await negotiation(wrapper).setValue(true)

    await button(wrapper, '적용').trigger('click')

    expect(wrapper.emitted('apply')[0]).toStrictEqual([{ negotiation: true, includeClosed: false }])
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
    expect(wrapper.text()).not.toContain('숫자만 입력해 주세요')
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

  describe('접기 (md 미만)', () => {
    const toggle = (wrapper) => button(wrapper, '필터')

    it('[7] 처음에는 접혀 칸이 안 보이고 「필터」 버튼이 aria-expanded=false·aria-controls를 가진다', async () => {
      const wrapper = await mountAt(MOBILE)

      expect(wrapper.find('input#filter-agency').isVisible()).toBe(false)
      expect(button(wrapper, '적용').isVisible()).toBe(false)
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('false')
      const controls = toggle(wrapper).attributes('aria-controls')
      expect(wrapper.find(`#${controls}`).exists()).toBe(true)
      expect(
        wrapper.find(`#${controls}`).element.contains(input(wrapper, 'filter-agency').element),
      ).toBe(true)
    })

    it('[7] 좁은 화면에서도 제목 h2 「필터」가 있고, 그 안에 「필터」 버튼이 있다', async () => {
      const wrapper = await mountAt(MOBILE)

      const headings = wrapper.findAll('h2')
      expect(headings).toHaveLength(1)
      expect(headings[0].text()).toBe('필터')
      expect(headings[0].element.contains(toggle(wrapper).element)).toBe(true)
    })

    it('[7] 「필터」를 누르면 펼쳐지고(true) 다시 누르면 접힌다', async () => {
      const wrapper = await mountAt(MOBILE)

      await toggle(wrapper).trigger('click')
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('true')
      expect(wrapper.find('input#filter-agency').isVisible()).toBe(true)

      await toggle(wrapper).trigger('click')
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('false')
      expect(wrapper.find('input#filter-agency').isVisible()).toBe(false)
    })

    it('[7] 적용이 성공하면 접힌다', async () => {
      const wrapper = await mountAt(MOBILE)
      await toggle(wrapper).trigger('click')
      await input(wrapper, 'filter-agency').setValue('행정안전부')

      await button(wrapper, '적용').trigger('click')

      expect(wrapper.emitted('apply')).toHaveLength(1)
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('false')
      expect(wrapper.find('input#filter-agency').isVisible()).toBe(false)
    })

    it('[7] 초기화 뒤에도 접힌다', async () => {
      const wrapper = await mountAt(MOBILE)
      await toggle(wrapper).trigger('click')

      await button(wrapper, '초기화').trigger('click')

      expect(wrapper.emitted('apply')).toHaveLength(1)
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('false')
      expect(wrapper.find('input#filter-agency').isVisible()).toBe(false)
    })

    it('[7] 오류로 적용이 막히면 펼친 채로 있다', async () => {
      const wrapper = await mountAt(MOBILE)
      await toggle(wrapper).trigger('click')
      await input(wrapper, 'filter-min-price').setValue('abc')

      await button(wrapper, '적용').trigger('click')

      expect(wrapper.emitted('apply')).toBeUndefined()
      expect(toggle(wrapper).attributes('aria-expanded')).toBe('true')
      expect(wrapper.find('input#filter-agency').isVisible()).toBe(true)
    })
  })

  it('[8] PC(md 이상)는 「필터」 버튼 없이 늘 펼쳐 있다', async () => {
    const wrapper = await mountAt(PC)

    expect(wrapper.find('button[aria-expanded]').exists()).toBe(false)
    expect(wrapper.find('button[aria-controls]').exists()).toBe(false)
    expect(wrapper.find('input#filter-agency').isVisible()).toBe(true)
    expect(button(wrapper, '적용').isVisible()).toBe(true)
    expect(button(wrapper, '초기화').isVisible()).toBe(true)
    expect(button(wrapper, '필터')).toBeUndefined()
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
    const shown = wrapper.find('.v-select__selection').text()
    expect(shown).toBe('SW 및 시스템 개발')
    expect(shown).not.toContain('(2)')
  })
})
