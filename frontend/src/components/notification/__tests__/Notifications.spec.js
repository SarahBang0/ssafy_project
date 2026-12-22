import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import NotificationBell from '@/components/notification/NotificationBell.vue'
import { useAuthStore } from '@/stores/auth'
import NotificationsView from '@/views/NotificationsView.vue'

// FR-NOTI-02 알림 종과 알림함
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), patch: vi.fn() } }))

const get = vi.mocked(http.get)
const patch = vi.mocked(http.patch)

const item = (id, type, over = {}) => ({
  id,
  type,
  linkId: `R${id}`,
  title: `제목 ${id}`,
  read: false,
  createdAt: '2026-12-08T01:00:00+09:00',
  ...over,
})
const ITEMS = [item(1, 'WATCH_DEADLINE'), item(2, 'COMMENT_NEW', { linkId: '7', read: true })]

let router
let wrapper
async function mountWith(component, path = '/') {
  useAuthStore().setLogin({ accessToken: 'a', member: { name: '홍길동', companyName: '회사' } })
  const stub = { template: '<div />' }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: stub },
      { path: '/me/notifications', component: NotificationsView },
      { path: '/me/notifications/settings', component: stub },
      { path: '/me/account', component: stub },
      { path: '/bids/:bidNo', component: stub },
      { path: '/posts/:postId', component: stub },
    ],
  })
  await router.push(path)
  wrapper = mount(component, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}
const body = () => new DOMWrapper(document.body)

describe('FR-NOTI-02 알림', () => {
  beforeEach(() => {
    get.mockReset()
    patch.mockReset()
    // FR-NOTI-02.6: 알림함 탭이 서버 거르기(group)를 쓰므로, 가짜 서버도 group에 맞는 알림만 돌려준다 (전에는 화면이 걸렀다)
    get.mockImplementation((url, config) => {
      if (url === '/notifications/unread-count') return Promise.resolve({ unreadCount: 1 })
      const group = config?.params?.group
      const items = ITEMS.filter(
        (row) => !group || (group === 'COMMUNITY') === (row.type === 'COMMENT_NEW'),
      )
      return Promise.resolve({ items, page: 1, size: 12, totalCount: items.length })
    })
    patch.mockResolvedValue(null)
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener: () => {},
      removeEventListener: () => {},
    })
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('종을 누르면 최근 5개를 보이고, 줄을 누르면 읽음 처리 뒤 공고로 간다', async () => {
    await mountWith(NotificationBell)
    const bell = wrapper.find('.noti-bell')
    expect(bell.attributes('aria-label')).toBe('알림, 안 읽음 1건')

    await bell.trigger('click')
    await flushPromises()
    expect(get).toHaveBeenCalledWith('/notifications', { params: { page: 1, size: 5 } })
    expect(body().text()).toContain('찜한 「제목 1」 공고 마감이 3일 안으로 다가왔습니다')

    await body().find('.noti-row').trigger('click')
    await flushPromises()
    expect(patch).toHaveBeenCalledWith('/notifications/1/read')
    // 열린 v-menu가 있으면 Vuetify가 라우터 이동을 타이머로 늦춘다
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/bids/R1'))
  })

  it('알림함의 「커뮤니티」 탭은 댓글 알림만 보이고 누르면 글로 간다', async () => {
    await mountWith(RouterView, '/me/notifications')
    await wrapper.find('[data-tab="community"]').trigger('click')
    await flushPromises()

    expect(get).toHaveBeenLastCalledWith('/notifications', {
      params: { page: 1, size: 12, group: 'COMMUNITY' },
    })

    const rows = wrapper.findAll('.noti-row')
    expect(rows).toHaveLength(1)
    await rows[0].trigger('click')
    await flushPromises()
    expect(patch).not.toHaveBeenCalled() // 이미 읽은 알림
    expect(router.currentRoute.value.path).toBe('/posts/7')
  })

  // FR-FOLLOW-03.11
  it('AGENCY_NEW 줄은 「공고」 탭에 칩 「관심 기관」·문구로 보이고, 누르면 읽음 처리 뒤 공고로 간다', async () => {
    get.mockImplementation((url) =>
      url === '/notifications/unread-count'
        ? Promise.resolve({ unreadCount: 1 })
        : Promise.resolve({
            items: [item(9, 'AGENCY_NEW', { linkId: 'R26BK00009', title: '도로 보수' })],
            page: 1,
            size: 12,
            totalCount: 1,
          }),
    )
    await mountWith(RouterView, '/me/notifications')
    await wrapper.find('[data-tab="bid"]').trigger('click')
    await flushPromises()

    expect(get).toHaveBeenLastCalledWith('/notifications', {
      params: { page: 1, size: 12, group: 'BID' },
    })
    const row = wrapper.find('.noti-row')
    expect(row.text()).toContain('관심 기관')
    expect(row.text()).toContain('팔로우한 기관에 「도로 보수」 공고가 올라왔습니다')

    await row.trigger('click')
    await flushPromises()
    expect(patch).toHaveBeenCalledWith('/notifications/9/read')
    expect(router.currentRoute.value.path).toBe('/bids/R26BK00009')
  })

  // FR-NOTI-04.7
  it('톱니 링크(접근 이름 알림 설정)를 누르면 설정 화면으로 간다', async () => {
    await mountWith(NotificationsView, '/me/notifications')
    const gear = wrapper.find('a[aria-label="알림 설정"]')
    expect(gear.exists()).toBe(true)
    expect(
      gear.find('.lucide-settings').element.closest('.v-icon').getAttribute('aria-hidden'),
    ).toBe('true')
    await gear.trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe('/me/notifications/settings')
  })

  it('「모두 읽음」을 누르면 안 읽음 표시가 사라진다', async () => {
    await mountWith(RouterView, '/me/notifications')
    await wrapper.find('.noti-read-all').trigger('click')
    await flushPromises()

    expect(patch).toHaveBeenCalledWith('/notifications/read-all')
    expect(wrapper.findAll('.noti-row--unread')).toHaveLength(0)
    expect(wrapper.text()).not.toContain('안 읽음 1')
  })

  // FR-NOTI-02.6: 「공고」 · 「커뮤니티」 탭을 서버 거르기(group=BID · COMMUNITY)로 (FR-NOTI-02.7, 07 알림 목록)
  describe('FR-NOTI-02.6 알림함 탭 서버 거르기', () => {
    const lastParams = () =>
      get.mock.calls.filter(([url]) => url === '/notifications').at(-1)[1].params

    it('「전체」는 group 없이 12개씩, 「공고」는 group=BID, 「커뮤니티」는 group=COMMUNITY로 1쪽부터 부른다', async () => {
      await mountWith(RouterView, '/me/notifications')
      expect(lastParams()).toEqual({ page: 1, size: 12 })

      await wrapper.find('[data-tab="bid"]').trigger('click')
      await flushPromises()
      expect(lastParams()).toEqual({ page: 1, size: 12, group: 'BID' })
      expect(wrapper.findAll('.noti-row')).toHaveLength(1)
      expect(wrapper.text()).toContain('제목 1')

      await wrapper.find('[data-tab="community"]').trigger('click')
      await flushPromises()
      expect(lastParams()).toEqual({ page: 1, size: 12, group: 'COMMUNITY' })

      await wrapper.find('[data-tab="all"]').trigger('click')
      await flushPromises()
      expect(lastParams()).toEqual({ page: 1, size: 12 })
    })

    it('「최근 100개 알림에서 고른 것입니다」 안내가 없고 100개를 한 번에 부르지 않는다', async () => {
      await mountWith(RouterView, '/me/notifications')
      await wrapper.find('[data-tab="bid"]').trigger('click')
      await flushPromises()

      expect(wrapper.text()).not.toContain('최근 100개')
      expect(get.mock.calls.some(([, config]) => config?.params?.size === 100)).toBe(false)
    })

    it('거른 탭도 서버 totalCount로 쪽을 나누고, 다음 쪽은 같은 group으로 부른다', async () => {
      get.mockImplementation((url, config) => {
        if (url === '/notifications/unread-count') return Promise.resolve({ unreadCount: 0 })
        const { page = 1, group } = config?.params ?? {}
        return Promise.resolve({
          items: [item(page * 100, group === 'COMMUNITY' ? 'COMMENT_NEW' : 'WATCH_DEADLINE')],
          page,
          size: 12,
          totalCount: 45,
        })
      })
      await mountWith(RouterView, '/me/notifications')
      await wrapper.find('[data-tab="bid"]').trigger('click')
      await flushPromises()

      const next = wrapper
        .findAll('button')
        .find((b) => b.attributes('aria-label')?.includes('2') || b.text() === '2')
      expect(next).toBeTruthy()
      await next.trigger('click')
      await flushPromises()

      expect(lastParams()).toEqual({ page: 2, size: 12, group: 'BID' })
      expect(wrapper.text()).toContain('제목 200')
    })

    it('탭을 바꾸면 1쪽으로 돌아가 그 group으로 부른다', async () => {
      get.mockImplementation((url, config) => {
        if (url === '/notifications/unread-count') return Promise.resolve({ unreadCount: 0 })
        const { page = 1 } = config?.params ?? {}
        return Promise.resolve({
          items: [item(page, 'WATCH_DEADLINE')],
          page,
          size: 12,
          totalCount: 45,
        })
      })
      await mountWith(RouterView, '/me/notifications')
      const toPage2 = wrapper
        .findAll('button')
        .find((b) => b.attributes('aria-label')?.includes('2') || b.text() === '2')
      await toPage2.trigger('click')
      await flushPromises()
      expect(lastParams()).toEqual({ page: 2, size: 12 })

      await wrapper.find('[data-tab="community"]').trigger('click')
      await flushPromises()

      expect(lastParams()).toEqual({ page: 1, size: 12, group: 'COMMUNITY' })
    })
  })
})
