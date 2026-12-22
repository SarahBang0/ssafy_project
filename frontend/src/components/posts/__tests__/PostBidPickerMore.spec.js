// FR-BOARD-03.9 「관련 공고」 검색 결과 이어 보기 · 「찜한 공고 불러오기」 펼침 목록
// api/bids의 searchBids와 api/watches의 getWatches만 목이다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

import { searchBids } from '@/api/bids'
import { getWatches } from '@/api/watches'
import PostBidPicker from '@/components/posts/PostBidPicker.vue'

vi.mock('@/api/bids')
vi.mock('@/api/watches')

const search = vi.mocked(searchBids)
const watches = vi.mocked(getWatches)

const bid = (n, overrides = {}) => ({
  bidNoticeNo: `R26BK${n}`,
  title: `공고 ${n}`,
  demandAgencyName: '서울특별시교육청',
  estimatedPrice: 120_000_000,
  budgetAmount: null,
  closeAt: '2099-12-05T18:00:00+09:00',
  status: 'ACTIVE',
  ...overrides,
})
const bids = (from, to) => Array.from({ length: to - from + 1 }, (_, i) => bid(from + i))
const pageOf = (items, totalCount = items.length) => ({ items, totalCount })
const row = (n, overrides = {}) => ({
  watchId: n,
  targetType: 'BID',
  bid: bid(n),
  canceled: false,
  closed: false,
  ...overrides,
})

function deferred() {
  let resolve
  const promise = new Promise((res) => (resolve = res))
  return { promise, resolve }
}

let wrapper

beforeEach(() => {
  search.mockReset()
  watches.mockReset()
  wrapper = mount(PostBidPicker, { props: { modelValue: null }, attachTo: document.body })
})
afterEach(() => {
  wrapper.unmount()
  document.body.innerHTML = ''
})

const input = () => wrapper.get('input')
const options = () => wrapper.findAll('[role="option"]')
const panel = () => wrapper.find('[data-testid="post-bid-panel"]')
const button = (root, text) => root.findAll('button').find((b) => b.text() === text)

async function find(text) {
  await input().setValue(text)
  await input().trigger('keydown', { key: 'Enter' })
  await flushPromises()
}

async function press(key) {
  await input().trigger('keydown', { key })
  await flushPromises()
}

// jsdom은 크기를 재지 않으므로 목록 끝까지 내린 상태를 만들어 준다
async function scrollToEnd() {
  const box = wrapper.get('[data-testid="post-bid-scroll"]')
  Object.defineProperty(box.element, 'scrollHeight', { value: 600, configurable: true })
  Object.defineProperty(box.element, 'clientHeight', { value: 300, configurable: true })
  Object.defineProperty(box.element, 'scrollTop', {
    value: 300,
    writable: true,
    configurable: true,
  })
  await box.trigger('scroll')
}

const watchedButton = () => button(wrapper, '찜한 공고 불러오기')
const listbox = () => wrapper.get('[role="listbox"]')
const picked = () => wrapper.find('[data-testid="post-bid-picked"]')
const selected = () => options().map((o) => o.attributes('aria-selected') === 'true')

async function toggleWatched() {
  await watchedButton().trigger('click')
  await flushPromises()
}

async function keydown(element, key) {
  const event = new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true })
  element.dispatchEvent(event)
  await flushPromises()
  return event
}

describe('FR-BOARD-03.9 검색 결과 이어 보기', () => {
  it('목록 끝까지 내리면 page=2를 한 번만 받아 이어 붙이고, 같은 공고는 한 번 · 다 받으면 멈춘다', async () => {
    const second = deferred()
    search.mockResolvedValueOnce(pageOf(bids(1, 20), 22)).mockReturnValueOnce(second.promise)
    await find('공고')

    await scrollToEnd()
    await scrollToEnd()
    expect(search).toHaveBeenCalledTimes(2)
    expect(search).toHaveBeenLastCalledWith({
      keyword: '공고',
      includeClosed: true,
      page: 2,
      size: 20,
    })
    second.resolve(pageOf(bids(20, 22), 22))
    await flushPromises()
    expect(options()).toHaveLength(22)

    await scrollToEnd()
    expect(search).toHaveBeenCalledTimes(2)
  })

  it('화살표로 받은 목록의 끝에 닿으면 이어 받고, 남은 쪽이 있으면 처음으로 돌지 않는다', async () => {
    const second = deferred()
    search.mockResolvedValueOnce(pageOf(bids(1, 2), 45)).mockReturnValueOnce(second.promise)
    await find('공고')

    await press('ArrowDown')
    await press('ArrowDown')
    await press('ArrowDown')
    expect(search).toHaveBeenCalledTimes(2)
    expect(options()[1].attributes('aria-selected')).toBe('true')

    second.resolve(pageOf(bids(3, 4), 45))
    await flushPromises()
    expect(options()[1].attributes('aria-selected')).toBe('true')
    await press('ArrowDown')
    expect(options()[2].attributes('aria-selected')).toBe('true')
  })

  it('다음 쪽이 실패하면 받은 목록을 남기고 「다시 시도」는 그 쪽만 받는다 (목록은 열린 채 초점은 검색 칸)', async () => {
    const third = deferred()
    search
      .mockResolvedValueOnce(pageOf(bids(1, 20), 25))
      .mockRejectedValueOnce(new Error('네트워크'))
      .mockReturnValueOnce(third.promise)
    await find('공고')
    await scrollToEnd()
    await flushPromises()

    expect(options()).toHaveLength(20)
    expect(panel().get('[role="alert"]').text()).toContain('공고를 더 불러오지 못했습니다')
    await scrollToEnd() // 실패한 뒤에는 스크롤로 다시 부르지 않는다
    expect(search).toHaveBeenCalledTimes(2)

    await button(panel(), '다시 시도').trigger('click')
    expect(panel().get('[role="status"]').text()).toBe('공고를 더 불러오는 중입니다')
    expect(document.activeElement).toBe(input().element)
    expect(search).toHaveBeenLastCalledWith({
      keyword: '공고',
      includeClosed: true,
      page: 2,
      size: 20,
    })
    third.resolve(pageOf(bids(21, 25), 25))
    await flushPromises()
    expect(options()).toHaveLength(25)
  })

  it('다른 검색어로 바꾸면 앞 검색의 늦은 다음 쪽 응답은 버린다', async () => {
    const late = deferred()
    search
      .mockResolvedValueOnce(pageOf(bids(1, 20), 45))
      .mockReturnValueOnce(late.promise)
      .mockResolvedValueOnce(pageOf(bids(90, 90)))
    await find('공고')
    await scrollToEnd()

    await find('용역')
    late.resolve(pageOf(bids(21, 40), 45))
    await flushPromises()
    expect(options()).toHaveLength(1)
    expect(options()[0].text()).toContain('공고 90')
  })
})

describe('FR-BOARD-03.9 찜한 공고 불러오기 펼침 목록', () => {
  it('type=BID로 받아 펼치고 마감 지난 공고는 「마감」 · 취소 공고는 뺀다 (버튼은 펼침 상태를 알리고 초점은 목록, 줄을 누르면 고른다)', async () => {
    watches.mockResolvedValue(
      pageOf([
        row(1),
        row(2, { bid: bid(2, { closeAt: '2020-01-01T10:00:00+09:00' }), closed: true }),
        row(3, { canceled: true }),
      ]),
    )
    expect(watchedButton().attributes('aria-expanded')).toBe('false')
    await toggleWatched()

    expect(watches).toHaveBeenCalledWith({ type: 'BID', page: 1, size: 20 })
    expect(options()).toHaveLength(2)
    expect(options()[0].find('.ui-chip').exists()).toBe(false)
    expect(options()[1].get('.ui-chip').text()).toBe('마감')
    expect(watchedButton().attributes('aria-expanded')).toBe('true')
    expect(watchedButton().attributes('aria-controls')).toBe(listbox().attributes('id'))
    expect(document.activeElement).toBe(listbox().element)

    await options()[0].trigger('click')
    await flushPromises()
    expect(wrapper.emitted('update:modelValue')).toEqual([[bid(1)]])
    expect(panel().exists()).toBe(false)
    expect(document.activeElement).toBe(picked().element)
  })

  it('첫 쪽이 모두 취소면 「불러오는 중」인 채로 다음 쪽까지 받는다', async () => {
    const second = deferred()
    watches
      .mockResolvedValueOnce(pageOf([row(1, { canceled: true })], 21))
      .mockReturnValueOnce(second.promise)
    await toggleWatched()

    expect(watches).toHaveBeenLastCalledWith({ type: 'BID', page: 2, size: 20 })
    expect(panel().get('[role="status"]').text()).toBe('찜한 공고를 불러오는 중입니다')
    second.resolve(pageOf([row(21)], 21))
    await flushPromises()
    expect(options()).toHaveLength(1)
  })

  it('위아래 화살표로 옮기고 Enter로 고르며 초점은 고른 공고 묶음, 옮기기 전 Enter는 고르지 않는다', async () => {
    watches.mockResolvedValue(pageOf([row(1), row(2), row(3)]))
    await toggleWatched()

    const early = await keydown(listbox().element, 'Enter')
    expect(early.defaultPrevented).toBe(true)
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()

    await keydown(listbox().element, 'ArrowUp')
    expect(selected()).toEqual([false, false, true])
    await keydown(listbox().element, 'ArrowDown')
    await keydown(listbox().element, 'ArrowDown')
    expect(selected()).toEqual([false, true, false])
    expect(listbox().attributes('aria-activedescendant')).toBe(options()[1].attributes('id'))

    const event = await keydown(listbox().element, 'Enter')
    expect(event.defaultPrevented).toBe(true)
    expect(wrapper.emitted('update:modelValue')).toEqual([[bid(2)]])
    expect(panel().exists()).toBe(false)
    expect(document.activeElement).toBe(picked().element)
  })

  it('검색 결과와 하나만 열리고 검색어는 남으며, 닫은 쪽의 늦은 응답은 버린다', async () => {
    const lateSearch = deferred()
    const lateWatched = deferred()
    search.mockReturnValueOnce(lateSearch.promise).mockResolvedValueOnce(pageOf([bid(90)]))
    watches.mockResolvedValueOnce(pageOf([row(1)])).mockReturnValueOnce(lateWatched.promise)

    await find('공고')
    await toggleWatched()
    lateSearch.resolve(pageOf([bid(50)]))
    await flushPromises()
    expect(wrapper.findAll('[data-testid="post-bid-panel"]')).toHaveLength(1)
    expect(options().map((o) => o.text())).toEqual([expect.stringContaining('공고 1')])
    expect(input().element.value).toBe('공고')
    expect(input().attributes('aria-expanded')).toBe('false')

    await toggleWatched()
    await toggleWatched()
    await find('용역')
    lateWatched.resolve(pageOf([row(70)]))
    await flushPromises()
    expect(wrapper.findAll('[data-testid="post-bid-panel"]')).toHaveLength(1)
    expect(options().map((o) => o.text())).toEqual([expect.stringContaining('공고 90')])
    expect(watchedButton().attributes('aria-expanded')).toBe('false')
  })

  it('Esc · 버튼 다시 누르기는 초점을 버튼에 두고 닫고, 바깥 누르기 · 초점이 밖으로 나가도 닫는다', async () => {
    watches.mockReturnValueOnce(new Promise(() => {})).mockResolvedValue(pageOf([row(1)]))

    await toggleWatched() // 불러오는 중: 초점은 버튼
    await keydown(watchedButton().element, 'Escape')
    expect(panel().exists()).toBe(false)
    expect(document.activeElement).toBe(watchedButton().element)

    await toggleWatched()
    await keydown(listbox().element, 'Escape')
    expect(panel().exists()).toBe(false)
    expect(document.activeElement).toBe(watchedButton().element)

    await toggleWatched()
    await toggleWatched()
    expect(panel().exists()).toBe(false)
    expect(document.activeElement).toBe(watchedButton().element)

    await toggleWatched()
    document.body.dispatchEvent(new Event('pointerdown', { bubbles: true }))
    await flushPromises()
    expect(panel().exists()).toBe(false)

    await toggleWatched()
    input().element.focus()
    await flushPromises()
    expect(panel().exists()).toBe(false)
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
  })

  it('마우스로 열면 초점 테두리를 숨기고, 고른 뒤 빼면 다시 키보드 초점 테두리가 보이는 상태로 돌아온다', async () => {
    watches.mockResolvedValue(pageOf([row(1)]))
    await watchedButton().trigger('click', { detail: 1 })
    await flushPromises()
    expect(wrapper.find('.post-bid-picker__by-pointer').exists()).toBe(true)

    await options()[0].trigger('click')
    await flushPromises()
    await button(wrapper, '빼기').trigger('click')
    await flushPromises()
    expect(watchedButton().exists()).toBe(true)
    expect(wrapper.find('.post-bid-picker__by-pointer').exists()).toBe(false)
  })

  it('찜한 공고가 없으면 「찜한 공고가 없습니다」', async () => {
    watches.mockResolvedValue(pageOf([]))
    await toggleWatched()
    expect(panel().text()).toContain('찜한 공고가 없습니다')
    expect(options()).toHaveLength(0)
  })

  it('실패하면 문구와 「다시 시도」, 누르면 목록이 열린 채 다시 받고 초점은 목록으로 간다', async () => {
    const second = deferred()
    watches.mockRejectedValueOnce(new Error('네트워크')).mockReturnValueOnce(second.promise)
    await toggleWatched()
    expect(panel().get('[role="alert"]').text()).toContain('찜한 공고를 불러오지 못했습니다')

    button(panel(), '다시 시도').element.focus()
    await button(panel(), '다시 시도').trigger('click')
    expect(document.activeElement).toBe(watchedButton().element)
    second.resolve(pageOf([row(1)]))
    await flushPromises()
    expect(options()).toHaveLength(1)
    expect(document.activeElement).toBe(listbox().element)
  })

  it('끝까지 내리면 다음 쪽을 받고, 실패 뒤 「다시 시도」를 눌러도 목록은 열려 있다', async () => {
    watches
      .mockResolvedValueOnce(
        pageOf(
          bids(1, 20).map((b, i) => row(i + 1, { bid: b })),
          21,
        ),
      )
      .mockRejectedValueOnce(new Error('네트워크'))
      .mockResolvedValueOnce(pageOf([row(21)], 21))
    await toggleWatched()
    await scrollToEnd()
    await flushPromises()
    expect(panel().get('[role="alert"]').text()).toContain('공고를 더 불러오지 못했습니다')

    button(panel(), '다시 시도').element.focus()
    await button(panel(), '다시 시도').trigger('click')
    await flushPromises()
    expect(watches).toHaveBeenLastCalledWith({ type: 'BID', page: 2, size: 20 })
    expect(options()).toHaveLength(21)
    expect(document.activeElement).toBe(listbox().element)
  })
})
