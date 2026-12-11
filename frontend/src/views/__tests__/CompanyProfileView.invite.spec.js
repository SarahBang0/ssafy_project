// FR-USER-07.23 회사 프로필 화면에는 초대 코드 카드가 없다 (「회사 구성원」 화면으로 옮겼다). 기업 대표가 열어도 부르지 않는다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getInviteCode, getProfile } from '@/api/companies'
import { getRegions } from '@/api/regions'
import { useAuthStore } from '@/stores/auth'
import CompanyProfileView from '@/views/CompanyProfileView.vue'

vi.mock('@/api/companies')
vi.mock('@/api/regions')

let wrapper
afterEach(() => {
  vi.clearAllMocks()
  wrapper?.unmount()
  wrapper = undefined
})

describe('CompanyProfileView 초대 코드 카드 없음 (FR-USER-07.23)', () => {
  it('[1] 기업 대표가 회사 프로필을 열어도 초대 코드 카드가 없고 API를 부르지 않는다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'a', member: { name: '홍길동', role: 'OWNER' } })
    auth.memberType = 'COMPANY'
    vi.mocked(getProfile).mockResolvedValue({
      id: 1,
      name: '(주)한빛소프트',
      businessNo: '1234567890',
      region: '경기도 수원시',
      industry: '소프트웨어 개발',
      licenses: [],
      scale: 'SME',
      directProduction: true,
      directProductionItems: '전산 장비',
    })
    vi.mocked(getInviteCode).mockResolvedValue({ inviteCode: 'HB7K2Q9X' })
    vi.mocked(getRegions).mockResolvedValue([])
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
    })
    await router.push('/company')
    wrapper = mount(CompanyProfileView, { attachTo: document.body, global: { plugins: [router] } })
    await flushPromises()

    expect(wrapper.find('h1').text()).toBe('회사 프로필')
    expect(wrapper.find('[data-testid="invite-code-card"]').exists()).toBe(false)
    expect(getInviteCode).not.toHaveBeenCalled()
  })
})
