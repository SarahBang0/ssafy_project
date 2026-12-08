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
    get.mockImplementation((url) =>
      Promise.resolve(
        url === '/notifications/unread-count'
          ? { unreadCount: 1 }
          : { items: ITEMS, page: 1, size: 20, totalCount: 2 },
      ),
    )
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
    expect(body().text()).toContain('찜한 공고 「제목 1」 마감 D-3입니다')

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

    const rows = wrapper.findAll('.noti-row')
    expect(rows).toHaveLength(1)
    await rows[0].trigger('click')
    await flushPromises()
    expect(patch).not.toHaveBeenCalled() // 이미 읽은 알림
    expect(router.currentRoute.value.path).toBe('/posts/7')
  })

  it('「모두 읽음」을 누르면 안 읽음 표시가 사라진다', async () => {
    await mountWith(RouterView, '/me/notifications')
    await wrapper.find('.noti-read-all').trigger('click')
    await flushPromises()

    expect(patch).toHaveBeenCalledWith('/notifications/read-all')
    expect(wrapper.findAll('.noti-row--unread')).toHaveLength(0)
    expect(wrapper.text()).not.toContain('안 읽음 1')
  })
})
