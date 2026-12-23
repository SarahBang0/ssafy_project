// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import ListPagination from '@/components/ListPagination.vue'
import PostListView from '@/views/posts/PostListView.vue'

// FR-BOARD-02.4 `/posts` 목록 화면 (체크리스트 1~10, 6·11은 사람 확인)
// http 모듈만 목이다: api/posts.js와 화면을 함께 거쳐 GET /posts?page=N 요청을 본다.
// 라우터는 메모리 기록의 실제 vue-router이고, 시계는 Date만 고정한다.
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const get = vi.mocked(http.get)
const NOW = new Date('2026-12-03T10:00:00+09:00')

function deferred() {
  let resolve
  const promise = new Promise((res) => {
    resolve = res
  })
  return { promise, resolve }
}

function post(n, overrides = {}) {
  return {
    postId: n,
    category: 'QUESTION',
    title: `글 제목 ${n}`,
    author: { companyId: 3, companyName: '우리정보', withdrawn: false },
    createdAt: '2026-12-03T08:00:00+09:00',
    ...overrides,
  }
}

function body(overrides = {}) {
  return { items: [post(1), post(2)], page: 1, size: 20, totalCount: 2, ...overrides }
}

let router
let wrapper

async function mountAt(path) {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: PostListView },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: { template: '<p />' } },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, { global: { plugins: [router] } })
  await flushPromises()
}

// FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
describe('FR-BOARD-02.4 게시판 목록 화면', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(NOW)
    get.mockReset()
    get.mockResolvedValue(body())
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    vi.useRealTimers()
    vi.restoreAllMocks()
  })

  it.each([
    ['[1][2] page가 없으면 1쪽', '/posts', 1],
    ['[2] page=2147483648이면 1쪽', '/posts?page=2147483648', 1],
    ['[2] page=3이면 3쪽', '/posts?page=3', 3],
  ])('%s으로 GET /posts?page=N을 한 번 보낸다', async (_label, path, expected) => {
    await mountAt(path)

    expect(get).toHaveBeenCalledTimes(1)
    expect(get).toHaveBeenCalledWith('/posts', { params: { page: expected, size: 8 } })
  })

  it('[3] 한 줄: 분류 배지 + 제목 / 회사명 · 상대 날짜(time datetime·title), 줄 전체가 글 링크다', async () => {
    await mountAt('/posts')

    const row = wrapper.findAll('li')[0]
    const link = row.find('a')
    expect(link.attributes('href')).toBe('/posts/1')
    expect(row.find('.post-list-view__badge').text()).toBe('질문')
    expect(row.find('.text-truncate').text()).toBe('글 제목 1')
    expect(row.text()).toContain('우리정보')
    expect(row.text()).toContain('2시간 전')
    const time = row.find('time')
    expect(time.attributes('datetime')).toBe('2026-12-03T08:00:00+09:00')
    expect(time.attributes('title')).toBe('2026.12.03 08:00')
  })

  it('[4] 탈퇴한 글쓴이는 회사명 자리에 「탈퇴한 회원」이 보인다', async () => {
    get.mockResolvedValue(
      body({
        items: [post(1, { author: { companyId: null, companyName: null, withdrawn: true } })],
        totalCount: 1,
      }),
    )
    await mountAt('/posts')

    expect(wrapper.find('li').text()).toContain('탈퇴한 회원')
  })

  it('[5] 제목 아래 줄: 왼쪽 검색창(자리표시·aria-label)과 오른쪽 「전체 1,234」', async () => {
    get.mockResolvedValue(body({ totalCount: 1234 }))
    await mountAt('/posts')

    const input = wrapper.find('input[aria-label="게시판 검색"]')
    expect(input.attributes('placeholder')).toBe('제목·내용 검색')
    expect(wrapper.find('h1').text()).toBe('게시판')
    expect(wrapper.text().replace(/\s+/g, ' ')).toContain('전체 1,234')
  })

  it('[7] 쪽 줄은 총 쪽수가 2 이상일 때만 보인다', async () => {
    get.mockResolvedValue(body({ totalCount: 20 }))
    await mountAt('/posts')
    expect(wrapper.find('.list-pagination').exists()).toBe(false)

    wrapper.unmount()
    get.mockResolvedValue(body({ totalCount: 21 }))
    await mountAt('/posts')
    expect(wrapper.find('.list-pagination').exists()).toBe(true)
  })

  it('[8] 쪽을 바꾸면 주소의 page만 바뀌고, 1쪽은 주소에서 빠지며 다른 query는 남고, 목록 위로 올라간다', async () => {
    const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
    get.mockResolvedValue(body({ totalCount: 100 }))
    await mountAt('/posts?foo=bar&page=2')
    expect(scrollTo).not.toHaveBeenCalled()

    wrapper.findComponent(ListPagination).vm.$emit('update:page', 4)
    await flushPromises()
    expect(router.currentRoute.value.query).toEqual({ foo: 'bar', page: '4' })
    expect(scrollTo).toHaveBeenCalledWith({ top: 0 })

    wrapper.findComponent(ListPagination).vm.$emit('update:page', 1)
    await flushPromises()
    expect(router.currentRoute.value.query).toEqual({ foo: 'bar' })
  })

  it('[9] 불러오는 중에는 줄 자리에 자리 표시가 보이고 건수·쪽 줄은 숨는다', async () => {
    const pending = deferred()
    get.mockReturnValue(pending.promise)
    await mountAt('/posts')

    expect(wrapper.findAll('.v-skeleton-loader').length).toBeGreaterThan(0)
    expect(wrapper.find('li').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('전체')
    expect(wrapper.find('.list-pagination').exists()).toBe(false)

    pending.resolve(body({ totalCount: 100 }))
    await flushPromises()
    expect(wrapper.find('.v-skeleton-loader').exists()).toBe(false)
    expect(wrapper.text()).toContain('전체')
  })

  it('[10] 응답이 뒤집혀 와도 마지막 요청의 응답만 화면에 반영한다', async () => {
    const first = deferred()
    const second = deferred()
    get.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    await mountAt('/posts')
    await router.push('/posts?page=2')
    await flushPromises()
    expect(get).toHaveBeenCalledTimes(2)

    second.resolve(body({ items: [post(22, { title: '둘째 요청의 글' })], totalCount: 1 }))
    await flushPromises()
    first.resolve(body({ items: [post(11, { title: '첫째 요청의 글' })], totalCount: 1 }))
    await flushPromises()

    expect(wrapper.text()).toContain('둘째 요청의 글')
    expect(wrapper.text()).not.toContain('첫째 요청의 글')
  })
})

// FR-BOARD-02.5 분류·검색어를 주소에 남기기 (체크리스트 2~9, 1은 CommunityLayout.spec, 10은 사람 확인)
describe('FR-BOARD-02.5 분류·검색어', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(NOW)
    get.mockReset()
    get.mockResolvedValue(body())
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    vi.useRealTimers()
  })

  const input = () => wrapper.find('input[aria-label="게시판 검색"]')
  async function search(text) {
    await input().setValue(text)
    await input().trigger('keydown.enter')
    await flushPromises()
  }

  it('[2][4][6] 요청에는 정리한 분류·검색어만 싣고, 틀린 분류·101자 검색어는 키를 빼며 주소는 고치지 않는다', async () => {
    await mountAt('/posts?category=QUESTION&keyword=%20%EA%B3%B5%EA%B3%A0%20&page=2')
    expect(get).toHaveBeenLastCalledWith('/posts', {
      params: { page: 2, size: 8, category: 'QUESTION', keyword: '공고' },
    })

    const long = 'a'.repeat(101)
    await router.push(`/posts?category=FREE%20&keyword=${long}`)
    await flushPromises()
    const params = get.mock.lastCall[1].params
    expect(params).toEqual({ page: 1, size: 8 })
    expect(Object.keys(params)).toEqual(['page', 'size'])
    expect(router.currentRoute.value.query).toEqual({ category: 'FREE ', keyword: long })
  })

  it('[3][5] 검색하면 앞뒤 공백을 지운 검색어가 주소에 들어가고 쪽은 빠지며 분류는 남고, 이동은 한 번이다', async () => {
    await mountAt('/posts?category=QUESTION&page=3')
    const push = vi.spyOn(router, 'push')

    await search('  시스템 구축  ')

    expect(push).toHaveBeenCalledTimes(1)
    expect(router.currentRoute.value.query).toEqual({
      category: 'QUESTION',
      keyword: '시스템 구축',
    })
    expect(get).toHaveBeenLastCalledWith('/posts', {
      params: { page: 1, size: 8, category: 'QUESTION', keyword: '시스템 구축' },
    })

    await search('   ')
    expect(router.currentRoute.value.query).toEqual({ category: 'QUESTION' })
  })

  it('[5] 정리한 주소가 지금과 같으면 이동하지 않고 다시 부르지도 않는다', async () => {
    await mountAt('/posts?keyword=abc')
    const push = vi.spyOn(router, 'push')
    get.mockClear()

    await search(' abc ')

    expect(push).not.toHaveBeenCalled()
    expect(get).not.toHaveBeenCalled()
  })

  it('[7] 쪽 줄로 쪽을 바꿔도 분류·검색어가 주소에 남는다', async () => {
    get.mockResolvedValue(body({ totalCount: 100 }))
    await mountAt('/posts?category=FREE&keyword=abc')

    wrapper.findComponent(ListPagination).vm.$emit('update:page', 2)
    await flushPromises()

    expect(router.currentRoute.value.query).toEqual({ category: 'FREE', keyword: 'abc', page: '2' })
  })

  it('[8] 뒤로 가기·앞으로 가기에서 검색창 글자가 주소의 검색어(없으면 빈칸)로 바뀐다', async () => {
    await mountAt('/posts?keyword=abc')
    expect(input().element.value).toBe('abc')

    await search('xyz')
    expect(input().element.value).toBe('xyz')

    router.back()
    await flushPromises()
    expect(input().element.value).toBe('abc')

    await router.push('/posts')
    await flushPromises()
    expect(input().element.value).toBe('')
  })

  it('[8] 검색하지 않고 친 글자는 분류를 바꾸거나 뒤로 가면 주소의 검색어로 돌아간다 (#702 리뷰)', async () => {
    await mountAt('/posts?keyword=abc')
    await router.push('/posts?category=FREE&keyword=abc')
    await flushPromises()

    await input().setValue('xyz')
    await router.push('/posts?category=QUESTION&keyword=abc')
    await flushPromises()
    expect(input().element.value).toBe('abc')

    await input().setValue('xyz')
    router.back()
    await flushPromises()
    expect(input().element.value).toBe('abc')
  })

  it('[9] 분류나 검색어가 있으면 「검색 결과 N」, 없으면(틀린 값 포함) 「전체 N」이다', async () => {
    get.mockResolvedValue(body({ totalCount: 1234 }))
    const text = () => wrapper.text().replace(/\s+/g, ' ')

    await mountAt('/posts?category=FREE')
    expect(text()).toContain('검색 결과 1,234')

    await router.push('/posts?keyword=abc')
    await flushPromises()
    expect(text()).toContain('검색 결과 1,234')

    await router.push('/posts?category=free&keyword=%20')
    await flushPromises()
    expect(text()).toContain('전체 1,234')
    expect(text()).not.toContain('검색 결과')
  })
})

// FR-BOARD-02.6 빈 화면·오류 화면 (체크리스트 1~9, 2는 링크 주소만, 10은 사람 확인)
describe('FR-BOARD-02.6 빈 화면·오류 화면', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(NOW)
    get.mockReset()
    get.mockResolvedValue(body())
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    vi.useRealTimers()
    vi.restoreAllMocks()
  })

  const input = () => wrapper.find('input[aria-label="게시판 검색"]')
  const text = () => wrapper.text().replace(/\s+/g, ' ')
  const button = (label) => wrapper.findAll('button, a').find((el) => el.text() === label)
  const empty = (overrides = {}) => body({ items: [], totalCount: 0, ...overrides })

  it('(02.6)[1][2] 조건 없이 글이 없으면 「아직 글이 없습니다」와 /posts/new로 가는 「첫 글 쓰기」가 보이고 건수는 「전체 0」이다', async () => {
    get.mockResolvedValue(empty())
    await mountAt('/posts')

    expect(text()).toContain('아직 글이 없습니다')
    expect(text()).toContain('전체 0')
    expect(wrapper.find('li').exists()).toBe(false)
    expect(wrapper.find('.list-pagination').exists()).toBe(false)
    const write = button('첫 글 쓰기')
    expect(write.element.tagName).toBe('A')
    expect(write.attributes('href')).toBe('/posts/new')
  })

  // FR-BOARD-02.12: 「검색 초기화」 버튼을 없애 문구만 남는다
  it('(02.6)[3] 2쪽·분류·검색어에서 0건이면 「조건에 맞는 글이 없습니다」만 보이고 「검색 초기화」 버튼은 없다', async () => {
    get.mockResolvedValue(empty({ page: 2 }))
    await mountAt('/posts?category=QUESTION&keyword=abc&page=2')

    expect(text()).toContain('조건에 맞는 글이 없습니다')
    expect(text()).toContain('검색 결과 0')
    expect(text()).not.toContain('아직 글이 없습니다')
    expect(input().element.value).toBe('abc')
    expect(button('검색 초기화')).toBeUndefined()
  })

  it('(02.6)[3] 분류만 있어도 0건이면 「조건에 맞는 글이 없습니다」다', async () => {
    get.mockResolvedValue(empty())
    await mountAt('/posts?category=FREE')

    expect(text()).toContain('조건에 맞는 글이 없습니다')
    expect(button('검색 초기화')).toBeUndefined()
  })

  it('(02.12)[3] 0건에서도 검색 칸이 있고, 비우고 검색하면 검색어만 주소와 요청에서 빠진다', async () => {
    vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
    get.mockResolvedValue(empty())
    await mountAt('/posts?category=FREE&keyword=abc')

    get.mockClear()
    await input().setValue('')
    await wrapper.find('.search-box__btn').trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.fullPath).toBe('/posts?category=FREE')
    expect(get).toHaveBeenLastCalledWith('/posts', {
      params: { page: 1, size: 8, category: 'FREE' },
    })
  })

  it('(02.6)[5][6] 쪽이 넘치면 「이 쪽에는 글이 없습니다」, 쪽 줄 없음, 저절로 이동 없음. 「첫 쪽으로」는 page만 빼고 분류·검색어는 남긴다', async () => {
    const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
    get.mockResolvedValue(body({ items: [], page: 9, totalCount: 45 }))
    await mountAt('/posts?category=FREE&keyword=abc&page=9')

    expect(text()).toContain('이 쪽에는 글이 없습니다')
    expect(text()).toContain('검색 결과 45')
    expect(wrapper.find('.list-pagination').exists()).toBe(false)
    expect(get).toHaveBeenCalledTimes(1)
    expect(router.currentRoute.value.query).toEqual({ category: 'FREE', keyword: 'abc', page: '9' })

    get.mockResolvedValue(body({ totalCount: 45 }))
    await button('첫 쪽으로').trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.query).toEqual({ category: 'FREE', keyword: 'abc' })
    expect(get).toHaveBeenLastCalledWith('/posts', {
      params: { page: 1, size: 8, category: 'FREE', keyword: 'abc' },
    })
    expect(scrollTo).toHaveBeenCalledWith({ top: 0 })
  })

  it('(02.6)[7][9] 실패하면 「글 목록을 불러오지 못했습니다」와 「다시 시도」가 보이고 건수·쪽 줄은 없고 검색창은 남는다', async () => {
    get.mockRejectedValue(new Error('network'))
    await mountAt('/posts')

    expect(text()).toContain('글 목록을 불러오지 못했습니다')
    expect(button('다시 시도').attributes('disabled')).toBeUndefined()
    expect(wrapper.text()).not.toContain('전체')
    expect(wrapper.find('.list-pagination').exists()).toBe(false)
    expect(wrapper.find('li').exists()).toBe(false)
    expect(wrapper.find('h1').text()).toBe('게시판')
    expect(input().exists()).toBe(true)
  })

  it('(02.6)[9] 빈 화면에서도 검색창이 남고 검색할 수 있다', async () => {
    get.mockResolvedValue(empty())
    await mountAt('/posts')

    await input().setValue('abc')
    await input().trigger('keydown.enter')
    await flushPromises()

    expect(router.currentRoute.value.query).toEqual({ keyword: 'abc' })
  })

  it('(02.6)[8] 「다시 시도」: 응답이 올 때까지 오류 안내를 두고 버튼이 막히고, 성공하면 목록이 보인다', async () => {
    get.mockRejectedValueOnce(new Error('500'))
    await mountAt('/posts?category=FREE')
    const pending = deferred()
    get.mockReturnValueOnce(pending.promise)

    await button('다시 시도').trigger('click')
    await flushPromises()

    expect(get).toHaveBeenCalledTimes(2)
    expect(get).toHaveBeenLastCalledWith('/posts', {
      params: { page: 1, size: 8, category: 'FREE' },
    })
    expect(text()).toContain('글 목록을 불러오지 못했습니다')
    expect(button('다시 시도').attributes('disabled')).toBeDefined()
    expect(wrapper.find('li').exists()).toBe(false)

    pending.resolve(body())
    await flushPromises()

    expect(text()).not.toContain('글 목록을 불러오지 못했습니다')
    expect(wrapper.findAll('li')).toHaveLength(2)
  })

  it('(02.6)[8] 「다시 시도」가 또 실패하면 오류 안내가 남고 버튼이 다시 풀린다', async () => {
    get.mockRejectedValue(new Error('500'))
    await mountAt('/posts')
    const pending = deferred()
    get.mockReturnValueOnce(pending.promise)

    await button('다시 시도').trigger('click')
    await flushPromises()
    expect(button('다시 시도').attributes('disabled')).toBeDefined()

    pending.resolve(Promise.reject(new Error('500')))
    await flushPromises()

    expect(text()).toContain('글 목록을 불러오지 못했습니다')
    expect(button('다시 시도').attributes('disabled')).toBeUndefined()
  })

  it('(02.6)[8] 「다시 시도」 중 조건이 바뀌면(뒤로 가기 등) 버튼 막힘을 풀고 새 조건으로 부른다', async () => {
    get.mockRejectedValueOnce(new Error('500'))
    await mountAt('/posts')
    get.mockReturnValueOnce(deferred().promise)
    await button('다시 시도').trigger('click')
    await flushPromises()
    expect(button('다시 시도').attributes('disabled')).toBeDefined()

    get.mockRejectedValueOnce(new Error('500'))
    await router.push('/posts?page=2')
    await flushPromises()

    expect(get).toHaveBeenLastCalledWith('/posts', { params: { page: 2, size: 8 } })
    expect(button('다시 시도').attributes('disabled')).toBeUndefined()
  })
})

// FR-BOARD-04.14 글 목록 댓글 수
describe('FR-BOARD-04.14 글 목록 댓글 수', () => {
  beforeEach(() => get.mockReset())
  afterEach(() => wrapper?.unmount())

  it('[1] 1 이상이면 제목 뒤에 「[3]」처럼 붙고, 0이면 숨긴다', async () => {
    get.mockResolvedValue(
      body({ items: [post(1, { commentCount: 3 }), post(2, { commentCount: 0 })] }),
    )
    await mountAt('/posts')

    const counts = wrapper.findAll('[data-testid="post-comment-count"]')
    expect(counts).toHaveLength(1)
    expect(counts[0].text()).toContain('[3]')
  })

  it('[2] 숫자가 커도 수는 줄어들지 않는 칸에 그대로 보인다', async () => {
    get.mockResolvedValue(body({ items: [post(1, { commentCount: 1000 })] }))
    await mountAt('/posts')

    const count = wrapper.find('[data-testid="post-comment-count"]')
    expect(count.text()).toContain('[1000]')
    expect(count.classes()).toContain('flex-0-0')
  })
})

// FR-BOARD-01.13 화면 분류 4개 (BOARD.md 01.13 수용 기준 3·4)
describe('FR-BOARD-01.13 목록의 분류 이름과 옛 주소', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(NOW)
    get.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    vi.useRealTimers()
    vi.restoreAllMocks()
  })

  it('[3] 줄의 분류 배지는 질문 · 정보 공유 · 입찰 후기 · 자유다', async () => {
    const items = ['QUESTION', 'INFO', 'BID_REVIEW', 'FREE'].map((category, i) =>
      post(i + 1, { category }),
    )
    get.mockResolvedValue(body({ items, totalCount: 4 }))
    await mountAt('/posts')

    expect(wrapper.findAll('li').map((li) => li.find('.post-list-view__badge').text())).toEqual([
      '질문',
      '정보 공유',
      '입찰 후기',
      '자유',
    ])
  })

  it('[4] 옛 주소 ?category=BID_TALK은 분류 없이(전체) 요청하고 주소는 고치지 않는다', async () => {
    get.mockResolvedValue(body())
    await mountAt('/posts?category=BID_TALK')

    expect(get).toHaveBeenCalledTimes(1)
    expect(get).toHaveBeenCalledWith('/posts', { params: { page: 1, size: 8 } })
    expect(router.currentRoute.value.fullPath).toBe('/posts?category=BID_TALK')
  })

  it('[1] 새 값 ?category=INFO는 그 분류로 요청한다', async () => {
    get.mockResolvedValue(body())
    await mountAt('/posts?category=INFO')

    expect(get).toHaveBeenCalledWith('/posts', { params: { page: 1, size: 8, category: 'INFO' } })
  })
})

// FR-BOARD-02.8 (디자이너 검수 2차, 시안 377:6835): 검색창 앞 「제목+내용」, 건수 줄 오른쪽 「최신순」.
// 서버는 제목+본문 검색 · 최신순만 주므로 선택지는 하나씩이고 요청 값은 그대로다.
// FR-MYPAGE-01.16 6번(디자이너 3차 정리): 고를 것이 없는 고르기 상자 두 개를 빼고 「최신순」 작은 글자만 두라는 결정으로
// 첫 테스트의 기대값(고르기 상자 · 선택지)을 「고르기 상자 없음 + 건수 줄 오른쪽 글자」로 고쳤다. 요청 값 테스트는 그대로다.
describe('FR-BOARD-02.8 검색 범위 · 정렬 고르기', () => {
  beforeEach(() => {
    get.mockReset()
    get.mockResolvedValue(body())
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('고르기 상자(select)는 없고, 건수 줄 오른쪽에 「최신순」이 골라진 UiSelect가 있다 (FR-MYPAGE-01.16 6번 → FR-BID-01.39 → 선택지 두 개 FR-BOARD-02.11)', async () => {
    await mountAt('/posts')

    expect(wrapper.find('select').exists()).toBe(false)
    expect(wrapper.find('[data-testid="post-search-scope"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('제목+내용')
    const sort = wrapper.find('.post-list-view__count-row [data-testid="post-sort"]')
    expect(sort.exists()).toBe(true)
    expect(sort.text()).toBe('최신순')
    // FR-BID-01.39: 고를 수 없는 글자(SPAN)에서 UiSelect로 바뀌었다. 요구사항 바뀜(FR-BOARD-02.11): 선택지는 두 개다(아래 02.11 테스트)
    expect(sort.classes()).toContain('ui-select')
  })

  it('검색 요청은 전과 같이 keyword만 보낸다 (범위 · 정렬 값을 보내지 않는다)', async () => {
    await mountAt('/posts')

    await wrapper.find('input').setValue('적격')
    await wrapper.find('.search-box__btn').trigger('click')
    await flushPromises()

    expect(get).toHaveBeenLastCalledWith('/posts', {
      params: { page: 1, size: 8, keyword: '적격' },
    })
  })
})

describe('FR-BOARD-02.11 정렬 「오래된순」', () => {
  beforeEach(() => {
    get.mockReset()
    get.mockResolvedValue(body({ totalCount: 30 }))
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  const sort = () => wrapper.find('[data-testid="post-sort"]')
  const path = () => router.currentRoute.value.fullPath
  const lastParams = () => get.mock.lastCall[1].params
  async function choose(label) {
    await sort().find('.ui-select__field').trigger('click')
    const options = sort().findAll('[role="option"]')
    await options.find((option) => option.text() === label).trigger('click')
    await flushPromises()
  }

  it('선택지는 최신순 · 오래된순이고, 고르면 1쪽부터 주소와 요청이 바뀌며 건수 줄은 「전체 N 건」 그대로다', async () => {
    await mountAt('/posts?page=3')
    await sort().find('.ui-select__field').trigger('click')
    expect(
      sort()
        .findAll('[role="option"]')
        .map((option) => option.text()),
    ).toEqual(['최신순', '오래된순'])
    await sort().find('.ui-select__field').trigger('click')

    const slow = deferred()
    get.mockReturnValueOnce(slow.promise)
    await choose('오래된순')
    expect(path()).toBe('/posts?sort=oldest')
    expect(lastParams()).toEqual({ page: 1, size: 8, sort: 'oldest' })
    expect(sort().text()).toBe('오래된순') // 불러오는 중에도 칸이 남는다
    slow.resolve(body({ totalCount: 30 }))
    await flushPromises()
    expect(wrapper.find('.post-list-view__count').text().replace(/\s+/g, ' ')).toBe('전체 30 건')

    await choose('최신순')
    expect(path()).toBe('/posts')
    expect(lastParams()).toEqual({ page: 1, size: 8 })

    router.back()
    await vi.waitFor(() => expect(path()).toBe('/posts?sort=oldest'))
    await flushPromises()
    expect(sort().text()).toBe('오래된순')
    expect(lastParams().sort).toBe('oldest')
  })

  it('검색하거나 쪽을 넘겨도 고른 정렬이 남는다', async () => {
    await mountAt('/posts?category=FREE&sort=oldest')

    await wrapper.find('input').setValue('abc')
    await wrapper.find('.search-box__btn').trigger('click')
    await flushPromises()
    expect(path()).toBe('/posts?category=FREE&keyword=abc&sort=oldest')

    wrapper.findComponent(ListPagination).vm.$emit('update:page', 2)
    await flushPromises()
    expect(lastParams()).toEqual({
      page: 2,
      size: 8,
      category: 'FREE',
      keyword: 'abc',
      sort: 'oldest',
    })
  })

  it('정렬을 고른 채 0건이어도 「검색 초기화」 버튼이 없고 정렬 칸은 남는다', async () => {
    get.mockResolvedValue(body({ items: [], totalCount: 0 }))
    await mountAt('/posts?keyword=abc&sort=oldest')

    expect(wrapper.text()).toContain('조건에 맞는 글이 없습니다')
    expect(wrapper.findAll('button').map((button) => button.text())).not.toContain('검색 초기화')
    expect(sort().text()).toBe('오래된순')
  })
})
