// FR-USER-07.24 알림 설정의 「구성원 합류」 줄은 기업 대표에게만 보인다. 받기 전에는 자리만 잡고 가린다 (07.11 방식).
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import NotificationSettingsView from '@/views/NotificationSettingsView.vue'

vi.mock('@/api/http', () => ({ default: { get: vi.fn(), put: vi.fn() } }))

const get = vi.mocked(http.get)
const put = vi.mocked(http.put)

// 서버는 8종을 모두 준다 (07.20 정한 것 8번). 구성원 합류는 맨 끝이다
const ORDER = [
  'PRE_SPEC_BID_OPENED',
  'WATCH_DEADLINE',
  'WATCH_CHANGED',
  'WATCH_CANCELED',
  'COMMENT_NEW',
  'MATCH_NEW',
  'AGENCY_NEW',
  'MEMBER_JOINED',
]

// FR-BID-01.65 11번: 화면은 「공고」 → 「커뮤니티」 묶음 순서로 그린다 (묶음 안은 서버 순서)
const GROUPED = [
  'PRE_SPEC_BID_OPENED',
  'WATCH_DEADLINE',
  'WATCH_CHANGED',
  'WATCH_CANCELED',
  'MATCH_NEW',
  'AGENCY_NEW',
  'COMMENT_NEW',
  'MEMBER_JOINED',
]

let wrapper
let auth
async function mountAs({ role = 'OWNER', memberType = 'COMPANY' } = {}) {
  auth = useAuthStore()
  auth.setLogin({ accessToken: 'a', member: { name: '홍길동', role } })
  auth.memberType = memberType
  get.mockResolvedValue({ items: ORDER.map((type) => ({ type, enabled: true })) })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/me/notifications/settings', component: NotificationSettingsView }],
  })
  await router.push('/me/notifications/settings')
  wrapper = mount(NotificationSettingsView, {
    attachTo: document.body,
    global: { plugins: [router] },
  })
  await flushPromises()
}
const row = () => wrapper.find('li[data-type="MEMBER_JOINED"]')
const types = () => wrapper.findAll('li[data-type]').map((li) => li.attributes('data-type'))

beforeEach(() => {
  get.mockReset()
  put.mockReset()
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('알림 설정 「구성원 합류」 (FR-USER-07.24)', () => {
  it('[3] 기업 대표: 맨 끝에 「구성원 합류」 줄과 설명이 보인다', async () => {
    await mountAs()

    expect(types()).toEqual(GROUPED)
    expect(row().classes()).not.toContain('noti-settings__row--pending')
    expect(row().text()).toContain('구성원 합류')
    expect(row().text()).toContain('초대 코드로 새 구성원이 우리 회사에 합류하면 알려 드립니다')
    expect(row().find('input').attributes('aria-label')).toBe('구성원 합류')
  })

  it('[3] 기업 대표: 끄고 켜는 방식은 다른 종류와 같다 (그 종류 하나만 PUT)', async () => {
    put.mockResolvedValue({ type: 'MEMBER_JOINED', enabled: false })
    await mountAs()

    await row().find('input').trigger('click')
    await flushPromises()

    expect(put).toHaveBeenCalledExactlyOnceWith('/notifications/settings/MEMBER_JOINED', {
      enabled: false,
    })
    expect(row().find('input').element.checked).toBe(false)
  })

  it.each([
    ['구성원', { role: 'MEMBER', memberType: 'COMPANY' }],
    ['개인 회원', { role: 'OWNER', memberType: 'PERSONAL' }],
  ])('[3] %s: 「구성원 합류」 줄이 없고 나머지 7종은 그대로다', async (_, who) => {
    await mountAs(who)

    expect(row().exists()).toBe(false)
    expect(types()).toEqual(GROUPED.slice(0, 7))
  })

  it('[3] 회원 종류를 받기 전에는 줄 자리만 잡고 가리고, 대표로 받으면 보인다 · 구성원이면 빠진다', async () => {
    await mountAs({ memberType: null })

    expect(row().classes()).toContain('noti-settings__row--pending')

    auth.memberType = 'COMPANY'
    await flushPromises()
    expect(row().classes()).not.toContain('noti-settings__row--pending')

    auth.memberType = null
    auth.member.role = 'MEMBER'
    await flushPromises()
    auth.memberType = 'COMPANY'
    await flushPromises()
    expect(row().exists()).toBe(false)
  })
})
