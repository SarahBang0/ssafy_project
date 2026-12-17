import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import { describe, expect, it } from 'vitest'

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
