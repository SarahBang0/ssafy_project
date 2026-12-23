import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import NotificationRow from '@/components/notification/NotificationRow.vue'
import rowSource from '@/components/notification/NotificationRow.vue?raw'
import { useAuthStore } from '@/stores/auth'
import { notificationSegments } from '@/utils/notificationText'
import NotificationsView from '@/views/NotificationsView.vue'

// FR-NOTI-02.10 알림함 모양: 「안 읽음」 청록 · 종류 칩 칸 고정 폭 · 넓힌 줄 · 「」 안 제목만 굵게
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), patch: vi.fn() } }))

const NOW = new Date('2026-12-08T03:00:00+09:00')
const item = (type, over = {}) => ({
  id: 1,
  type,
  linkId: 'R1',
  title: '도로 보수',
  read: false,
  createdAt: '2026-12-08T01:00:00+09:00',
  ...over,
})
const mountRow = (row, props = {}) =>
  mount(NotificationRow, { props: { item: row, now: NOW, arrow: true, page: true, ...props } })

describe('FR-NOTI-02.10 알림함 줄 모양', () => {
  it('안 읽은 줄도 읽은 줄도 「」 안 제목만 굵은 요소로 나뉘고, 나머지 문장은 굵은 요소가 아니다', () => {
    for (const read of [false, true]) {
      const row = mountRow(item('WATCH_CHANGED', { read }))
      const bold = row.findAll('.noti-row__text strong')
      expect(bold).toHaveLength(1)
      expect(bold[0].text()).toBe('도로 보수')
      expect(row.find('.noti-row__text').text()).toBe(
        '찜한 「도로 보수」 공고 내용이 변경되었습니다',
      )
    }
  })

  it('「」가 없는 문장(구성원 합류 · 제목 없음)은 굵은 요소가 없다', () => {
    expect(mountRow(item('MEMBER_JOINED', { title: '김하나' })).findAll('strong')).toHaveLength(0)
    expect(mountRow(item('WATCH_CHANGED', { title: null })).findAll('strong')).toHaveLength(0)
  })

  it('제목은 글자 그대로 그려진다 (태그가 요소로 해석되지 않는다)', () => {
    const row = mountRow(item('COMMENT_NEW', { title: '<b>굵게</b>' }))
    expect(row.find('.noti-row__text strong').text()).toBe('<b>굵게</b>')
    expect(row.findAll('.noti-row__text b')).toHaveLength(0)
  })

  it('제목 안에 」가 있어도 마지막 」까지가 제목이다', () => {
    expect(notificationSegments(item('WATCH_CHANGED', { title: '가」나' }))).toEqual([
      { text: '찜한 「', bold: false },
      { text: '가」나', bold: true },
      { text: '」 공고 내용이 변경되었습니다', bold: false },
    ])
  })

  it('종류 칩은 모든 줄에서 같은 고정 폭 칸(noti-row__chip-col) 안에 있다', () => {
    const labels = ['WATCH_DEADLINE', 'PRE_SPEC_BID_OPENED', 'AGENCY_NEW']
    for (const type of labels) {
      const row = mountRow(item(type))
      expect(row.classes()).toContain('noti-row--page')
      expect(row.find('.noti-row__chip-col .ui-chip').exists()).toBe(true)
    }
  })

  it('› 화살표에는 세로 가운데 클래스가 붙는다', () => {
    expect(mountRow(item('WATCH_CHANGED')).find('.noti-row__arrow').exists()).toBe(true)
  })

  // FR-NOTI-02.11로 바뀜: 헤더 종 목록(page 없음)도 제목만 굵게 (칩 칸 폭 · › 는 예전 그대로)
  it('헤더 종 목록(page 없음)은 알림함 칸 모양은 아니지만 제목만 굵은 요소로 나뉜다', () => {
    const row = mountRow(item('WATCH_CHANGED'), { page: false, arrow: false })
    expect(row.classes()).not.toContain('noti-row--page')
    expect(row.findAll('strong')).toHaveLength(1)
    expect(row.find('strong').text()).toBe('도로 보수')
    expect(row.find('.noti-row__text').text()).toBe('찜한 「도로 보수」 공고 내용이 변경되었습니다')
  })
})

// 테스트는 CSS를 그리지 않아 스타일 글자를 읽는다
describe('FR-NOTI-02.12 알림함 줄 바탕', () => {
  it('바탕은 알림함 줄의 ::before에만 그리고 양 끝을 mask로 옅게 하며, 헤더 종 목록 바탕은 예전 그대로다', () => {
    const style = rowSource.split('<style scoped>')[1]
    const rule = (selector) => {
      const at = style.indexOf(`${selector} {`)
      expect(at).toBeGreaterThanOrEqual(0)
      return style.slice(at).match(/\{([^}]*)\}/)[1]
    }

    // 종 창(page 없음)의 안 읽음 바탕
    expect(rule('.noti-row--unread:not(.noti-row--page)')).toContain('background: var(--bg)')
    expect(style).not.toMatch(/\n\.noti-row--unread \{/)

    expect(rule('.noti-row--page')).toContain('isolation: isolate')
    const layer = rule('.noti-row--page::before')
    for (const line of [
      'z-index: -1',
      'background: transparent',
      'transition: background-color 120ms',
      '-webkit-mask-image: var(--noti-row-fade)',
      '  mask-image: var(--noti-row-fade)',
      'rgb(0 0 0 / 0.16) calc(var(--noti-bleed, 0px) * 0.3)',
      'rgb(0 0 0 / 0.84) calc(var(--noti-bleed, 0px) * 0.7)',
      '#000 var(--noti-bleed, 0px)',
    ]) {
      expect(layer).toContain(line)
    }
    expect(rule('.noti-row--page.noti-row--unread::before')).toContain('background: var(--bg)')

    const hover = style.slice(style.indexOf('@media (hover: hover)'))
    expect(hover).toMatch(/\.noti-row--page:hover::before \{\s*background: var\(--white\);/)
    expect(hover).toMatch(
      /\.noti-row--page\.noti-row--unread:hover :deep\(\.ui-chip\) \{\s*background: var\(--bg\);/,
    )
  })
})

describe('FR-NOTI-02.10 알림함 화면', () => {
  let wrapper
  beforeEach(() => {
    vi.mocked(http.get).mockImplementation((url) =>
      url === '/notifications/unread-count'
        ? Promise.resolve({ unreadCount: 2 })
        : Promise.resolve({
            items: [item('WATCH_CHANGED'), item('MEMBER_JOINED', { id: 2, read: true })],
            page: 1,
            size: 20,
            totalCount: 2,
          }),
    )
  })
  afterEach(() => wrapper?.unmount())

  async function mountView() {
    useAuthStore().setLogin({ accessToken: 'a', member: { name: '홍길동', companyName: '회사' } })
    const stub = { template: '<div />' }
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/', component: stub },
        { path: '/me/notifications', component: NotificationsView },
        { path: '/me/notifications/settings', component: stub },
      ],
    })
    await router.push('/me/notifications')
    wrapper = mount(NotificationsView, { global: { plugins: [router] } })
    await flushPromises()
  }

  it('「안 읽음 n」 배지는 청록(ui-chip--deep)이고 검정(ui-chip--ink)이 아니다', async () => {
    await mountView()
    const badge = wrapper.find('.noti .ui-chip--deep')
    expect(badge.text()).toBe('안 읽음 2')
    expect(wrapper.find('.noti .ui-chip--ink').exists()).toBe(false)
  })

  it('목록은 noti__board 안에 있고 줄은 알림함 모양이다', async () => {
    await mountView()
    expect(wrapper.findAll('.noti__board .noti-row--page')).toHaveLength(2)
  })
})
