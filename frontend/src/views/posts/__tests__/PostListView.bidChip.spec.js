import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import PostListView from '@/views/posts/PostListView.vue'
// FR-MYPAGE-02.4: 줄 마크업·스타일을 PostListRow로 떼어 내어 칩 규칙은 그 파일에서 읽는다 (기대값은 그대로)
import listSource from '@/components/posts/PostListRow.vue?raw'

// FR-BOARD-03.7 게시판 목록의 공고 칩 (BOARD.md 03.7 수용 기준 1~7, 12/10 확정).
// 글 목록 한 줄의 bid: { bidNoticeNo, title, status } (키는 늘 있고 공고가 없으면 null, 03.2 bid와 같은 키 이름).
// 응답은 서버 FR-BOARD-03.8(#1225) 응답 모양의 가짜 값이다.
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const get = vi.mocked(http.get)
const NOW = new Date('2026-12-10T10:00:00+09:00')
const BID = { bidNoticeNo: 'R26BK01774687', title: '콜센터 운영 용역', status: 'NOTICE' }

function post(n, overrides = {}) {
  return {
    postId: n,
    category: 'QUESTION',
    title: `글 제목 ${n}`,
    author: { companyId: 3, companyName: '우리정보', withdrawn: false },
    createdAt: '2026-12-10T08:00:00+09:00',
    commentCount: 2,
    bid: null,
    ...overrides,
  }
}

let wrapper

async function mountWith(items) {
  get.mockResolvedValue({ items, page: 1, size: 8, totalCount: items.length })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: PostListView },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: { template: '<p />' } },
    ],
  })
  await router.push('/posts')
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}

const rows = () => wrapper.findAll('.post-list-view__row')
const chipIn = (row) => row.find('[data-testid="post-bid-chip"]')
const tooltipText = (row) => chipIn(row).findComponent({ name: 'VTooltip' }).props('text')

describe('FR-BOARD-03.7 게시판 목록 공고 칩', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(NOW)
    get.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    vi.useRealTimers()
  })

  it('[1][4] 공고가 붙은 글은 제목 옆에 링크 아이콘과 「공고」 칩이 있고, 읽기 프로그램에는 「공고 연결: 공고 제목」', async () => {
    await mountWith([post(1, { bid: BID })])

    const chip = chipIn(rows()[0])
    expect(chip.exists()).toBe(true)
    expect(chip.find('.lucide-link').exists()).toBe(true)
    expect(chip.find('[aria-hidden="true"]:not(.v-icon):not(svg)').text()).toBe('공고')
    expect(chip.find('.d-sr-only').text()).toBe('공고 연결: 콜센터 운영 용역')
  })

  it('[1] 칩은 제목 바로 다음, 댓글 수 앞에 있다 (제목이 줄고 칩 · 댓글 수는 남게 flex-0-0)', async () => {
    await mountWith([post(1, { bid: BID })])

    const line = rows()[0].find('.post-list-view__title').element.parentElement
    const order = [...line.children].map((el) =>
      el.classList.contains('post-list-view__title')
        ? 'title'
        : el.dataset.testid === 'post-bid-chip'
          ? 'chip'
          : el.dataset.testid === 'post-comment-count'
            ? 'count'
            : 'other',
    )
    expect(order).toEqual(['title', 'chip', 'count'])
    expect(chipIn(rows()[0]).classes()).toContain('flex-0-0')
  })

  it('[3] 칩에 마우스를 올리면 툴팁에 공고 제목이 보인다', async () => {
    await mountWith([post(1, { bid: BID })])

    expect(tooltipText(rows()[0])).toBe('콜센터 운영 용역')
  })

  it('[3][4] 취소된 공고(CANCELED)는 툴팁과 읽기 글자에 「취소됨」을 붙인다', async () => {
    await mountWith([post(1, { bid: { ...BID, status: 'CANCELED' } })])

    expect(tooltipText(rows()[0])).toBe('콜센터 운영 용역 · 취소됨')
    expect(chipIn(rows()[0]).find('.d-sr-only').text()).toBe('공고 연결: 콜센터 운영 용역, 취소됨')
  })

  it.each([
    ['bid가 null', { bid: null }],
    ['bid 키가 없음', { bid: undefined }],
    ['bid가 객체가 아님', { bid: 'R26BK01774687' }],
    ['title이 없음', { bid: { bidNoticeNo: 'R1', status: 'NOTICE' } }],
    ['title이 빈 글자', { bid: { ...BID, title: '' } }],
    ['title이 공백뿐', { bid: { ...BID, title: '   ' } }],
    ['title이 문자열이 아님', { bid: { ...BID, title: 3 } }],
  ])('[2] %s이면 칩이 없다', async (_label, over) => {
    const p = post(1, over)
    if (over.bid === undefined) delete p.bid
    await mountWith([p, post(2, { bid: BID })])

    expect(chipIn(rows()[0]).exists()).toBe(false)
    expect(chipIn(rows()[1]).exists()).toBe(true)
  })

  it('[5] 줄 전체가 글 보기 링크 하나이고 칩은 링크가 아니다 (링크 안에 링크 없음)', async () => {
    await mountWith([post(7, { bid: BID })])

    const links = rows()[0].findAll('a')
    expect(links).toHaveLength(1)
    expect(links[0].attributes('href')).toBe('/posts/7')
    expect(chipIn(rows()[0]).find('a, button').exists()).toBe(false)
  })

  it('[6] 목록 요청은 한 번뿐이다 (줄마다 글 보기를 부르지 않는다)', async () => {
    await mountWith([post(1, { bid: BID }), post(2, { bid: BID }), post(3)])

    expect(get).toHaveBeenCalledTimes(1)
    expect(get.mock.calls[0][0]).toBe('/posts')
  })

  it('[1][7] 칩은 모서리 4 · 옅은 청록 바탕이고, 360 규칙에서 숨기지 않는다', () => {
    const style = listSource.slice(listSource.indexOf('<style'))
    expect(style).toMatch(/\.post-list-view__bid\s*\{[^}]*border-radius:\s*var\(--radius-sm\)/)
    expect(style).toMatch(/\.post-list-view__bid\s*\{[^}]*background:\s*var\(--accent-soft\)/)
    expect(style).not.toMatch(/\.post-list-view__bid\s*\{[^}]*display:\s*none/)
  })
})
