// FR-BID-01.65 11번: 알림 설정을 알림함 탭과 같은 묶음 「공고」 → 「커뮤니티」 → (모르는 종류가 있을 때만) 「기타」로 나눈다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import NotificationSettingsView from '@/views/NotificationSettingsView.vue'

vi.mock('@/api/http', () => ({ default: { get: vi.fn(), put: vi.fn() } }))

const get = vi.mocked(http.get)

let wrapper
async function mountWith(types, { role = 'OWNER', memberType = 'COMPANY' } = {}) {
  const auth = useAuthStore()
  auth.setLogin({ accessToken: 'a', member: { name: '홍길동', role } })
  auth.memberType = memberType
  get.mockResolvedValue({ items: types.map((type) => ({ type, enabled: true })) })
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
// [{ title, types }] 묶음 제목과 그 목록에 든 종류 (제목과 목록이 aria-labelledby로 이어졌는지도 함께 본다)
const groups = () =>
  wrapper.findAll('h2').map((h2) => {
    const list = wrapper.find(`ul[aria-labelledby="${h2.attributes('id')}"]`)
    return {
      title: h2.text(),
      types: list.findAll('li[data-type]').map((li) => li.attributes('data-type')),
    }
  })

beforeEach(() => get.mockReset())
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('알림 설정 묶음 (FR-BID-01.65 11번)', () => {
  it('「공고」 → 「커뮤니티」 순서로 묶고, 묶음 안은 서버가 준 순서다', async () => {
    await mountWith([
      'COMMENT_NEW',
      'MATCH_NEW',
      'MEMBER_JOINED',
      'PRE_SPEC_BID_OPENED',
      'AGENCY_NEW',
    ])

    expect(groups()).toEqual([
      { title: '공고', types: ['MATCH_NEW', 'PRE_SPEC_BID_OPENED', 'AGENCY_NEW'] },
      { title: '커뮤니티', types: ['COMMENT_NEW', 'MEMBER_JOINED'] },
    ])
  })

  it('서버가 모르는 종류는 맨 아래 「기타」에 들고, 없으면 「기타」 제목도 없다', async () => {
    await mountWith(['NEW_KIND', 'MATCH_NEW', 'COMMENT_NEW'])

    expect(groups()).toEqual([
      { title: '공고', types: ['MATCH_NEW'] },
      { title: '커뮤니티', types: ['COMMENT_NEW'] },
      { title: '기타', types: ['NEW_KIND'] },
    ])

    wrapper.unmount()
    await mountWith(['MATCH_NEW', 'COMMENT_NEW'])
    expect(groups().map((group) => group.title)).toEqual(['공고', '커뮤니티'])
  })

  it('구성원 합류가 가려지면 커뮤니티에는 댓글만 남고, 줄이 모두 가려진 묶음은 제목도 없다', async () => {
    await mountWith(['MATCH_NEW', 'COMMENT_NEW', 'MEMBER_JOINED'], { role: 'MEMBER' })
    expect(groups()[1]).toEqual({ title: '커뮤니티', types: ['COMMENT_NEW'] })

    wrapper.unmount()
    await mountWith(['MATCH_NEW', 'MEMBER_JOINED'], { role: 'MEMBER' })
    expect(groups().map((group) => group.title)).toEqual(['공고'])
  })
})
