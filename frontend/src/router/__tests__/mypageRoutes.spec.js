// FR-USER-02.11 (디자인 시안 v2): 계정 화면 문구를 하십시오체로 바꿔(…요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MYPAGE-01.8(12/08): 확정 시안 C1에 맞춰 제목 · 문구 · 순서만 고쳤다 (「입찰 관리」→「입찰 현황」, 「찜한 공고 진행 · N건」→「찜한 공고 진행 N건」,
// 「입찰 보드 열기 →」→「입찰 진행 보드 열기 ›」, 「찜한 공고 · 마감순」→「· 마감 임박순」, 「전체 보기 →」→「전체 보기 ›」, 찜한 공고 구역은 두 박스 뒤로). 부르는 값 · 링크 주소는 그대로.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { RouterView } from 'vue-router'

import { login, refresh } from '@/api/auth'
import { getMe } from '@/api/members'
import { getWatches } from '@/api/watches'
import router from '@/router'
import LoginView from '@/views/LoginView.vue'
import MyPageSummaryView from '@/views/MyPageSummaryView.vue'
import MyPageView from '@/views/MyPageView.vue'
import WatchListView from '@/views/WatchListView.vue'

vi.mock('@/api/auth')
vi.mock('@/api/members')
vi.mock('@/api/watches')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

function watchItem(id) {
  return {
    watchId: id,
    targetType: 'BID',
    memo: null,
    gaveUpAt: null,
    stage: 'WATCHING',
    createdAt: '2026-12-01T09:00:00+09:00',
    bid: {
      bidNoticeNo: `R26BK0000${id}`,
      title: `공고 ${id}`,
      organization: '조달청',
      budget: 1000000,
      closeAt: '2026-12-20T10:00:00+09:00',
      closed: false,
      canceled: false,
      fromPreSpec: false,
    },
  }
}

function watchesBody(overrides = {}) {
  return {
    items: [watchItem(1)],
    page: 1,
    size: 20,
    totalCount: 1,
    collectedAt: '2026-12-03T10:00:00+09:00',
    ...overrides,
  }
}

let wrapper

// FR-MYPAGE-01.1 화면 길 정리: /me 요약 틀, /me/account 내 정보, /me/watches 찜한 공고, /watches 넘기기 (실제 라우터)
describe('FR-MYPAGE-01.1 마이페이지 화면 길', () => {
  // 이동마다 앱 시작 복구가 불리므로 기본은 비로그인(쿠키 없음)으로 둔다
  beforeEach(() => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))
    vi.mocked(login).mockReset()
    vi.mocked(getMe).mockResolvedValue(member)
    vi.mocked(getWatches).mockReset().mockResolvedValue(watchesBody())
  })
  afterEach(async () => {
    wrapper?.unmount()
    wrapper = undefined
    await router.replace('/')
  })

  const loggedIn = () => vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

  async function mountRoute(path) {
    await router.push(path)
    wrapper = mount(RouterView, { global: { plugins: [router] } })
    await flushPromises()
  }

  describe('요약 틀 /me', () => {
    it('[1] 이름 me·requiresAuth이고 새 요약 틀로 풀린다', () => {
      const resolved = router.resolve('/me')

      expect(resolved.name).toBe('me')
      expect(resolved.meta.requiresAuth).toBe(true)
      expect(resolved.matched[0].components.default).toBe(MyPageSummaryView)
    })

    it('[1] 열면 h1 「입찰 현황」 하나뿐이고 카드·「마이페이지」 글자는 없다', async () => {
      loggedIn()

      await mountRoute('/me')

      expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['입찰 현황'])
      expect(wrapper.text()).not.toContain('마이페이지')
      expect(wrapper.findAll('.v-card')).toHaveLength(0)
    })
  })

  describe('내 정보 /me/account', () => {
    it('[2] 이름 me-account·requiresAuth이고 기존 MyPageView로 풀린다', () => {
      const resolved = router.resolve('/me/account')

      expect(resolved.name).toBe('me-account')
      expect(resolved.meta.requiresAuth).toBe(true)
      expect(resolved.matched[0].components.default).toBe(MyPageView)
    })

    it('[5] 비로그인이면 /login?redirect=/me/account로 간다', async () => {
      await router.push('/me/account')

      expect(router.currentRoute.value.path).toBe('/login')
      expect(router.currentRoute.value.query.redirect).toBe('/me/account')
    })
  })

  describe('찜한 공고 /me/watches', () => {
    it('[3] 이름은 watches 그대로, requiresAuth이고 기존 WatchListView로 풀린다', () => {
      const resolved = router.resolve('/me/watches')

      expect(resolved.name).toBe('watches')
      expect(resolved.meta.requiresAuth).toBe(true)
      expect(resolved.matched[0].components.default).toBe(WatchListView)
    })

    it('[3] 쪽 이동을 하면 주소가 /me/watches?page=2가 된다', async () => {
      loggedIn()
      vi.mocked(getWatches).mockResolvedValue(watchesBody({ totalCount: 21 }))
      await mountRoute('/me/watches')

      await wrapper
        .findAll('.list-pagination button')
        .find((b) => b.text() === '2')
        .trigger('click')
      await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/me/watches?page=2'))
      await flushPromises()
      expect(vi.mocked(getWatches).mock.calls.at(-1)[0]).toMatchObject({ page: 2 })
    })

    it('[3] 건수보다 큰 쪽(page=5)이면 마지막 쪽 /me/watches?page=2로 보정한다', async () => {
      loggedIn()
      vi.mocked(getWatches).mockImplementation(async ({ page }) =>
        page === 5
          ? watchesBody({ items: [], page: 5, totalCount: 21 })
          : watchesBody({ page, totalCount: 21 }),
      )

      await mountRoute('/me/watches?page=5')
      await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/me/watches?page=2'))
    })
  })

  describe('옛 주소 /watches 넘기기', () => {
    it.each([
      ['/watches', '/me/watches'],
      ['/watches?page=2', '/me/watches?page=2'],
      ['/watches?page=abc', '/me/watches?page=abc'],
    ])('[4] 로그인 상태로 %s를 열면 %s로 넘어간다 (쪽 번호 query 유지)', async (from, to) => {
      loggedIn()

      await router.push(from)

      expect(router.currentRoute.value.fullPath).toBe(to)
      expect(router.currentRoute.value.name).toBe('watches')
    })

    it('[4] /watches?page=abc는 넘어간 화면이 1쪽으로 본다', async () => {
      loggedIn()

      await mountRoute('/watches?page=abc')

      expect(vi.mocked(getWatches).mock.calls[0][0]).toMatchObject({ page: 1 })
      expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['찜한 공고'])
    })

    it('[4] 넘기기 레코드는 이름이 없어 /me/watches의 이름 watches를 가로채지 않는다', () => {
      const names = router
        .getRoutes()
        .filter((r) => r.path === '/watches')
        .map((r) => r.name)

      expect(names).toEqual([undefined])
      expect(router.resolve({ name: 'watches' }).path).toBe('/me/watches')
    })

    it('[4] /watches/abc는 여전히 「페이지를 찾을 수 없습니다」 화면이다', async () => {
      loggedIn()

      await mountRoute('/watches/abc')

      expect(router.currentRoute.value.name).toBe('not-found')
      expect(wrapper.text()).toContain('페이지를 찾을 수 없습니다')
    })
  })

  describe('비로그인·로그인 뒤 돌아옴', () => {
    it.each([
      ['/me', '/me'],
      ['/me/account', '/me/account'],
      ['/me/watches', '/me/watches'],
      ['/watches', '/me/watches'],
      ['/watches?page=2', '/me/watches?page=2'],
    ])('[5] 비로그인으로 %s를 열면 /login?redirect=%s로 간다', async (from, redirect) => {
      await router.push(from)

      expect(router.currentRoute.value.path).toBe('/login')
      expect(router.currentRoute.value.query.redirect).toBe(redirect)
    })

    it('[5] /watches?page=2에서 로그인하면 /me/watches?page=2로 돌아온다', async () => {
      await router.push('/watches?page=2')
      wrapper = mount(LoginView, { attachTo: document.body, global: { plugins: [router] } })
      vi.mocked(login).mockResolvedValue({ accessToken: 'tok', member })
      const label = (text) => wrapper.findAll('label').find((l) => l.text() === text)
      await wrapper.find(`#${label('이메일').attributes('for')}`).setValue('a@b.com')
      await wrapper.find(`#${label('비밀번호').attributes('for')}`).setValue('pw')

      await wrapper.find('form').trigger('submit')
      await flushPromises()

      await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/me/watches?page=2'))
    })
  })

  describe('회귀', () => {
    it('[8] 로그인 상태로 /login을 열면 기본 도착지 /로 간다 (D-93)', async () => {
      loggedIn()

      await router.push('/login')

      expect(router.currentRoute.value.path).toBe('/')
    })
  })
})
