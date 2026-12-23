import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getNotifications } from '@/api/notifications'
import NotificationsView from '@/views/NotificationsView.vue'
import viewSource from '@/views/NotificationsView.vue?raw'

// BUG-1732 (FR-BID-01.41 1번, D-118): 알림함은 주소 ?tab=로 탭을 연다.
// ?tab=community → 「커뮤니티」, ?tab=bid → 「공고」, tab 없음 → 「전체」. 그 밖의 값은 「전체」이고 주소는 고치지 않는다.
// 탭을 누르면 router.replace로 주소를 바꾼다 (「전체」는 tab 키 제거). 서버 group은 탭에 따라 지금처럼.
vi.mock('@/api/notifications', () => ({
  getNotifications: vi.fn(),
  getUnreadCount: vi.fn(() => Promise.resolve({ unreadCount: 0 })),
  markNotificationRead: vi.fn(() => Promise.resolve(null)),
  markAllNotificationsRead: vi.fn(),
}))

let router
let wrapper

async function openAt(path) {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/me/notifications', component: NotificationsView },
      { path: '/me/notifications/settings', component: { template: '<div />' } },
    ],
  })
  await router.push(path)
  wrapper = mount(NotificationsView, { global: { plugins: [router] } })
  await flushPromises()
}

const tabEl = (key) => wrapper.find(`[data-tab="${key}"]`)
const selected = () =>
  wrapper.findAll('[role="tab"]').filter((t) => t.attributes('aria-selected') === 'true')
// 마운트 뒤 서버를 정확히 한 번, 처음부터 맞는 group으로 부른다 (「전체」로 먼저 부르고 다시 부르면 안 된다)
const expectFirstLoad = (group) => {
  expect(getNotifications).toHaveBeenCalledTimes(1)
  expect(vi.mocked(getNotifications).mock.calls[0][0].group).toBe(group)
}

describe('NotificationsView 주소로 여는 탭 (BUG-1732)', () => {
  beforeEach(() => {
    vi.mocked(getNotifications).mockReset()
    vi.mocked(getNotifications).mockResolvedValue({ items: [], page: 1, size: 12, totalCount: 0 })
  })

  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('?tab=community로 열면 「커뮤니티」 탭이 선택되고 group=COMMUNITY로 부른다', async () => {
    await openAt('/me/notifications?tab=community')

    expect(selected().map((t) => t.text())).toEqual(['커뮤니티'])
    expectFirstLoad('COMMUNITY')
  })

  it('?tab=bid로 열면 「공고」 탭이 선택되고 group=BID로 부른다', async () => {
    await openAt('/me/notifications?tab=bid')

    expect(selected().map((t) => t.text())).toEqual(['공고'])
    expectFirstLoad('BID')
  })

  it('tab이 없으면 「전체」 탭이 선택되고 group 없이 부른다', async () => {
    await openAt('/me/notifications')

    expect(selected().map((t) => t.text())).toEqual(['전체'])
    expectFirstLoad(undefined)
  })

  it.each([['foo'], ['COMMUNITY'], ['']])(
    '모르는 값 ?tab=%s는 「전체」 탭이고 주소는 그대로다',
    async (value) => {
      await openAt(`/me/notifications?tab=${value}`)

      expect(selected().map((t) => t.text())).toEqual(['전체'])
      expectFirstLoad(undefined)
      expect(router.currentRoute.value.query).toEqual({ tab: value })
    },
  )

  it('「공고」 탭을 누르면 주소가 ?tab=bid로 바뀌고(replace), 다시 「전체」를 누르면 tab 키가 빠진다', async () => {
    await openAt('/me/notifications')
    const replace = vi.spyOn(router, 'replace')

    await tabEl('bid').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.query).toEqual({ tab: 'bid' })
    expect(replace).toHaveBeenCalled()

    await tabEl('all').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.query).toEqual({})
    expect('tab' in router.currentRoute.value.query).toBe(false)
  })
})

describe('NotificationsView 「모두 읽음」 버튼 자리 (FR-BID-01.65 10번)', () => {
  it('「모두 읽음」은 탭 줄 안에 있고, 제목 줄에는 없으며 톱니(알림 설정)는 제목 줄에 그대로 있다', async () => {
    vi.mocked(getNotifications).mockReset()
    vi.mocked(getNotifications).mockResolvedValue({ items: [], page: 1, size: 12, totalCount: 0 })
    await openAt('/me/notifications')

    expect(wrapper.find('.ui-tabs .noti-read-all').exists()).toBe(true)
    expect(wrapper.find('.ui-tabs .noti-read-all').text()).toBe('모두 읽음')
    expect(wrapper.findAll('.noti-read-all')).toHaveLength(1)
    const titleRow = wrapper.find('h1').element.parentElement
    expect(titleRow.querySelector('.noti-read-all')).toBeNull()
    expect(titleRow.querySelector('a[aria-label="알림 설정"]')).not.toBeNull()
    wrapper.unmount()
    wrapper = undefined
  })
})

describe('NotificationsView 목록 자리 (FR-NOTI-02.12)', () => {
  const page = (items) => ({ items, page: 1, size: 12, totalCount: items.length })
  const row = (id, read) => ({
    id,
    type: 'MATCH_NEW',
    linkId: `R26BK${id}`,
    title: `공고 ${id}`,
    read,
    createdAt: '2026-12-22T09:00:00+09:00',
  })
  const tabsHaveGap = () => wrapper.find('.ui-tabs').classes().includes('mb-3')

  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('목록은 탭 선에 바로 붙고 판 바탕 · 윗선 · 넓힌 구분선이 없으며, 불러오는 중 · 실패 · 빈 화면은 탭 줄과 간격이 있다', async () => {
    vi.mocked(getNotifications).mockReset()
    vi.mocked(getNotifications).mockReturnValueOnce(new Promise(() => {}))
    await openAt('/me/notifications')
    expect(tabsHaveGap()).toBe(true)
    wrapper.unmount()

    vi.mocked(getNotifications).mockRejectedValueOnce(new Error('x'))
    await openAt('/me/notifications')
    expect(tabsHaveGap()).toBe(true)
    wrapper.unmount()

    vi.mocked(getNotifications).mockResolvedValueOnce(page([]))
    await openAt('/me/notifications')
    expect(tabsHaveGap()).toBe(true)
    wrapper.unmount()

    vi.mocked(getNotifications).mockResolvedValueOnce(page([row(2, false), row(1, false)]))
    await openAt('/me/notifications')
    expect(tabsHaveGap()).toBe(false)
    for (const li of wrapper.findAll('.noti__board li')) expect(li.classes()).toEqual([])

    const style = viewSource.split('<style scoped>')[1]
    expect(style).toMatch(/\.noti__board \.ui-list \{\s*border-top: 0;/)
    expect(style).not.toMatch(/background|unread-pair/)
  })
})
