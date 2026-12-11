// FR-USER-07.23 초대 코드 카드는 「회사 구성원」 화면 맨 위에 있다. 기업 대표에게만 보이고, 구성원은 API도 부르지 않는다.
// 카드 안의 동작(재발급 · 실패 · 403)은 InviteCodeCard.spec(07.10)이 본다. 여기서는 자리와 보이는 사람만 본다.
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { getCompanyMembers, getInviteCode } from '@/api/companies'
import { useAuthStore } from '@/stores/auth'
import CompanyMembersView from '@/views/CompanyMembersView.vue'

vi.mock('@/api/companies')

const ROWS = [
  { id: 1, name: '홍길동', role: 'OWNER', joinedAt: '2026-11-24T10:00:00+09:00' },
  { id: 2, name: '김구성원', role: 'MEMBER', joinedAt: '2026-12-11T09:00:00+09:00' },
]

let wrapper
beforeEach(() => {
  setActivePinia(createPinia())
  vi.mocked(getCompanyMembers).mockReset().mockResolvedValue(ROWS)
  vi.mocked(getInviteCode).mockReset().mockResolvedValue({ inviteCode: 'HB7K2Q9X' })
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

async function mountAs(role) {
  const auth = useAuthStore()
  auth.setLogin({ accessToken: 'a', member: { id: 1, name: '홍길동', role } })
  auth.memberType = 'COMPANY'
  wrapper = mount(CompanyMembersView, { attachTo: document.body })
  await flushPromises()
}

describe('CompanyMembersView 초대 코드 카드 (FR-USER-07.23)', () => {
  it('[2] 기업 대표: 제목 아래 · 목록 위에 초대 코드 카드가 있고 코드를 한 번 부른다', async () => {
    await mountAs('OWNER')

    const card = wrapper.find('[data-testid="invite-code-card"]')
    expect(card.exists()).toBe(true)
    expect(card.find('[data-testid="invite-code"]').text()).toBe('HB7K2Q9X')
    expect(getInviteCode).toHaveBeenCalledTimes(1)
    const order = [...wrapper.element.querySelectorAll('h1, [data-testid], ul.ui-list')]
      .map((el) => (el.tagName === 'H1' ? 'h1' : el.dataset.testid))
      .filter((key) => ['h1', 'invite-code-card', 'member-list'].includes(key))
    expect(order).toEqual(['h1', 'invite-code-card', 'member-list'])
  })

  it('[2] 구성원: 카드가 없고 초대 코드 API를 부르지 않는다. 목록은 그대로 보인다', async () => {
    await mountAs('MEMBER')

    expect(wrapper.find('[data-testid="invite-code-card"]').exists()).toBe(false)
    expect(getInviteCode).not.toHaveBeenCalled()
    expect(wrapper.findAll('ul.ui-list > li')).toHaveLength(2)
  })
})
