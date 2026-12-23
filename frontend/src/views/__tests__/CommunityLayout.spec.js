import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { h, inject } from 'vue'
import { RouterView, createMemoryHistory, createRouter, useRoute } from 'vue-router'

import { refresh } from '@/api/auth'
import router from '@/router'
import CommunityLayout from '@/views/CommunityLayout.vue'
import { CURRENT_POST_CATEGORY_KEY } from '@/utils/communityLayout'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

const originalWidth = window.innerWidth
// Vuetify display는 창 너비와 resize 이벤트를 따른다 (AppHeader.spec.js와 같은 방식).
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

let wrapper
async function mountAt(path, width = 1280) {
  await setWidth(width)
  await router.push(path)
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const lnb = () => wrapper.find('nav[aria-label="커뮤니티"]')
const tabs = () => wrapper.find('nav[aria-label="커뮤니티 메뉴"]')
const chips = () => wrapper.find('nav[aria-label="게시판 분류"]') // FR-MYPAGE-01.32: 분류 칩은 탭과 따로다
const crumbs = () => wrapper.find('nav[aria-label="경로"]')
// 분류 링크(전체·질문·정보 공유·입찰 후기·자유, FR-BOARD-01.13)와 지금 표시된 것
const categoryLinks = (root) =>
  root
    .findAll('a')
    .filter((a) => ['전체', '질문', '정보 공유', '입찰 후기', '자유'].includes(a.text()))
const marked = (root) =>
  categoryLinks(root)
    .filter((a) => a.attributes('aria-current'))
    .map((a) => a.text())
// FR-BOARD-01.15 2번: 분류를 고른 목록의 「글쓰기」는 /posts/new?category=값이라 href 앞부분으로 찾는다
const writeLinks = () => wrapper.findAll('a[href^="/posts/new"]')

describe('FR-BOARD-01.6 커뮤니티 틀', () => {
  beforeEach(() => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
  })
  afterEach(async () => {
    wrapper?.unmount()
    wrapper = undefined
    await router.replace('/')
    await setWidth(originalWidth)
  })

  // FR-BOARD-02.7 (디자인 시안 v2, D-95 2절): LNB 폭이 1440 기준 두 단계(--lnb-width 240 · 200)가 되어 style 폭 200 대신
  // community-layout__side 상자 안에 LNB가 있는지 확인하고, 이용 안내 문구를 하십시오체(보여요 → 보입니다)로 고침. 순서 확인은 그대로다.
  it('[1][2] 960px 이상: 폭 --lnb-width LNB가 커뮤니티 → 게시판(전체·질문·정보 공유·입찰 후기·자유) → 기관 리뷰 → 이용 안내 순서로 있고 위쪽 탭은 없다', async () => {
    await mountAt('/posts', 1280)

    expect(lnb().element.closest('.community-layout__side')).not.toBeNull()
    expect(tabs().exists()).toBe(false)
    // 띠 설명(「…기관 리뷰를 확인합니다」)이 위에 생겨 순서는 LNB 상자 글자에서 본다
    const text = wrapper.find('.community-layout__side').text().replace(/\s+/g, ' ')
    const order = [
      '커뮤니티',
      '게시판',
      '전체',
      '질문',
      '정보 공유',
      '입찰 후기',
      '자유',
      '기관 리뷰',
      '이용 안내',
      '글에는 회사명이 보입니다',
    ].map((word) => text.indexOf(word))
    expect(order.every((at) => at >= 0)).toBe(true)
    expect(order).toEqual([...order].sort((a, b) => a - b))
  })

  it('[3] 분류 링크는 전체 /posts, 나머지는 /posts?category=값이다', async () => {
    await mountAt('/posts', 1280)

    expect(categoryLinks(lnb()).map((a) => [a.text(), a.attributes('href')])).toEqual([
      ['전체', '/posts'],
      ['질문', '/posts?category=QUESTION'],
      ['정보 공유', '/posts?category=INFO'],
      ['입찰 후기', '/posts?category=BID_REVIEW'],
      ['자유', '/posts?category=FREE'],
    ])
  })

  it('[4] 목록: 주소의 category 분류에 aria-current가 붙고, 소문자·틀린 값이면 「전체」다', async () => {
    await mountAt('/posts?category=QUESTION')
    expect(marked(lnb())).toEqual(['질문'])

    await router.push('/posts?category=free')
    await flushPromises()
    expect(marked(lnb())).toEqual(['전체'])

    // FR-BOARD-01.13 [4] 옛 값 BID_TALK도 「전체」이고 주소는 그대로다
    await router.push('/posts?category=BID_TALK')
    await flushPromises()
    expect(marked(lnb())).toEqual(['전체'])
    expect(router.currentRoute.value.fullPath).toBe('/posts?category=BID_TALK')

    await router.push('/posts?category=BID_REVIEW')
    await flushPromises()
    expect(marked(lnb())).toEqual(['입찰 후기'])
  })

  // FR-BOARD-01.15 2번: 글쓰기 화면도 LNB 지금 항목이 보인다(주소 분류 없으면 「전체」). 마지막 기대값 [] → ['전체'].
  it('[4] 글 보기는 그 글의 분류(자식이 알림)를 표시하고, 다른 글(/posts/1 → /posts/2)에서는 지우며, 글쓰기 화면은 「전체」다', async () => {
    // 01.7이 부르는 방식 그대로 inject한 함수를 부르는 자식으로 확인한다.
    // 1번 글에서만 알린다: 2번 글은 (새 글을 불러오는 동안) 아직 알리지 않았으므로 앞 글의 분류가 남으면 안 된다.
    const Child = {
      setup() {
        if (useRoute().params.postId === '1') inject(CURRENT_POST_CATEGORY_KEY)('QUESTION')
        return () => h('h1', '글 보기')
      },
    }
    const page = { render: () => h('h1', '쓰기') }
    const testRouter = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          path: '/posts',
          component: CommunityLayout,
          children: [
            { path: '', name: 'posts', component: page },
            { path: ':postId(\\d+)', name: 'post-detail', component: Child },
            { path: 'new', name: 'post-new', component: page },
          ],
        },
      ],
    })
    await setWidth(1280)
    await testRouter.push('/posts/1')
    wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [testRouter] } })
    await flushPromises()
    expect(marked(lnb())).toEqual(['질문'])

    await testRouter.push('/posts/2')
    await flushPromises()
    expect(testRouter.currentRoute.value.name).toBe('post-detail')
    expect(marked(lnb())).toEqual([])
    expect(wrapper.findAll('[aria-current]')).toHaveLength(0)

    await testRouter.push('/posts/new')
    await flushPromises()
    expect(marked(lnb())).toEqual(['전체'])
  })

  it('[5] 「기관 리뷰」(FR-REVIEW-06)를 누르면 기관 리뷰 탭이 열리고 분류 표시·글쓰기가 사라진다', async () => {
    await mountAt('/posts')

    const review = lnb()
      .findAll('a')
      .find((el) => el.text() === '기관 리뷰')
    expect(review.attributes('href')).toBe('/posts?tab=reviews')
    await review.trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.fullPath).toBe('/posts?tab=reviews')
    expect(wrapper.find('h1').text()).toBe('기관 리뷰')
    expect(marked(lnb())).toEqual([])
    expect(writeLinks()).toHaveLength(0)
  })

  // FR-BOARD-02.9 M6: LNB 아래 「글쓰기」를 없앴다. 목록 건수 줄의 버튼 하나만 남는다 (글 보기에는 없음)
  it('[6] 「글쓰기」는 LNB에 없고 목록 건수 줄에만 하나 있으며, 글 보기·글쓰기·고치기에는 없다', async () => {
    await mountAt('/posts')
    expect(writeLinks()).toHaveLength(1)
    expect(wrapper.find('.community-layout__side a[href="/posts/new"]').exists()).toBe(false)
    expect(writeLinks()[0].element.closest('.post-list-view__count-row')).not.toBeNull()

    await router.push('/posts/12')
    await flushPromises()
    expect(writeLinks()).toHaveLength(0)

    await router.push('/posts/new')
    await flushPromises()
    expect(writeLinks()).toHaveLength(0)

    await router.push('/posts/12/edit')
    await flushPromises()
    expect(writeLinks()).toHaveLength(0)
  })

  it('[6] 라우트(실제 router): 비로그인으로 /posts/new에 가면 /login?redirect=/posts/new로 가고, /posts/abc는 없는 주소다', async () => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))

    await router.push('/posts/new')
    expect(router.currentRoute.value.path).toBe('/login')
    expect(router.currentRoute.value.query.redirect).toBe('/posts/new')

    await router.push('/posts/abc')
    expect(router.currentRoute.value.name).toBe('not-found')
  })

  // 요구사항 바뀜(FR-BOARD-02.11): 경로 줄을 모든 커뮤니티 화면에서 없앴다. 아래 [8] 두 개는 없다는 확인으로 고쳤다.
  it('[8] 경로 줄이 없다: 목록 · 글쓰기 · 글 수정에서 본문의 첫 요소는 안쪽 화면이다', async () => {
    await mountAt('/posts')
    for (const [path, title] of [
      ['/posts', '게시판'],
      ['/posts/new', '글쓰기'],
      ['/posts/12/edit', '글 수정'],
    ]) {
      await router.push(path)
      await flushPromises()
      expect([path, crumbs().exists()]).toEqual([path, false])
      const first = wrapper.find('.community-layout__main').element.firstElementChild
      expect(first.querySelector('h1').textContent).toBe(title)
    }
  })

  it('[8] 경로 줄이 없다(글 보기): 본문의 첫 요소는 글 화면이다', async () => {
    const page = { render: () => h('h1', '글 보기') }
    const testRouter = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          path: '/posts',
          component: CommunityLayout,
          children: [{ path: ':postId(\\d+)', name: 'post-detail', component: page }],
        },
      ],
    })
    await setWidth(1280)
    await testRouter.push('/posts/12')
    wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [testRouter] } })
    await flushPromises()

    expect(crumbs().exists()).toBe(false)
    const main = wrapper.find('.community-layout__main').element
    expect([...main.children].map((el) => el.textContent)).toEqual(['글 보기'])
  })

  it('[FR-MYPAGE-01.32] 960px 미만: 탭 → 분류 칩 → 건수 줄 순서이고(제목 「게시판」은 눈에만 숨김) 칩은 글 상세 · 글쓰기 · 글 수정에는 없다', async () => {
    await mountAt('/posts', 600)

    // 요구사항 바뀜(FR-BOARD-02.11): 탭 위에 있던 경로 줄이 없어 탭이 맨 위다. 탭과 이름이 같은 제목은 읽기 프로그램에만 남는다
    expect(crumbs().exists()).toBe(false)
    expect(tabs().element.previousElementSibling).toBeNull()
    const nav = chips().element
    const title = nav.previousElementSibling
    expect(title.querySelector('h1').textContent).toBe('게시판')
    expect(title.classList.contains('d-sr-only')).toBe(true)
    expect(nav.nextElementSibling.classList.contains('post-list-view__count-row')).toBe(true)
    expect(tabs().find('ul').exists()).toBe(false)

    for (const path of ['/posts/12', '/posts/new', '/posts/12/edit']) {
      await router.push(path)
      await flushPromises()
      expect([path, chips().exists()]).toEqual([path, false])
    }
  })

  it('[FR-MYPAGE-01.32] 기관 리뷰: 경로 줄이 없고 960px 미만에서 제목은 눈에만 숨으며, 글쓰기 제목은 숨지 않는다', async () => {
    await mountAt('/posts?tab=reviews', 600)
    // 요구사항 바뀜(FR-BOARD-02.11): 960px 미만에도 경로 줄이 없다
    expect(crumbs().exists()).toBe(false)
    expect(tabs().element.previousElementSibling).toBeNull()
    expect(wrapper.find('h1').text()).toBe('기관 리뷰')
    expect(wrapper.find('h1').classes()).toContain('d-sr-only')
    expect(wrapper.find('h1').attributes('tabindex')).toBe('-1')

    await router.push('/posts/new')
    await flushPromises()
    expect(wrapper.find('h1').element.closest('.d-sr-only')).toBeNull()

    await router.push('/posts?tab=reviews')
    await setWidth(960)
    await flushPromises()
    expect(crumbs().exists()).toBe(false)
    expect(wrapper.find('h1').classes()).not.toContain('d-sr-only')
    expect(wrapper.find('.community-layout__guide').text()).toContain(
      '한 기관에 리뷰는 1개만 쓸 수 있습니다',
    )
  })

  it('[9][10] 960px 미만: LNB 없이 위쪽 탭(게시판 · 기관 리뷰)과 분류 칩이 나오고, 「글쓰기」는 건수 줄 버튼 하나뿐이고(제목 줄에는 없음) 글쓰기 화면에서는 없다', async () => {
    await mountAt('/posts?category=FREE', 600)

    expect(lnb().exists()).toBe(false)
    expect(tabs().text()).toContain('게시판')
    expect(tabs().find('a[href="/posts?tab=reviews"]').text()).toBe('기관 리뷰')
    // 요구사항 바뀜(FR-MYPAGE-01.32): 분류 칩은 탭 안이 아니라 목록 화면에 있다
    expect(categoryLinks(chips()).map((a) => a.text())).toEqual([
      '전체',
      '질문',
      '정보 공유',
      '입찰 후기',
      '자유',
    ])
    expect(marked(chips())).toEqual(['자유'])
    // FR-BOARD-02.9 M6: 600 미만 제목 줄 「글쓰기」는 없애고 목록 건수 줄 버튼 하나만 남는다
    const write = writeLinks()
    expect(write).toHaveLength(1)
    expect(write[0].element.closest('.post-list-view__count-row')).not.toBeNull()
    expect(write[0].element.parentElement.querySelector('h1')).toBeNull()

    await router.push('/posts/new')
    await flushPromises()
    expect(writeLinks()).toHaveLength(0)
    expect(chips().exists()).toBe(false) // 요구사항 바뀜(FR-MYPAGE-01.32): 글쓰기에는 칩이 없다
  })

  it('[11] 틀은 h1·document.title을 정하지 않고, h1은 안쪽 화면의 것 하나뿐이다', async () => {
    document.title = '원래 제목'
    await mountAt('/posts/new')

    const headings = wrapper.findAll('h1')
    expect(headings.map((h) => h.text())).toEqual(['글쓰기'])
    expect(document.title).toBe('원래 제목')
  })
})

describe('FR-BOARD-02.5 분류 링크의 검색어', () => {
  beforeEach(() => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
  })
  afterEach(async () => {
    wrapper?.unmount()
    wrapper = undefined
    await router.replace('/')
    await setWidth(originalWidth)
  })

  const hrefs = (root) => categoryLinks(root).map((a) => [a.text(), a.attributes('href')])

  it('[1][8] 목록에서는 LNB·360 칩의 분류 링크에 정리한 검색어가 붙고(쪽은 빠짐, 「전체」는 category 빠짐), 글쓰기 화면에서는 분류만이다', async () => {
    await mountAt('/posts?category=FREE&keyword=%20%EA%B3%B5%EA%B3%A0%20&page=3', 1280)

    expect(hrefs(lnb())).toEqual([
      ['전체', '/posts?keyword=%EA%B3%B5%EA%B3%A0'],
      ['질문', '/posts?category=QUESTION&keyword=%EA%B3%B5%EA%B3%A0'],
      ['정보 공유', '/posts?category=INFO&keyword=%EA%B3%B5%EA%B3%A0'],
      ['입찰 후기', '/posts?category=BID_REVIEW&keyword=%EA%B3%B5%EA%B3%A0'],
      ['자유', '/posts?category=FREE&keyword=%EA%B3%B5%EA%B3%A0'],
    ])

    await router.push('/posts?keyword=abc')
    await flushPromises()
    expect(marked(lnb())).toEqual(['전체'])
    expect(hrefs(lnb())[4]).toEqual(['자유', '/posts?category=FREE&keyword=abc'])

    await setWidth(360)
    await flushPromises()
    expect(hrefs(chips())[1]).toEqual(['질문', '/posts?category=QUESTION&keyword=abc'])

    // 요구사항 바뀜(FR-MYPAGE-01.32): 글쓰기 화면의 360에는 칩이 없어 분류만인지는 LNB에서 본다
    await router.push('/posts/new?keyword=abc')
    await setWidth(1280)
    await flushPromises()
    expect(hrefs(lnb())[1]).toEqual(['질문', '/posts?category=QUESTION'])
  })

  it('[FR-BOARD-02.11] 고른 정렬도 LNB · 360 칩의 분류 링크에 붙고, 모르는 정렬 값은 붙지 않는다', async () => {
    await mountAt('/posts?keyword=abc&sort=oldest&page=2', 1280)
    expect(hrefs(lnb())[0]).toEqual(['전체', '/posts?keyword=abc&sort=oldest'])
    expect(hrefs(lnb())[1]).toEqual(['질문', '/posts?category=QUESTION&keyword=abc&sort=oldest'])

    await setWidth(360)
    await flushPromises()
    expect(hrefs(chips())[4]).toEqual(['자유', '/posts?category=FREE&keyword=abc&sort=oldest'])

    await router.push('/posts?sort=popular')
    await flushPromises()
    expect(hrefs(chips())[4]).toEqual(['자유', '/posts?category=FREE'])
  })
})
