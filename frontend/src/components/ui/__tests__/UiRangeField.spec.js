import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'

import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import { afterEach, describe, expect, it, vi } from 'vitest'

import UiRangeField from '@/components/ui/UiRangeField.vue'
import rangeSource from '@/components/ui/UiRangeField.vue?raw'

// FR-BID-02.27 S1: 한 칸 안 「최소 ~ 최대」 두 입력. 금액은 1,000 단위 쉼표로 보이고 v-model에는 숫자만
const mountRange = (props = {}) =>
  mount(UiRangeField, {
    attachTo: document.body,
    props: { fromLabel: '예산 최소', toLabel: '예산 최대', from: '', to: '', ...props },
  })

describe('UiRangeField (FR-BID-02.27)', () => {
  it('금액은 쉼표를 붙여 보이고 v-model에는 쉼표 없는 숫자를 올린다. 숫자가 아니면 글자 그대로 올린다', async () => {
    const wrapper = mountRange({ from: '1000', to: '' })
    const [min, max] = wrapper.findAll('input')
    expect(min.element.value).toBe('1,000')

    await max.setValue('12345678')
    expect(wrapper.emitted('update:to').at(-1)).toEqual(['12345678'])
    expect(max.element.value).toBe('12,345,678')

    await min.setValue('abc')
    expect(wrapper.emitted('update:from').at(-1)).toEqual(['abc'])
    wrapper.unmount()
  })

  it('칸의 빈 곳(물결)을 누르면 최소 입력으로 가고, 최소 다음 입력은 최대다 (Tab 순서)', async () => {
    const wrapper = mountRange()
    await wrapper.find('.ui-range__sep').trigger('mousedown')
    const inputs = wrapper.findAll('input')
    expect(document.activeElement).toBe(inputs[0].element)
    expect(inputs[0].attributes('aria-label')).toBe('예산 최소')
    expect(inputs[1].attributes('aria-label')).toBe('예산 최대')
    expect(inputs.map((input) => input.attributes('tabindex'))).toEqual([undefined, undefined])
    wrapper.unmount()
  })
})

// jsdom에는 visualViewport가 없다. 달력(메뉴)을 열 때 Vuetify가 읽으므로 빈 구현으로 채운다 (SearchFilterPanel.spec.js와 같다)
globalThis.visualViewport ??= {
  width: 1024,
  height: 768,
  offsetLeft: 0,
  offsetTop: 0,
  scale: 1,
  addEventListener() {},
  removeEventListener() {},
}

// FR-BID-02.33: 날짜 칸은 브라우저 달력(type=date) 대신 읽기 전용 글자 칸 + 사이트 모양 달력(v-date-picker, 칸마다 하나).
// 이전 테스트 「두 입력 모두 type=date이고 setValue로 값을 올린다」는 바뀐 요구사항(type=text readonly, 값은 달력에서 고름)에 맞춰 아래로 바꿨다.
// 달력은 body로 옮겨 그려지므로 document에서 찾는다. jsdom은 닫는 애니메이션을 끝내지 못해 닫힌 달력 글자가 남으므로, 열려 있는 것(.v-overlay--active)만 본다.
const mountDate = (props = {}) =>
  mount(UiRangeField, {
    attachTo: document.body,
    props: {
      type: 'date',
      fromLabel: '마감일 시작',
      toLabel: '마감일 끝',
      from: '',
      to: '',
      ...props,
    },
  })
const picker = () => document.body.querySelector('.v-overlay--active .v-date-picker')
const dayButton = (iso) =>
  document.body.querySelector(`.v-overlay--active [data-v-date="${iso}"] button`)
const flush = async () => {
  await nextTick()
  await new Promise((resolve) => setTimeout(resolve, 0))
  await nextTick()
}

describe('UiRangeField 날짜 달력 (FR-BID-02.33)', () => {
  it('날짜 칸은 type=text 읽기 전용이고 값은 YYYY-MM-DD 글자, 처음엔 달력이 없다', async () => {
    const wrapper = mountDate({ from: '2026-12-03', fromPlaceholder: '시작일' })
    const [from, to] = wrapper.findAll('input')
    expect(wrapper.findAll('input[type="date"]')).toHaveLength(0)
    expect([from.attributes('type'), to.attributes('type')]).toEqual(['text', 'text'])
    expect(from.attributes('readonly')).toBeDefined()
    expect(from.element.value).toBe('2026-12-03')
    expect(from.attributes('placeholder')).toBe('시작일')
    await flush()
    expect(picker()).toBeNull()
    wrapper.unmount()
  })

  it('칸을 누르면 한국어 달력이 뜨고, 고른 날은 YYYY-MM-DD로 올라가며 달력이 닫히고 초점이 칸으로 돌아온다', async () => {
    const wrapper = mountDate({ from: '2026-12-10', to: '2026-12-10' })
    const [from, to] = wrapper.findAll('input')
    await to.trigger('click')
    await flush()
    expect(document.body.querySelectorAll('.v-overlay--active .v-date-picker')).toHaveLength(1)
    expect(picker().textContent).toContain('2026년 12월')
    expect(picker().textContent).toMatch(/일\s*월\s*화\s*수\s*목\s*금\s*토/)
    // 머리(「날짜 선택」)는 감춘다
    expect(picker().querySelector('.v-date-picker-header')).toBeNull()

    dayButton('2026-12-03').click()
    await flush()
    expect(wrapper.emitted('update:to').at(-1)).toEqual(['2026-12-03'])
    expect(wrapper.emitted('update:from')).toBeUndefined()
    expect(picker()).toBeNull()
    expect(document.activeElement).toBe(to.element)
    expect(from.element).not.toBe(document.activeElement)
    wrapper.unmount()
  })

  it('고른 날이 기기 시간대 때문에 하루 밀리지 않는다 (월 말 · 해 말)', async () => {
    const wrapper = mountDate({ from: '2026-12-31' })
    await wrapper.findAll('input')[0].trigger('click')
    await flush()
    dayButton('2026-12-01').click()
    await flush()
    expect(wrapper.emitted('update:from').at(-1)).toEqual(['2026-12-01'])

    await wrapper.findAll('input')[0].trigger('click')
    await flush()
    dayButton('2026-12-31').click()
    await flush()
    expect(wrapper.emitted('update:from').at(-1)).toEqual(['2026-12-31'])
    wrapper.unmount()
  })

  it('Enter · Space로도 열리고, 「지우기」는 그 칸만 비우고 닫는다', async () => {
    const wrapper = mountDate({ from: '2026-12-03', to: '2026-12-10' })
    const [from] = wrapper.findAll('input')
    await from.trigger('keydown', { key: 'Enter' })
    await flush()
    expect(picker()).not.toBeNull()
    // 열린 달력의 고른 날(12-03)이 표시된다
    expect(dayButton('2026-12-03').closest('.v-date-picker-month__day--selected')).not.toBeNull()

    const clear = [
      ...document.body.querySelectorAll('.v-overlay--active .ui-range-picker button'),
    ].find((button) => button.textContent.trim() === '지우기')
    clear.click()
    await flush()
    expect(wrapper.emitted('update:from').at(-1)).toEqual([''])
    expect(wrapper.emitted('update:to')).toBeUndefined()
    expect(picker()).toBeNull()

    await from.trigger('keydown', { key: ' ' })
    await flush()
    expect(picker()).not.toBeNull()
    wrapper.unmount()
  })

  it('Esc로 달력이 닫히고 초점은 칸으로 돌아온다. 값은 바뀌지 않는다', async () => {
    const wrapper = mountDate({ from: '2026-12-03' })
    const [from] = wrapper.findAll('input')
    await from.trigger('click')
    await flush()
    expect(picker()).not.toBeNull()
    document.body.querySelector('.v-overlay--active .v-date-picker button')?.focus()

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
    await flush()
    expect(picker()).toBeNull()
    expect(document.activeElement).toBe(from.element)
    expect(wrapper.emitted('update:from')).toBeUndefined()
    wrapper.unmount()
  })

  it('저장 중(readonly)이면 달력이 열리지 않는다', async () => {
    const wrapper = mountDate({ readonly: true })
    await wrapper.findAll('input')[0].trigger('click')
    await flush()
    expect(picker()).toBeNull()
    wrapper.unmount()
  })
})

// 달력 고친 것 (FR-BID-02.33, PR #1624 변경 요청): 고른 날 원 · 열 때 고른 날(없으면 오늘)로 초점.
// jsdom은 CSS 계산이 약해, 규칙 글자에서 「원」 선택자를 꺼내 달력 버튼이 그 선택자에 걸리는지(matches)로 본다 (실제 둥글기는 크롬 캡처).
// 달력 칸 안 날짜 버튼 규칙은 달력 판 안(.ui-range-picker)의 날짜 버튼만 50%로 둥글게 한다. 다른 아이콘 버튼(.v-btn--icon)은 그대로다.
// 전역 테마 CSS는 ?raw로 읽으면 빈 글자라 파일을 직접 읽는다
const themeSource = readFileSync(resolve(cwd(), 'src/styles/vuetify-theme.css'), 'utf8')
const circleSelector = () => {
  const style = rangeSource.slice(rangeSource.lastIndexOf('<style>'))
  const rule = /([^{}]+)\{[^{}]*border-radius:\s*50%[^{}]*\}/.exec(style)
  return rule?.[1].replace(/\s+/g, ' ').trim()
}
const overlay = () => document.body.querySelector('.v-overlay--active')
const buttonByText = (text) =>
  [...overlay().querySelectorAll('button')].find((button) => button.textContent.trim() === text)

// 크롬은 달력이 자리를 잡기 전(visibility: hidden)에는 초점을 받지 않는다. 달력 안 버튼의 처음 몇 번을 흉내 낸다
function ignoreFocusInPicker(times) {
  const realFocus = HTMLElement.prototype.focus
  const state = { ignored: times }
  vi.spyOn(HTMLElement.prototype, 'focus').mockImplementation(function focus(...args) {
    if (this.closest?.('.ui-range-picker') && state.ignored > 0) {
      state.ignored -= 1
      return
    }
    realFocus.apply(this, args)
  })
  return state
}

describe('달력 고른 날 원 · 열 때 초점 (FR-BID-02.33)', () => {
  afterEach(() => {
    vi.restoreAllMocks()
    vi.useRealTimers()
    document.body.innerHTML = ''
  })

  it('날짜 버튼만 원(50%)이다: 날 · 오늘 버튼은 걸리고 이전/다음 달 · 지우기 버튼은 안 걸린다. 다른 아이콘 버튼 규칙은 그대로다', async () => {
    const selector = circleSelector()
    expect(selector).toContain('.ui-range-picker')

    const wrapper = mountDate({ from: '2026-12-10' })
    await wrapper.findAll('input')[0].trigger('click')
    await flush()
    expect(dayButton('2026-12-10').matches(selector)).toBe(true)
    expect(dayButton('2026-12-03').matches(selector)).toBe(true)
    const controls = [...overlay().querySelectorAll('.v-date-picker-controls button')]
    expect(controls.length).toBeGreaterThan(0)
    for (const button of controls) expect(button.matches(selector)).toBe(false)
    expect(buttonByText('지우기').matches(selector)).toBe(false)

    expect(themeSource).toMatch(
      /\.v-btn--icon,\s*\.v-btn--icon\.v-btn--density-default\s*\{\s*border-radius:\s*var\(--radius-sm\)/,
    )
    wrapper.unmount()
  })

  it('12/10을 고르고 닫았다가 다시 열어도 고른 날 버튼이 원 규칙에 걸린다', async () => {
    const selector = circleSelector()
    expect(selector).toContain('.ui-range-picker')
    const wrapper = mountDate({ from: '2026-12-03' })
    const [from] = wrapper.findAll('input')
    await from.trigger('click')
    await flush()
    dayButton('2026-12-10').click()
    await flush()
    await wrapper.setProps({ from: '2026-12-10' })
    expect(picker()).toBeNull()

    await from.trigger('click')
    await flush()
    const selected = overlay().querySelector('.v-date-picker-month__day--selected button')
    expect(selected).toBe(dayButton('2026-12-10'))
    expect(selected.closest('.ui-range-picker')).not.toBeNull()
    expect(selected.matches(selector)).toBe(true)
    wrapper.unmount()
  })

  it('Enter로 열면 고른 날 버튼으로 초점이 간다. 달력이 아직 안 보여 처음 초점이 안 먹어도 다시 시도해 옮긴다', async () => {
    const wrapper = mountDate({ from: '2026-12-10' })
    const [from] = wrapper.findAll('input')
    from.element.focus()
    const state = ignoreFocusInPicker(2)
    await from.trigger('keydown', { key: 'Enter' })
    await vi.waitFor(() => expect(document.activeElement).toBe(dayButton('2026-12-10')))
    expect(state.ignored).toBe(0)
    wrapper.unmount()
  })

  it('Space로 열 때 고른 날이 없으면 오늘 버튼으로 초점이 간다', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date('2026-12-17T12:00:00Z'))
    const wrapper = mountDate()
    const [from] = wrapper.findAll('input')
    from.element.focus()
    const state = ignoreFocusInPicker(2)
    await from.trigger('keydown', { key: ' ' })
    await vi.waitFor(() => expect(document.activeElement).toBe(dayButton('2026-12-17')))
    expect(document.activeElement.getAttribute('aria-current')).toBe('date')
    expect(state.ignored).toBe(0)
    wrapper.unmount()
  })

  it('마우스로 열면 초점은 칸에 남는다 (키보드로 열 때만 달력으로 옮긴다)', async () => {
    const wrapper = mountDate({ from: '2026-12-10' })
    const [from] = wrapper.findAll('input')
    from.element.focus()
    await from.trigger('click')
    await flush()
    await new Promise((resolve) => setTimeout(resolve, 100))
    expect(picker()).not.toBeNull()
    expect(document.activeElement).toBe(from.element)
    wrapper.unmount()
  })
})

// FR-BID-02.32 1번: 글자는 다른 입력 칸과 같은 --fs-body, 600 미만만 --fs-small (360에서 날짜 두 개 · 큰 금액이 잘려서).
// jsdom은 CSS를 그리지 않아 규칙 글자로 확인한다 (모양은 1920 · 1280 · 360 캡처)
describe('범위 칸 글자 크기 (FR-BID-02.32)', () => {
  it('기본은 --fs-body, 600 미만은 --fs-small', () => {
    const at = rangeSource.indexOf('.ui-range__input {')
    expect(rangeSource.slice(at, rangeSource.indexOf('}', at))).toMatch(
      /font-size:\s*var\(--fs-body\)/,
    )
    const media = rangeSource.indexOf('@media (max-width: 599.98px)')
    expect(media).toBeGreaterThan(-1)
    const inner = rangeSource.slice(media, rangeSource.indexOf('}\n}', media))
    expect(inner).toMatch(/\.ui-range__input\s*\{\s*font-size:\s*var\(--fs-small\)/)
  })
})

// FR-BID-02.33 (12/17 예진 결정 7): 날짜 칸은 누르면 달력(대화상자)이 뜨는 칸이라 읽기 프로그램에 알린다
describe('날짜 칸 aria-haspopup · aria-expanded (FR-BID-02.33)', () => {
  it('날짜 두 칸 모두 aria-haspopup="dialog"가 있고, 처음엔 aria-expanded="false"다', () => {
    const wrapper = mountDate()
    for (const input of wrapper.findAll('input')) {
      expect(input.attributes('aria-haspopup')).toBe('dialog')
      expect(input.attributes('aria-expanded')).toBe('false')
    }
    wrapper.unmount()
  })

  it('그 칸의 달력이 열리면 그 칸만 aria-expanded="true", 닫으면 다시 "false"다', async () => {
    const wrapper = mountDate({ from: '2026-12-03' })
    const [from, to] = wrapper.findAll('input')
    await from.trigger('click')
    await flush()
    expect(from.attributes('aria-expanded')).toBe('true')
    expect(to.attributes('aria-expanded')).toBe('false')
    await from.trigger('click')
    await flush()
    expect(from.attributes('aria-expanded')).toBe('false')
    expect(to.attributes('aria-expanded')).toBe('false')
    wrapper.unmount()
  })

  it('금액(price) 칸에는 aria-haspopup · aria-expanded가 없다', () => {
    const wrapper = mountRange()
    for (const input of wrapper.findAll('input')) {
      expect(input.attributes('aria-haspopup')).toBeUndefined()
      expect(input.attributes('aria-expanded')).toBeUndefined()
    }
    wrapper.unmount()
  })
})

// FR-BID-02.33 (#1624 두 번째 변경 요청): 달력 안에서 Enter로 날짜를 고른다.
// v-menu는 close-on-content-click=false일 때 안쪽 Enter를 preventDefault해, 브라우저가 버튼 click을 만들지 않는다 (Space · 마우스는 됨).
// jsdom은 keydown의 기본 동작(버튼 click)을 만들지 않으므로, 막히지 않았을 때만 click을 대신 보낸다 (브라우저와 같은 순서)
const pressEnter = (el) => {
  const event = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true })
  el.dispatchEvent(event)
  if (!event.defaultPrevented) el.click()
  return event
}

describe('달력 안 Enter로 고르기 (FR-BID-02.33)', () => {
  afterEach(() => {
    vi.useRealTimers()
    document.body.innerHTML = ''
  })

  it('Enter로 열어 초점이 간 오늘 버튼에서 Enter를 누르면 골라지고, 닫히고, 초점이 칸으로 돌아온다', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date('2026-12-17T12:00:00Z'))
    const wrapper = mountDate()
    const [from] = wrapper.findAll('input')
    from.element.focus()
    await from.trigger('keydown', { key: 'Enter' })
    await vi.waitFor(() => expect(document.activeElement).toBe(dayButton('2026-12-17')))

    const event = pressEnter(document.activeElement)
    await flush()
    expect(event.defaultPrevented).toBe(false)
    expect(wrapper.emitted('update:from').at(-1)).toEqual(['2026-12-17'])
    expect(picker()).toBeNull()
    expect(document.activeElement).toBe(from.element)
    wrapper.unmount()
  })

  it('Tab으로 옮긴 다른 날에서 Enter를 누르면 그 날이 골라지고, 닫히고, 초점이 칸으로 돌아온다', async () => {
    const wrapper = mountDate({ from: '2026-12-03', to: '2026-12-10' })
    const [, to] = wrapper.findAll('input')
    to.element.focus()
    await to.trigger('keydown', { key: 'Enter' })
    await vi.waitFor(() => expect(document.activeElement).toBe(dayButton('2026-12-10')))
    // jsdom은 Tab으로 초점을 옮기지 않으므로 Tab이 닿는 다른 날 버튼에 직접 초점을 둔다
    dayButton('2026-12-24').focus()
    expect(document.activeElement).toBe(dayButton('2026-12-24'))

    const event = pressEnter(document.activeElement)
    await flush()
    expect(event.defaultPrevented).toBe(false)
    expect(wrapper.emitted('update:to').at(-1)).toEqual(['2026-12-24'])
    expect(wrapper.emitted('update:from')).toBeUndefined()
    expect(picker()).toBeNull()
    expect(document.activeElement).toBe(to.element)
    wrapper.unmount()
  })

  it('달력 밖(날짜 칸)의 Enter는 그대로 달력을 연다', async () => {
    const wrapper = mountDate()
    const [from] = wrapper.findAll('input')
    await from.trigger('keydown', { key: 'Enter' })
    await flush()
    expect(picker()).not.toBeNull()
    wrapper.unmount()
  })
})

// v-menu는 붙은 칸에 aria-haspopup="menu"를 덮어쓴다 (크롬 접근성 트리에서 menu로 보임).
// 달력은 메뉴가 아니라 대화상자이므로, 메뉴가 붙은 뒤 · 연 뒤 · 닫은 뒤에도 dialog인지 본다
describe('날짜 칸 aria-haspopup은 메뉴가 붙은 뒤에도 dialog (FR-BID-02.33)', () => {
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('붙은 뒤 · 연 뒤 · 닫은 뒤 모두 두 칸이 aria-haspopup="dialog"다', async () => {
    const wrapper = mountDate({ from: '2026-12-03' })
    const [from, to] = wrapper.findAll('input')
    const haspopup = () => [from, to].map((input) => input.element.getAttribute('aria-haspopup'))
    await flush()
    expect(haspopup()).toEqual(['dialog', 'dialog'])
    await from.trigger('click')
    await flush()
    expect(picker()).not.toBeNull()
    expect(haspopup()).toEqual(['dialog', 'dialog'])
    await from.trigger('click')
    await flush()
    expect(haspopup()).toEqual(['dialog', 'dialog'])
    wrapper.unmount()
  })
})

// 화면 간격 8px은 브라우저 캡처로 본다. jsdom은 자리 계산이 없어 달력에 넘기는 값(테두리 1px + 8)만 확인한다
describe('UiRangeField 달력 간격 (FR-BID-01.66 4번)', () => {
  it('두 날짜 칸의 달력 모두 offset 9로 칸에서 띄운다', () => {
    const wrapper = mountDate()

    expect(
      wrapper.findAllComponents({ name: 'VMenu' }).map((menu) => menu.props('offset')),
    ).toEqual([9, 9])
    wrapper.unmount()
  })
})
