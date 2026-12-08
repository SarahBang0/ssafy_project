// FR-USER-03.15(12/08): 맞춤 조건이 먼저 보기 화면이 되어, 입력 칸을 보는 테스트는 대표로 로그인해(빈 조건이면 바로 입력) 「맞춤 조건 수정하기」를 누른 뒤 확인한다 (openConditionsEditor). 보기 화면의 맞춤 공고 건수 API는 가짜로 둔다. 기대값과 문구(「~어요」→하십시오체)만 맞췄다.
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { getConditions, saveConditions } from '@/api/companies'
import CompanyConditionsView from '@/views/CompanyConditionsView.vue'
import { useAuthStore } from '@/stores/auth'
import { openConditionsEditor } from './companyTestHelpers'

vi.mock('@/api/companies')
vi.mock('@/api/recommended')

// 03.15: 입력 화면은 대표만 연다 (테스트마다 로그인을 바꾸면 그 값이 이긴다)
beforeEach(() => {
  useAuthStore().setLogin({ accessToken: 'owner', member: { name: '대표', role: 'OWNER' } })
})

// 키워드 칩 입력(04.9 4~10). 관심·제외 칸은 라벨로 찾는다.
const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}

const KINDS = [
  ['관심', '관심 키워드', '제외 키워드'],
  ['제외', '제외 키워드', '관심 키워드'],
]

async function mountWith(conditions = {}) {
  vi.mocked(getConditions).mockResolvedValue({ ...EMPTY, ...conditions })
  const w = mount(CompanyConditionsView, { attachTo: document.body })
  await flushPromises()
  await openConditionsEditor(w)
  return w
}

// 라벨 글자 → 그 라벨이 가리키는 입력 칸
function field(w, label) {
  const el = w.findAll('label').find((l) => l.text() === label)
  return w.find(`#${el.attributes('for')}`)
}

// 칸의 칩 글자들 (칸 = 라벨 + 칩 줄 + 입력 + 문구를 감싼 div)
function chips(w, label) {
  const wrap = field(w, label).element.closest('div.v-input').parentElement
  return [...wrap.querySelectorAll('.v-chip__content')].map((el) => el.textContent.trim())
}

function message(w, label) {
  const wrap = field(w, label).element.closest('div.v-input').parentElement
  return wrap.querySelector('p.text-error')?.textContent.trim() ?? null
}

async function press(input, value, eventInit = {}) {
  await input.setValue(value)
  const event = new KeyboardEvent('keydown', {
    key: 'Enter',
    bubbles: true,
    cancelable: true,
    ...eventInit,
  })
  input.element.dispatchEvent(event)
  await flushPromises()
  return event
}

describe('CompanyConditionsView 키워드 칩 입력 (FR-USER-04.9)', () => {
  beforeEach(() => {
    vi.mocked(getConditions).mockReset()
    vi.mocked(saveConditions).mockReset()
  })

  it('[6] 관심·제외 라벨이 입력 칸과 연결되고 자리표시자는 「키워드 입력 후 Enter」다', async () => {
    const w = await mountWith()

    expect(w.findAll('label').map((l) => l.text())).toEqual(
      expect.arrayContaining(['관심 키워드', '제외 키워드']),
    )
    for (const label of ['관심 키워드', '제외 키워드']) {
      const input = field(w, label)
      expect(input.exists()).toBe(true)
      expect(input.attributes('placeholder')).toBe('키워드 입력 후 Enter')
    }
    w.unmount()
  })

  it.each(KINDS)(
    '[7] %s 칸: Enter로 정리한 값이 맨 뒤 칩이 되고 입력 칸이 빈다',
    async (_k, label) => {
      const w = await mountWith({ includeKeywords: ['가'], excludeKeywords: ['나'] })
      const before = chips(w, label)

      await press(field(w, label), ' 클라우드 ')

      expect(chips(w, label)).toEqual([...before, '클라우드'])
      expect(field(w, label).element.value).toBe('')
      expect(message(w, label)).toBeNull()
      w.unmount()
    },
  )

  it.each(KINDS)('[8] %s 칸: 공백만 Enter하면 칩·문구 없이 입력은 그대로다', async (_k, label) => {
    const w = await mountWith({ includeKeywords: ['가'], excludeKeywords: ['나'] })
    const before = chips(w, label)

    await press(field(w, label), '   ')

    expect(chips(w, label)).toEqual(before)
    expect(message(w, label)).toBeNull()
    expect(field(w, label).element.value).toBe('   ')
    w.unmount()
  })

  describe.each(KINDS)('[9] %s 칸 Enter 거절', (kind, label, otherLabel) => {
    const lengthMessage = `${kind} 키워드는 한 개에 50자까지 넣을 수 있습니다`
    const countMessage = `${kind} 키워드는 20개까지 넣을 수 있습니다`
    const twenty = Array.from({ length: 20 }, (_, i) => `키${i}`)
    const isInclude = kind === '관심'
    const mine = (list) => (isInclude ? { includeKeywords: list } : { excludeKeywords: list })
    const others = (list) => (isInclude ? { excludeKeywords: list } : { includeKeywords: list })

    it.each([
      ['중복', 'ai', mine(['AI']), '이미 넣은 키워드입니다'],
      ['겹침', '보안', others(['보안']), '같은 키워드를 관심과 제외에 둘 다 넣을 수 없습니다'],
      ['51자', '가'.repeat(51), {}, lengthMessage],
      ['21번째', '새키워드', mine(twenty), countMessage],
    ])('%s이면 칸 아래에 문구가 보이고 입력 글자·칩은 그대로다', async (_c, typed, given, text) => {
      const w = await mountWith(given)
      const before = chips(w, label)

      await press(field(w, label), typed)

      expect(message(w, label)).toBe(text)
      expect(chips(w, label)).toEqual(before)
      expect(field(w, label).element.value).toBe(typed)
      const input = field(w, label)
      expect(input.attributes('aria-invalid')).toBe('true')
      const describedBy = input.attributes('aria-describedby')
      expect(w.find(`#${describedBy}`).text()).toBe(text)
      expect(field(w, otherLabel).attributes('aria-invalid')).not.toBe('true')
      w.unmount()
    })
  })

  describe.each(KINDS)('[10] %s 칸 거절 문구 지우기', (_k, label) => {
    async function rejected() {
      const w = await mountWith({ includeKeywords: ['AI'], excludeKeywords: ['공사'] })
      const mineFirst = chips(w, label)[0]
      await press(field(w, label), mineFirst)
      expect(message(w, label)).toBe('이미 넣은 키워드입니다')
      return { w, mineFirst }
    }

    it('입력을 고치면 그 칸 문구가 지워지고 aria-invalid가 풀린다', async () => {
      const { w } = await rejected()

      await field(w, label).setValue('다른 글자')

      expect(message(w, label)).toBeNull()
      expect(field(w, label).attributes('aria-invalid')).not.toBe('true')
      expect(field(w, label).attributes('aria-describedby')).toBeUndefined()
      w.unmount()
    })

    it('그 칸의 칩을 ×로 지워도 문구가 지워지고 aria-invalid가 풀린다', async () => {
      const { w, mineFirst } = await rejected()

      await w.find(`button[aria-label="${mineFirst} 삭제"]`).trigger('click')

      expect(message(w, label)).toBeNull()
      expect(field(w, label).attributes('aria-invalid')).not.toBe('true')
      w.unmount()
    })
  })

  describe.each(KINDS)('[11] %s 칸 한글 조합 중 Enter', (_k, label) => {
    it.each([
      ['isComposing', { isComposing: true }],
      ['keyCode 229', { keyCode: 229 }],
    ])('%s이면 칩을 만들지 않는다', async (_c, eventInit) => {
      const w = await mountWith({ includeKeywords: ['가'], excludeKeywords: ['나'] })
      const before = chips(w, label)

      await press(field(w, label), '클라우', eventInit)

      expect(chips(w, label)).toEqual(before)
      expect(field(w, label).element.value).toBe('클라우')
      expect(message(w, label)).toBeNull()
      w.unmount()
    })
  })

  it.each(KINDS)(
    '[12] %s 칸: 칩 ×를 누르면 그 칩만 지워지고 × 이름은 「<키워드> 삭제」다',
    async (_k, label) => {
      const w = await mountWith({
        includeKeywords: ['A1', 'A2', 'A3'],
        excludeKeywords: ['B1', 'B2', 'B3'],
      })
      const names = chips(w, label)

      const close = w.find(`button[aria-label="${names[1]} 삭제"]`)
      expect(close.exists()).toBe(true)
      await close.trigger('click')

      expect(chips(w, label)).toEqual([names[0], names[2]])
      w.unmount()
    },
  )

  describe.each(KINDS)('[13] %s 칸 Enter는 저장으로 이어지지 않는다', (_k, label) => {
    it.each([
      ['더하기', ' 클라우드 ', {}],
      ['무시', '   ', {}],
      ['거절', 'AI', {}],
      ['조합 중(isComposing)', '클라우', { isComposing: true }],
      ['조합 중(keyCode 229)', '클라우', { keyCode: 229 }],
    ])('%s: defaultPrevented가 참이고 saveConditions는 부르지 않는다', async (_c, typed, init) => {
      const w = await mountWith({ includeKeywords: ['AI'], excludeKeywords: ['AI2'] })

      const event = await press(field(w, label), typed, init)

      expect(event.defaultPrevented).toBe(true)
      expect(saveConditions).not.toHaveBeenCalled()
      w.unmount()
    })
  })
})
