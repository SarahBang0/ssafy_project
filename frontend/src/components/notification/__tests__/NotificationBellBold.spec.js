import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import NotificationBell from '@/components/notification/NotificationBell.vue'
import NotificationRow from '@/components/notification/NotificationRow.vue'
import { useAuthStore } from '@/stores/auth'
import { notificationSegments } from '@/utils/notificationText'

// FR-NOTI-02.11 헤더 알림 펼침 창: 「」 안 제목만 굵게, 알림함과 같은 함수
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), patch: vi.fn() } }))

const ITEMS = [
  {
    id: 1,
    type: 'MATCH_NEW',
    linkId: 'R1',
    title: '도로 보수',
    read: false,
    createdAt: '2026-12-08T01:00:00+09:00',
  },
  {
    id: 2,
    type: 'WATCH_CHANGED',
    linkId: 'R2',
    title: '교량 점검',
    read: true,
    createdAt: '2026-12-08T01:00:00+09:00',
  },
  {
    id: 3,
    type: 'MEMBER_JOINED',
    linkId: '9',
    title: '김하나',
    read: false,
    createdAt: '2026-12-08T01:00:00+09:00',
  },
]

let wrapper
const body = () => new DOMWrapper(document.body)

describe('FR-NOTI-02.11 헤더 알림 펼침 창 문장', () => {
  beforeEach(async () => {
    vi.mocked(http.get).mockImplementation((url) =>
      url === '/notifications/unread-count'
        ? Promise.resolve({ unreadCount: 2 })
        : Promise.resolve({ items: ITEMS, page: 1, size: 5, totalCount: 3 }),
    )
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener: () => {},
      removeEventListener: () => {},
    })
    useAuthStore().setLogin({ accessToken: 'a', member: { name: '홍길동', companyName: '회사' } })
    const stub = { template: '<div />' }
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: stub }],
    })
    await router.push('/')
    wrapper = mount(NotificationBell, { attachTo: document.body, global: { plugins: [router] } })
    await flushPromises()
    await wrapper.find('.noti-bell').trigger('click')
    await flushPromises()
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  const rows = () => body().findAll('.noti-row')

  it('안 읽은 줄도 읽은 줄도 「」 안 제목만 굵은 요소이고 나머지 문장은 보통 굵기다', () => {
    const [unread, read] = rows()
    expect(unread.findAll('.noti-row__text strong').map((el) => el.text())).toEqual(['도로 보수'])
    expect(unread.find('.noti-row__text').text()).toBe(
      '맞춤 조건에 맞는 「도로 보수」 공고가 올라왔습니다',
    )
    expect(read.findAll('.noti-row__text strong').map((el) => el.text())).toEqual(['교량 점검'])
  })

  it('「」가 없는 문장은 굵은 요소가 없다', () => {
    expect(rows()[2].findAll('.noti-row__text strong')).toHaveLength(0)
  })

  it('안 읽음 구분(점 · 안 읽음 글자 · 배경 클래스)은 그대로다', () => {
    const [unread, read] = rows()
    expect(unread.classes()).toContain('noti-row--unread')
    expect(unread.find('.noti-row__dot').exists()).toBe(true)
    expect(unread.find('.d-sr-only').text()).toBe('안 읽음')
    expect(read.classes()).not.toContain('noti-row--unread')
    expect(read.find('.d-sr-only').exists()).toBe(false)
  })

  it('펼침 창과 알림함 모양 줄이 같은 조각 함수(notificationSegments) 결과를 그린다', () => {
    const [unread] = rows()
    const pageRow = mount(NotificationRow, {
      props: { item: ITEMS[0], now: new Date('2026-12-08T03:00:00+09:00'), page: true },
    })
    expect(unread.find('.noti-row__text').html()).toBe(pageRow.find('.noti-row__text').html())
    const parts = notificationSegments(ITEMS[0])
    expect(parts.filter((part) => part.bold).map((part) => part.text)).toEqual(['도로 보수'])
  })
})
