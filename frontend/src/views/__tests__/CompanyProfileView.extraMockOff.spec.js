import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getProfile, saveProfile } from '@/api/companies'
import * as extra from '@/api/companyExtra'
import { getRegions } from '@/api/regions'
import { useAuthStore } from '@/stores/auth'
import CompanyProfileView from '@/views/CompanyProfileView.vue'

vi.mock('@/api/companies')
vi.mock('@/api/regions')
vi.mock('@/api/companyExtra', async (importOriginal) => {
  const real = await importOriginal()
  return { ...real, readCompanyExtra: vi.fn(real.readCompanyExtra), saveCompanyExtra: vi.fn() }
})
// 가짜 데이터를 끈 배포 (VITE_USE_MOCK=false): 두 칸을 숨기고 예시 저장소도 쓰지 않는다
vi.mock('@/utils/mockMode', () => ({ USE_MOCK: false, isMockEnabled: () => false }))

let wrapper
afterEach(() => {
  wrapper?.unmount()
  document.body.innerHTML = ''
})

describe('FR-BID-06.11 · 가짜 데이터 끔', () => {
  it('기업 규모·직접생산 칸이 없고, 저장해도 그 값을 어디에도 넣지 않는다', async () => {
    useAuthStore().setLogin({
      accessToken: 'a',
      member: { id: 1, role: 'OWNER', companyName: '테스트(주)' },
    })
    vi.mocked(getProfile).mockResolvedValue({
      id: 10,
      name: '테스트(주)',
      businessNo: null,
      region: null,
      industry: null,
      licenses: [],
    })
    vi.mocked(getRegions).mockResolvedValue([])
    vi.mocked(saveProfile).mockImplementation(async (body) => ({ id: 10, ...body }))
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
    })
    await router.push('/company')
    wrapper = mount(CompanyProfileView, { attachTo: document.body, global: { plugins: [router] } })
    await flushPromises()

    expect(wrapper.find('[data-testid="company-extra"]').exists()).toBe(false)
    await wrapper
      .findAll('button')
      .find((b) => b.text() === '저장')
      .trigger('click')
    await flushPromises()

    expect(saveProfile).toHaveBeenCalledTimes(1)
    expect(Object.keys(vi.mocked(saveProfile).mock.calls[0][0])).not.toContain('scale')
    expect(extra.readCompanyExtra).not.toHaveBeenCalled()
    expect(extra.saveCompanyExtra).not.toHaveBeenCalled()
  })
})
