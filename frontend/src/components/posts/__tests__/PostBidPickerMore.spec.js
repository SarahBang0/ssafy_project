// FR-BOARD-03.9 「관련 공고」 검색 결과 이어 보기 · 「찜한 공고 불러오기」 창
// api/bids의 searchBids와 api/watches의 getWatches만 목이다. 창은 body로 옮겨 그려져 document에서 찾는다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'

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
  // jsdom에는 visualViewport가 없다. v-dialog가 열릴 때 위치를 계산하며 쓰므로 빈 구현으로 채운다.
  vi.stubGlobal('visualViewport', {
    width: window.innerWidth,
    height: window.innerHeight,
    offsetLeft: 0,
    offsetTop: 0,
    scale: 1,
    addEventListener() {},
    removeEventListener() {},
  })
  search.mockReset()
  watches.mockReset()
  wrapper = mount(PostBidPicker, { props: { modelValue: null }, attachTo: document.body })
})
afterEach(() => {
  wrapper.unmount()
  document.body.innerHTML = ''
  vi.unstubAllGlobals()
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

const dialog = () => new DOMWrapper(document.querySelector('.ui-dialog'))
const rows = () => dialog().findAll('li button')

async function openWatched() {
  await button(wrapper, '찜한 공고 불러오기').trigger('click')
  await flushPromises()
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

describe('FR-BOARD-03.9 찜한 공고 불러오기 창', () => {
  it('type=BID로 받아 줄마다 버튼으로 보이고, 마감 지난 공고는 「마감」 · 취소 공고는 뺀다', async () => {
    watches.mockResolvedValue(
      pageOf([
        row(1),
        row(2, { bid: bid(2, { closeAt: '2020-01-01T10:00:00+09:00' }), closed: true }),
        row(3, { canceled: true }),
      ]),
    )
    await openWatched()

    expect(watches).toHaveBeenCalledWith({ type: 'BID', page: 1, size: 20 })
    expect(rows()).toHaveLength(2)
    expect(rows()[0].find('.ui-chip').exists()).toBe(false)
    expect(rows()[1].get('.ui-chip').text()).toBe('마감')
    // 창의 Enter로 글이 등록되지 않는다: form이 없고 버튼은 모두 type="button"
    expect(dialog().find('form').exists()).toBe(false)
    expect(
      dialog()
        .findAll('button')
        .every((b) => b.attributes('type') === 'button'),
    ).toBe(true)
  })

  it('첫 쪽이 모두 취소면 「불러오는 중」인 채로 다음 쪽까지 받는다', async () => {
    const second = deferred()
    watches
      .mockResolvedValueOnce(pageOf([row(1, { canceled: true })], 21))
      .mockReturnValueOnce(second.promise)
    await openWatched()

    expect(watches).toHaveBeenLastCalledWith({ type: 'BID', page: 2, size: 20 })
    expect(dialog().get('[role="status"]').text()).toBe('찜한 공고를 불러오는 중입니다')
    second.resolve(pageOf([row(21)], 21))
    await flushPromises()
    expect(rows()).toHaveLength(1)
  })

  it('한 줄을 누르면 창이 닫히고 그 공고를 내보내며 초점은 고른 공고 묶음으로 간다', async () => {
    watches.mockResolvedValue(pageOf([row(1)]))
    await openWatched()
    await rows()[0].trigger('click')
    await flushPromises()

    expect(wrapper.emitted('update:modelValue')).toEqual([[bid(1)]])
    expect(wrapper.findComponent({ name: 'VDialog' }).props('modelValue')).toBe(false)
    expect(document.activeElement).toBe(wrapper.get('[data-testid="post-bid-picked"]').element)
  })

  it('찜한 공고가 없으면 「찜한 공고가 없습니다」', async () => {
    watches.mockResolvedValue(pageOf([]))
    await openWatched()
    expect(dialog().text()).toContain('찜한 공고가 없습니다')
    expect(rows()).toHaveLength(0)
  })

  it('실패하면 문구와 「다시 시도」, 다시 받는 동안 초점은 창 안에 있다', async () => {
    watches.mockRejectedValueOnce(new Error('네트워크')).mockResolvedValueOnce(pageOf([row(1)]))
    await openWatched()
    expect(dialog().get('[role="alert"]').text()).toContain('찜한 공고를 불러오지 못했습니다')

    button(dialog(), '다시 시도').element.focus()
    await button(dialog(), '다시 시도').trigger('click')
    expect(dialog().element.contains(document.activeElement)).toBe(true)
    await flushPromises()
    expect(rows()).toHaveLength(1)
  })

  it('고르지 않고 ✕로 닫으면 초점이 「찜한 공고 불러오기」 버튼으로 돌아간다', async () => {
    watches.mockResolvedValue(pageOf([row(1)]))
    await openWatched()
    rows()[0].element.focus()
    await dialog().get('[aria-label="닫기"]').trigger('click')
    await flushPromises()

    expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(document.activeElement).toBe(button(wrapper, '찜한 공고 불러오기').element)
  })
})
