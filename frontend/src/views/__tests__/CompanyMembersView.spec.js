// FR-USER-07.22 회사 구성원 목록 화면
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { getCompanyMembers } from '@/api/companies'
import { useAuthStore } from '@/stores/auth'
import CompanyMembersView from '@/views/CompanyMembersView.vue'

vi.mock('@/api/companies')

const rows = [
  { id: 3, name: '홍길동', role: 'OWNER', joinedAt: '2026-12-11T00:30:00+09:00' },
  { id: 9, name: '김구성원', role: 'MEMBER', joinedAt: '2026-12-10T23:59:00+09:00' },
  { id: 5, name: '이철수', role: 'MEMBER', joinedAt: '2026-12-10T23:59:00+09:00' },
]

let wrapper
beforeEach(() => {
  setActivePinia(createPinia())
  vi.mocked(getCompanyMembers).mockReset()
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

function mountView() {
  wrapper = mount(CompanyMembersView)
  return flushPromises()
}

describe('CompanyMembersView (FR-USER-07.22)', () => {
  it('[2][3] 불러오는 중에는 role=status로 알리고, 성공하면 서버 순서 그대로 이름 · 역할 · 가입일(KST)이고 이메일은 없다', async () => {
    let resolve
    vi.mocked(getCompanyMembers).mockReturnValue(new Promise((res) => (resolve = res)))
    wrapper = mount(CompanyMembersView)

    expect(wrapper.find('h1').text()).toBe('회사 구성원')
    expect(wrapper.find('[role="status"]').text()).toContain('목록을 불러오는 중입니다')
    expect(getCompanyMembers).toHaveBeenCalledTimes(1)

    resolve(rows)
    await flushPromises()

    expect(wrapper.find('[role="status"]').exists()).toBe(false)
    const lines = wrapper
      .findAll('ul.ui-list > li')
      .map((li) => [
        li.find('.members__name').text(),
        ...li.findAll('.members__meta span').map((s) => s.text()),
      ])
    expect(lines).toEqual([
      ['홍길동', '대표', '2026.12.11 가입'],
      ['김구성원', '구성원', '2026.12.10 가입'],
      ['이철수', '구성원', '2026.12.10 가입'],
    ])
    expect(wrapper.text()).not.toContain('@')
    expect(getCompanyMembers).toHaveBeenCalledTimes(1)
  })

  it('[3] 실패하면 「구성원 목록을 불러오지 못했습니다」, 다시 시도를 누르면 다시 불러 성공하면 목록이 보인다', async () => {
    vi.mocked(getCompanyMembers)
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
      .mockResolvedValueOnce(rows)
    await mountView()

    expect(wrapper.text()).toContain('구성원 목록을 불러오지 못했습니다')
    expect(wrapper.find('ul.ui-list').exists()).toBe(false)

    await wrapper.find('button').trigger('click')
    await flushPromises()

    expect(getCompanyMembers).toHaveBeenCalledTimes(2)
    expect(wrapper.findAll('ul.ui-list > li')).toHaveLength(3)
    expect(wrapper.text()).not.toContain('불러오지 못했습니다')
  })

  it('[4] 403이면 「기업 회원만 볼 수 있습니다」(다시 시도 없음), 401로 로그인 상태가 비면 문구를 띄우지 않는다', async () => {
    vi.mocked(getCompanyMembers).mockRejectedValue(new ApiError({ code: 'FORBIDDEN', status: 403 }))
    await mountView()

    expect(wrapper.text()).toContain('기업 회원만 볼 수 있습니다')
    expect(wrapper.find('button').exists()).toBe(false)
    wrapper.unmount()

    vi.mocked(getCompanyMembers).mockRejectedValue(
      new ApiError({ code: 'UNAUTHORIZED', status: 401 }),
    )
    expect(useAuthStore().isLoggedIn).toBe(false)
    await mountView()

    expect(wrapper.text()).not.toContain('기업 회원만 볼 수 있습니다')
    expect(wrapper.text()).not.toContain('불러오지 못했습니다')
  })
})
