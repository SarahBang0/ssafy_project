// FR-BOARD-03.4 글쓰기 · 고치기 「관련 공고」 칸 (BOARD.md FR-BOARD-03.4 수용 기준 1~2 · 프론트 정한 것 2026-12-09)
// api/bids의 searchBids만 목이다. 응답은 07 「공고 검색」 모양(items · totalCount)의 가짜 값이다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import { searchBids } from '@/api/bids'
import PostBidPicker from '@/components/posts/PostBidPicker.vue'

vi.mock('@/api/bids')

const search = vi.mocked(searchBids)

function bid(n, overrides = {}) {
  return {
    bidNoticeNo: `R26BK0000000${n}`,
    title: `민원 시스템 구축 용역 ${n}`,
    demandAgencyName: '서울특별시교육청',
    estimatedPrice: 120_000_000,
    budgetAmount: null,
    closeAt: '2099-12-05T18:00:00+09:00',
    status: 'ACTIVE',
    ...overrides,
  }
}

function page(items, totalCount = items.length) {
  return { items, page: 1, size: 5, totalCount, collectedAt: '2026-12-09T09:00:00+09:00' }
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

let wrapper

function mountPicker(props = {}) {
  wrapper = mount(PostBidPicker, { props: { modelValue: null, ...props }, attachTo: document.body })
  return wrapper
}

const input = () => wrapper.get('input')
const panel = () => wrapper.find('[data-testid="post-bid-panel"]')
const options = () => wrapper.findAll('[role="option"]')
const compact = (text) => text.replace(/\s+/g, '')

async function typeAndEnter(text, init = {}) {
  await input().setValue(text)
  const event = new KeyboardEvent('keydown', {
    key: 'Enter',
    bubbles: true,
    cancelable: true,
    ...init,
  })
  input().element.dispatchEvent(event)
  await flushPromises()
  return event
}

async function press(key) {
  await input().trigger('keydown', { key })
}

describe('FR-BOARD-03.4 PostBidPicker', () => {
  beforeEach(() => {
    search.mockReset()
    search.mockResolvedValue(page([bid(1), bid(2)]))
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('안 골랐으면 「공고명으로 찾기」 검색 칸과 「찜한 공고 불러오기」 버튼, 「선택, 글 하나에 공고 1개」는 화면 읽기에만 남는다', () => {
    mountPicker()
    expect(input().attributes('placeholder')).toBe('공고명으로 찾기')
    expect(input().attributes('id')).toBe('post-bid')
    expect(wrapper.text()).not.toContain('선택 · 글 하나에 공고 1개')
    const watched = wrapper.findAll('button').find((b) => b.text() === '찜한 공고 불러오기')
    expect(watched.attributes('type')).toBe('button')
    const hint = wrapper.get(`[id="${input().attributes('aria-describedby')}"]`)
    expect(hint.text()).toBe('선택, 글 하나에 공고 1개')
    expect(hint.classes()).toContain('d-sr-only')
    expect(panel().exists()).toBe(false)
  })

  it('Enter를 누르면 keyword(앞뒤 공백 뺌) · includeClosed=true · page=1 · size=20으로 찾고 Enter의 기본 동작을 막는다', async () => {
    mountPicker()
    const event = await typeAndEnter('  민원  ')
    expect(search).toHaveBeenCalledTimes(1)
    expect(search).toHaveBeenCalledWith({ keyword: '민원', includeClosed: true, page: 1, size: 20 })
    expect(event.defaultPrevented).toBe(true)
  })

  it('돋보기를 눌러도 같은 조건으로 찾는다', async () => {
    mountPicker()
    await input().setValue('민원')
    await wrapper.get('[data-testid="post-bid-search"]').trigger('click')
    await flushPromises()
    expect(search).toHaveBeenCalledWith({ keyword: '민원', includeClosed: true, page: 1, size: 20 })
  })

  it('빈 검색어 · 공백뿐이면 부르지 않는다 (Enter의 기본 동작은 막는다)', async () => {
    mountPicker()
    const event = await typeAndEnter('   ')
    await wrapper.get('[data-testid="post-bid-search"]').trigger('click')
    expect(search).not.toHaveBeenCalled()
    expect(event.defaultPrevented).toBe(true)
    expect(panel().exists()).toBe(false)
  })

  it('한글 조합 중 Enter(isComposing · keyCode 229)는 찾지 않고 기본 동작만 막는다', async () => {
    mountPicker()
    const composing = await typeAndEnter('민원', { isComposing: true })
    const legacy = await typeAndEnter('민원', { keyCode: 229 })
    expect(search).not.toHaveBeenCalled()
    expect(composing.defaultPrevented).toBe(true)
    expect(legacy.defaultPrevented).toBe(true)
  })

  it('결과는 한 줄에 제목과 「수요기관 · 금액 · 마감」, 마감이 지난 공고는 회색 「마감」', async () => {
    search.mockResolvedValue(
      page([bid(1), bid(2, { closeAt: '2020-01-01T10:00:00+09:00', estimatedPrice: null })]),
    )
    mountPicker()
    await typeAndEnter('민원')

    expect(options()).toHaveLength(2)
    expect(options()[0].text()).toContain('민원 시스템 구축 용역 1')
    expect(compact(options()[0].find('.post-bid-picker__meta').text())).toBe(
      compact('서울특별시교육청 · 추정가격 1억 2,000만원 · 마감 2099/12/05 (토) 18:00'),
    )
    expect(options()[0].find('.ui-chip').exists()).toBe(false)
    const closed = options()[1].get('.ui-chip')
    expect(closed.text()).toBe('마감')
    expect(closed.classes()).toContain('ui-chip--mute')
    // 금액이 없으면 칸과 구분점을 뺀다
    expect(compact(options()[1].find('.post-bid-picker__meta').text())).toBe(
      compact('서울특별시교육청 · 마감 2020/01/01 (수) 10:00'),
    )
  })

  it('전체가 5건보다 많아도 「공고명을 더 자세히 입력해 주십시오」 줄은 없고, 목록 끝에서 다음 쪽을 더 받는다', async () => {
    const five = [1, 2, 3, 4, 5].map((n) => bid(n))
    search.mockResolvedValueOnce(page(five, 45)).mockResolvedValueOnce(page([bid(6)], 45))
    mountPicker()
    await typeAndEnter('민원')
    expect(options()).toHaveLength(5)
    expect(panel().text()).not.toContain('공고명을 더 자세히 입력해 주십시오')

    for (let i = 0; i < 5; i++) await press('ArrowDown')
    expect(search).toHaveBeenLastCalledWith({
      keyword: '민원',
      includeClosed: true,
      page: 2,
      size: 20,
    })
  })

  it('결과가 없으면 「찾는 공고가 없습니다」', async () => {
    search.mockResolvedValue(page([]))
    mountPicker()
    await typeAndEnter('없는 공고')
    expect(panel().text()).toContain('찾는 공고가 없습니다')
    expect(options()).toHaveLength(0)
  })

  it('실패하면 문구와 「다시 시도」, 누르면 같은 검색어로 다시 찾는다', async () => {
    search.mockRejectedValueOnce(new Error('네트워크')).mockResolvedValueOnce(page([bid(1)]))
    mountPicker()
    await typeAndEnter('민원')
    expect(panel().get('[role="alert"]').text()).toContain('공고를 불러오지 못했습니다')

    const retry = panel()
      .findAll('.v-btn')
      .find((b) => b.text() === '다시 시도')
    await retry.trigger('click')
    await flushPromises()
    expect(search).toHaveBeenCalledTimes(2)
    expect(search).toHaveBeenLastCalledWith({
      keyword: '민원',
      includeClosed: true,
      page: 1,
      size: 20,
    })
    expect(options()).toHaveLength(1)
  })

  it('찾는 동안은 「공고를 찾는 중입니다」', async () => {
    search.mockReturnValue(new Promise(() => {}))
    mountPicker()
    await typeAndEnter('민원')
    expect(panel().get('[role="status"]').text()).toBe('공고를 찾는 중입니다')
  })

  it('아래 · 위 화살표로 옮기고(끝에서 돌아감) Enter로 고르면 그 공고를 내보내고 목록이 닫힌다', async () => {
    mountPicker()
    await typeAndEnter('민원')

    await press('ArrowDown')
    expect(options()[0].attributes('aria-selected')).toBe('true')
    expect(input().attributes('aria-activedescendant')).toBe(options()[0].attributes('id'))
    await press('ArrowDown')
    await press('ArrowDown') // 끝에서 처음으로
    expect(options()[0].attributes('aria-selected')).toBe('true')
    await press('ArrowUp') // 처음에서 끝으로
    expect(options()[1].attributes('aria-selected')).toBe('true')

    const event = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true })
    input().element.dispatchEvent(event)
    await flushPromises()
    expect(event.defaultPrevented).toBe(true)
    expect(search).toHaveBeenCalledTimes(1) // 고르는 Enter는 다시 찾지 않는다
    expect(wrapper.emitted('update:modelValue')).toEqual([[bid(2)]])
    expect(panel().exists()).toBe(false)
  })

  it('마우스로 눌러도 고른다', async () => {
    mountPicker()
    await typeAndEnter('민원')
    await options()[0].trigger('click')
    expect(wrapper.emitted('update:modelValue')).toEqual([[bid(1)]])
  })

  it('Esc를 누르면 목록이 닫히고 고르지 않는다', async () => {
    mountPicker()
    await typeAndEnter('민원')
    await press('Escape')
    expect(panel().exists()).toBe(false)
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(input().attributes('aria-expanded')).toBe('false')
  })

  it('늦게 온 앞 검색의 응답은 버린다', async () => {
    const first = deferred()
    const second = deferred()
    search.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    mountPicker()
    await typeAndEnter('민원')
    await typeAndEnter('민원 용역')

    second.resolve(page([bid(2)]))
    await flushPromises()
    first.resolve(page([bid(1), bid(3)]))
    await flushPromises()

    expect(options()).toHaveLength(1)
    expect(options()[0].text()).toContain('민원 시스템 구축 용역 2')
  })

  it('Esc로 닫은 뒤에 온 응답은 목록을 다시 열지 않는다', async () => {
    const pending = deferred()
    search.mockReturnValueOnce(pending.promise)
    mountPicker()
    await typeAndEnter('민원')
    await press('Escape')
    pending.resolve(page([bid(1)]))
    await flushPromises()
    expect(panel().exists()).toBe(false)
  })

  it('고른 공고가 있으면 검색 칸 대신 제목 · 수요기관 · 마감과 「빼기」, 누르면 null을 내보낸다', async () => {
    mountPicker({ modelValue: bid(1) })
    expect(wrapper.find('input').exists()).toBe(false)
    const picked = wrapper.get('[data-testid="post-bid-picked"]')
    expect(picked.text()).toContain('민원 시스템 구축 용역 1')
    expect(compact(picked.get('.post-bid-picker__meta').text())).toBe(
      compact('서울특별시교육청 · 마감 2099/12/05 (토) 18:00'),
    )
    expect(picked.text()).not.toContain('추정가격')

    const remove = picked.findAll('.v-btn').find((b) => b.text() === '빼기')
    await remove.trigger('click')
    expect(wrapper.emitted('update:modelValue')).toEqual([[null]])
  })

  it('error 문구가 있으면 줄 아래에 보이고 검색 칸이 그 문구를 가리킨다', () => {
    mountPicker({ error: '공고를 찾을 수 없습니다. 다시 선택해 주십시오' })
    const alert = wrapper.get('[role="alert"]')
    expect(alert.text()).toBe('공고를 찾을 수 없습니다. 다시 선택해 주십시오')
    expect(input().attributes('aria-describedby')).toContain(alert.attributes('id'))
    expect(input().attributes('aria-invalid')).toBe('true')
  })
})

// FR-BOARD-03.6: 고른 뒤에는 검색 칸이 없으므로 고른 공고 묶음이 부모의 「관련 공고」 이름표로 읽혀야 한다
describe('FR-BOARD-03.6 고른 공고 묶음의 이름표', () => {
  it('고른 공고 묶음은 role="group"이고 labelledby로 받은 이름표를 가리킨다', () => {
    mountPicker({ modelValue: bid(1), labelledby: 'post-bid-label' })
    const picked = wrapper.get('[data-testid="post-bid-picked"]')
    expect(picked.attributes('role')).toBe('group')
    expect(picked.attributes('aria-labelledby')).toBe('post-bid-label')
  })

  it('고른 상태에서 error 문구가 있으면 묶음이 그 문구도 가리킨다', () => {
    mountPicker({ modelValue: bid(1), labelledby: 'post-bid-label', error: '오류 문구' })
    const picked = wrapper.get('[data-testid="post-bid-picked"]')
    const alert = wrapper.get('[role="alert"]')
    expect(picked.attributes('aria-describedby')).toBe(alert.attributes('id'))
  })
})
