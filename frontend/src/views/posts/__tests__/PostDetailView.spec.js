// FR-BOARD-02.7 (디자인 시안 v2): 커뮤니티 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, onTestFinished, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import ApiError from '@/api/ApiError'
import { CURRENT_POST_CATEGORY_KEY } from '@/utils/communityLayout'
import PostDetailView from '@/views/posts/PostDetailView.vue'
import viewSource from '@/views/posts/PostDetailView.vue?raw'

// FR-BOARD-01.7 `/posts/:postId` 글 보기 화면 (체크리스트 1~11, 12는 사람 확인)
// http 모듈만 목이다: api/posts.js와 화면을 함께 거쳐 GET /posts/{postId} 요청을 본다.
// 라우터는 메모리 기록의 실제 vue-router이다. 목록에서 왔는지는 window.history.state.back으로 판단한다.
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const get = vi.mocked(http.get)

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function post(overrides = {}) {
  return {
    postId: 7,
    category: 'QUESTION',
    title: '적격심사 서류 중 실적증명은 어디서 떼나요?',
    content: '처음으로 적격심사 대상 공고에 들어가 보려고 합니다.\n<b>굵게</b>',
    author: { companyId: 3, companyName: '(주)한빛소프트', withdrawn: false },
    mine: false,
    createdAt: '2026-12-04T14:20:00+09:00',
    updatedAt: '2026-12-04T14:20:00+09:00',
    ...overrides,
  }
}

function apiError(status, code = 'X') {
  return new ApiError({ code, message: '개발자용', status })
}

let router
let wrapper

async function mountAt(path, provide = {}) {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/posts', name: 'posts', component: { template: '<p>목록</p>' } },
      { path: '/posts/:postId(\\d+)', name: 'post-detail', component: PostDetailView },
      { path: '/posts/:postId(\\d+)/edit', name: 'post-edit', component: { template: '<p />' } },
    ],
  })
  await router.push(path)
  wrapper = mount(RouterView, {
    global: { plugins: [router], provide, stubs: { PostComments: true } },
  })
  await flushPromises()
}

const norm = (text) => text.replace(/\s+/g, ' ').trim()
// 칸 사이 간격은 CSS 여백이라 글자에는 공백이 없다. 공백을 모두 빼고 비교한다.
const compact = (text) => text.replace(/\s+/g, '')
const button = (label) => wrapper.findAll('.v-btn').find((b) => b.text() === label)

describe('FR-BOARD-01.7 글 보기 화면', () => {
  beforeEach(() => {
    get.mockReset()
    get.mockResolvedValue(post())
    window.history.replaceState(null, '')
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('[1] GET /posts/7을 한 번 보내고(로그인 없이), 기다리는 동안 자리 표시가 보이며, 틀 밖(inject 없음)에서도 오류가 없다', async () => {
    const pending = deferred()
    get.mockReturnValue(pending.promise)

    await mountAt('/posts/7')

    expect(get).toHaveBeenCalledTimes(1)
    expect(get).toHaveBeenCalledWith('/posts/7')
    expect(wrapper.find('[role="status"]').text()).toBe('글을 불러오는 중입니다')
    expect(wrapper.find('article').exists()).toBe(false)

    pending.resolve(post())
    await flushPromises()
    expect(wrapper.find('article').exists()).toBe(true)
  })

  it('[2][10][11] 머리: h1 「게시판」, 「[질문] 제목」, 「작성 회사명 | 작성일 2026.12.04 14:20」, 본문은 글자, 분류를 틀에 알린다', async () => {
    const notify = vi.fn()

    await mountAt('/posts/7', { [CURRENT_POST_CATEGORY_KEY]: notify })

    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['게시판'])
    expect(norm(wrapper.find('h2').text())).toBe(
      '[질문] 적격심사 서류 중 실적증명은 어디서 떼나요?',
    )
    // FR-BOARD-02.8 (디자이너 검수 2차): 구분 글자만 「|」 → 「·」로 바뀜. 「작성」 · 「작성일」은 화면 읽기용으로 그대로 있다
    expect(compact(wrapper.find('p.post-detail-view__meta').text())).toBe(
      '작성(주)한빛소프트·작성일2026.12.0414:20',
    )
    const time = wrapper.find('time')
    expect(time.attributes('datetime')).toBe('2026-12-04T14:20:00+09:00')
    expect(time.text()).toBe('2026.12.04 14:20')
    // 본문은 글자로만 보이고 새 태그가 생기지 않는다
    expect(wrapper.find('.post-detail-view__content').text()).toContain('<b>굵게</b>')
    expect(wrapper.find('.post-detail-view__content b').exists()).toBe(false)
    expect(notify).toHaveBeenCalledTimes(1)
    expect(notify).toHaveBeenCalledWith('QUESTION')
  })

  it('[3] 탈퇴한 회원이면 「탈퇴한 회원」, 수정 시각이 뒤일 때만 「수정됨」이 붙는다', async () => {
    get.mockResolvedValue(
      post({
        author: { companyId: null, companyName: null, withdrawn: true },
        updatedAt: '2026-12-04T14:21:00+09:00',
      }),
    )
    await mountAt('/posts/7')

    const meta = compact(wrapper.find('p.post-detail-view__meta').text())
    // FR-BOARD-02.8: 구분 글자만 「|」 → 「·」 (모양 변경)
    expect(meta).toBe('작성탈퇴한회원·작성일2026.12.0414:20·수정됨')
    wrapper.unmount()

    // 같은 시각이면 문자열 모양이 달라도 「수정됨」이 없다
    get.mockResolvedValue(post({ updatedAt: '2026-12-04T05:20:00Z' }))
    await mountAt('/posts/7')
    expect(wrapper.find('p.post-detail-view__meta').text()).not.toContain('수정됨')
  })

  it('[4] 내 글이면 「수정」(/posts/7/edit 링크)·「삭제」가 보이고 삭제를 누르면 글 보기에 머문 채 확인 창이 열리며(01.11), 남의 글이면 둘 다 없다', async () => {
    // jsdom에는 visualViewport가 없다. 「삭제」가 여는 확인 창(v-dialog)이 쓰므로 빈 구현으로 채운다 (ConfirmDialog.spec.js와 같다, 01.11).
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener() {},
      removeEventListener() {},
    })
    onTestFinished(() => vi.unstubAllGlobals())
    get.mockResolvedValue(post({ mine: true }))
    await mountAt('/posts/7')

    expect(button('수정').attributes('href')).toBe('/posts/7/edit')
    await button('삭제').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.fullPath).toBe('/posts/7')
    expect(get).toHaveBeenCalledTimes(1)
    expect(wrapper.find('article').exists()).toBe(true)
    wrapper.unmount()

    get.mockResolvedValue(post({ mine: false }))
    await mountAt('/posts/7')
    expect(button('수정')).toBeUndefined()
    expect(button('삭제')).toBeUndefined()
    expect(button('목록')).toBeDefined()
  })

  it('[5] 같은 사이트의 목록(/posts?page=2)에서 왔으면 「목록」이 router.back()이다', async () => {
    window.history.replaceState({ back: '/posts?page=2' }, '')
    await mountAt('/posts/7')
    const back = vi.spyOn(router, 'back').mockImplementation(() => {})
    const push = vi.spyOn(router, 'push')

    await button('목록').trigger('click')

    expect(back).toHaveBeenCalledTimes(1)
    expect(push).not.toHaveBeenCalled()
  })

  it('[5] 바로 열었거나 다른 글·화면에서 왔으면 「목록」이 /posts로 간다', async () => {
    window.history.replaceState({ back: '/posts/3' }, '')
    await mountAt('/posts/7')
    const back = vi.spyOn(router, 'back').mockImplementation(() => {})

    await button('목록').trigger('click')
    await flushPromises()

    expect(back).not.toHaveBeenCalled()
    expect(router.currentRoute.value.fullPath).toBe('/posts')
  })

  it('[6][9] 404와 400(/posts/0 포함)이면 「글을 찾을 수 없습니다」와 /posts로 가는 「목록」 버튼이다', async () => {
    get.mockRejectedValue(apiError(404, 'POST_NOT_FOUND'))
    await mountAt('/posts/0')

    expect(get).toHaveBeenCalledWith('/posts/0')
    expect(wrapper.text()).toContain('글을 찾을 수 없습니다')
    expect(wrapper.text()).not.toContain('불러오지 못했어요')
    expect(button('목록').attributes('href')).toBe('/posts')
    expect(button('다시 시도')).toBeUndefined()
    wrapper.unmount()

    get.mockRejectedValue(apiError(400, 'INVALID_INPUT'))
    await mountAt('/posts/99999999999999999999')
    expect(wrapper.text()).toContain('글을 찾을 수 없습니다')
  })

  it('[7] 5xx·네트워크 실패면 「글을 불러오지 못했습니다」와 「다시 시도」이고, 누르면 다시 요청해 글을 보인다', async () => {
    get.mockRejectedValueOnce(apiError(500, 'INTERNAL_ERROR'))
    await mountAt('/posts/7')

    expect(wrapper.find('[role="alert"]').text()).toBe('글을 불러오지 못했습니다')
    expect(wrapper.text()).not.toContain('글을 찾을 수 없습니다')
    expect(get).toHaveBeenCalledTimes(1)

    get.mockRejectedValueOnce(new ApiError({ code: 'NETWORK_ERROR', message: '끊김' }))
    await button('다시 시도').trigger('click')
    await flushPromises()
    expect(get).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[role="alert"]').text()).toBe('글을 불러오지 못했습니다')

    await button('다시 시도').trigger('click')
    await flushPromises()
    expect(get).toHaveBeenCalledTimes(3)
    expect(wrapper.find('article').exists()).toBe(true)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  it('[8] 글 번호가 바뀌면 다시 부르고, 늦게 온 앞 글의 응답은 버린다', async () => {
    const first = deferred()
    const second = deferred()
    get.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    const notify = vi.fn()
    await mountAt('/posts/7', { [CURRENT_POST_CATEGORY_KEY]: notify })

    await router.push('/posts/8')
    await flushPromises()
    expect(get).toHaveBeenCalledTimes(2)
    expect(get).toHaveBeenLastCalledWith('/posts/8')

    second.resolve(post({ postId: 8, category: 'FREE', title: '여덟 번째 글' }))
    await flushPromises()
    first.resolve(post({ postId: 7, category: 'INFO', title: '일곱 번째 글' }))
    await flushPromises()

    expect(norm(wrapper.find('h2').text())).toBe('[자유] 여덟 번째 글')
    expect(notify).toHaveBeenCalledTimes(1)
    expect(notify).toHaveBeenCalledWith('FREE')
  })
})

describe('FR-BOARD-01.8 본문 글자·줄바꿈·링크', () => {
  beforeEach(() => {
    get.mockReset()
    window.history.replaceState(null, '')
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('[1][2] 태그·엔티티는 글자 그대로이고, 줄바꿈·빈 줄·연속·앞뒤 공백이 원문과 같으며 pre-wrap이다', async () => {
    const content = '  앞 공백\r\n\n둘째   줄  <script>alert(1)</script> &lt;b&gt;  '
    get.mockResolvedValue(post({ content }))

    await mountAt('/posts/7')

    const body = wrapper.find('.post-detail-view__content')
    expect(body.element.textContent).toBe(content)
    expect(body.find('script').exists()).toBe(false)
    expect(body.find('*').exists()).toBe(false)
    // 테스트 환경은 scoped CSS를 적용하지 않으므로 소스의 규칙으로 본다
    expect(viewSource).toMatch(/\.post-detail-view__content\s*\{[^}]*white-space:\s*pre-wrap/)
  })

  it('[3][4][5][6] 화면의 http(s) 주소만 새 창 링크이고 끝 글자·앞뒤 글자는 링크 밖이며, 링크 앞뒤 공백도 원문 그대로다', async () => {
    const content = '가 (https://a.com/x?q=1). javascript:alert(1) www.b.com\n  HTTP://C.com  끝'
    get.mockResolvedValue(post({ content }))

    await mountAt('/posts/7')

    const body = wrapper.find('.post-detail-view__content')
    const links = body.findAll('a')
    expect(links.map((a) => a.text())).toEqual(['https://a.com/x?q=1', 'HTTP://C.com'])
    expect(links.map((a) => a.attributes('href'))).toEqual(['https://a.com/x?q=1', 'HTTP://C.com'])
    for (const a of links) {
      expect(a.attributes('target')).toBe('_blank')
      expect(a.attributes('rel')).toBe('noopener noreferrer')
    }
    expect(body.element.textContent).toBe(content)
  })
})

// FR-BOARD-01.13 화면 분류 4개 (BOARD.md 01.13 수용 기준 3)
describe('FR-BOARD-01.13 글 보기 머리의 분류 이름', () => {
  beforeEach(() => {
    get.mockReset()
    window.history.replaceState(null, '')
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it.each([
    ['QUESTION', '질문'],
    ['INFO', '정보 공유'],
    ['BID_REVIEW', '입찰 후기'],
    ['FREE', '자유'],
  ])('%s 글의 머리는 「[%s] 제목」이고 틀에 그 값을 알린다', async (category, label) => {
    const notify = vi.fn()
    get.mockResolvedValue(post({ category, title: '제목' }))

    await mountAt('/posts/7', { [CURRENT_POST_CATEGORY_KEY]: notify })

    expect(norm(wrapper.find('h2').text())).toBe(`[${label}] 제목`)
    expect(notify).toHaveBeenCalledWith(category)
  })
})

// FR-BOARD-02.8 (디자이너 검수 2차, 시안 377:7024): 분류 칩 · 버튼 자리
describe('FR-BOARD-02.8 글 상세 머리 · 버튼 자리', () => {
  beforeEach(() => {
    get.mockReset()
    window.history.replaceState(null, '')
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  // FR-BOARD-01.14 C2: 02.8 3번(수정 · 삭제는 본문 아래 왼쪽, 「목록」은 댓글 아래 맨 오른쪽)이 바뀌어, 세 버튼이 댓글 아래 한 줄이다
  it('분류는 칩이고, 수정 · 삭제 · 「목록」은 모두 댓글 뒤 맨 아래 한 줄에 있다', async () => {
    get.mockResolvedValue(post({ mine: true }))
    await mountAt('/posts/7')

    expect(wrapper.find('h2 .ui-chip').text()).toBe('[질문]')
    const html = wrapper.find('article').html()
    const comments = html.indexOf('post-comments')
    const owner = html.indexOf('data-testid="post-owner-actions"')
    const list = html.indexOf('data-testid="post-list-action"')
    expect(owner).toBeGreaterThan(-1)
    expect(comments).toBeLessThan(owner)
    expect(owner).toBeLessThan(list)
    expect(norm(wrapper.find('[data-testid="post-owner-actions"]').text())).toBe('수정 삭제')
    expect(wrapper.find('[data-testid="post-list-action"]').text()).toBe('목록')
  })

  // FR-BID-01.38 P7: 목록 · 수정 · 삭제는 모두 보조 버튼(outlined, 전역 G3 규칙으로 테두리 없는 --bg 바탕), 채운 검은 버튼이 아니다
  it('P7 글 상세의 「수정」 · 「삭제」 · 「목록」과 글이 없을 때의 「목록」은 보조(outlined) 버튼이다', async () => {
    get.mockResolvedValue(post({ mine: true }))
    await mountAt('/posts/7')
    for (const name of ['수정', '삭제', '목록']) {
      expect(button(name).classes()).toContain('v-btn--variant-outlined')
    }
    wrapper.unmount()

    get.mockRejectedValue(apiError(404, 'POST_NOT_FOUND'))
    await mountAt('/posts/0')
    expect(button('목록').classes()).toContain('v-btn--variant-outlined')
    expect(button('목록').classes()).not.toContain('bg-grey-darken-4')
  })

  // FR-BOARD-01.14 C1: 테스트 환경은 scoped CSS를 적용하지 않으므로 칸 모양은 클래스와 소스의 규칙으로 본다
  it('[01.14 C1] 제목 칸은 민트 바탕 · 테두리 없음이고 분류 칩은 흰 바탕 + 청록 글자다', async () => {
    get.mockResolvedValue(post())
    await mountAt('/posts/7')

    const head = wrapper.get('.post-detail-view__head')
    expect(head.find('h2 .post-detail-view__category').exists()).toBe(true)
    expect(viewSource).toMatch(/\.post-detail-view__head\s*\{[^}]*background:\s*var\(--teal-50\)/)
    expect(viewSource).not.toMatch(/\.post-detail-view__head\s*\{[^}]*border/)
    expect(viewSource).toMatch(
      /\.post-detail-view__head \.post-detail-view__category\s*\{[^}]*background:\s*var\(--white\)[^}]*color:\s*var\(--accent-deep\)/,
    )
  })

  it('[01.14 C2] 버튼 순서는 수정 · 삭제 · 목록, 모두 작은 보조(G3) 버튼이고 남의 글에는 「목록」만 있다', async () => {
    get.mockResolvedValue(post({ mine: true }))
    await mountAt('/posts/7')

    const row = wrapper.get('[data-testid="post-actions"]')
    const names = row.findAll('.v-btn').map((b) => b.text())
    expect(names).toEqual(['수정', '삭제', '목록'])
    for (const b of row.findAll('.v-btn')) {
      expect(b.classes()).toContain('v-btn--variant-outlined')
      expect(b.classes()).toContain('v-btn--size-small')
    }
    wrapper.unmount()

    get.mockResolvedValue(post({ mine: false }))
    await mountAt('/posts/7')
    expect(wrapper.findAll('[data-testid="post-actions"] .v-btn').map((b) => b.text())).toEqual([
      '목록',
    ])
    expect(wrapper.find('[data-testid="post-owner-actions"]').exists()).toBe(false)
  })
})
